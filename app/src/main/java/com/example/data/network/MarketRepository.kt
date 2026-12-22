package com.example.data.network

import com.example.data.model.MarketQuote
import com.example.data.model.MarketTickDirection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.DecimalFormat
import java.util.concurrent.TimeUnit

/**
 * Real-time markets repository:
 * - Bitcoin & Ethereum: Binance WebSocket live stream (sub-second ticks) with
 *   Binance REST + CoinGecko public API fallback (no key required)
 * - USD/PKR: open.er-api.com with jsdelivr currency-api fallback (no key required)
 * - KSE-100, S&P 500, Gold (COMEX futures), Oil (WTI futures): Yahoo Finance chart API (delayed)
 *
 * Strictly never invents numbers: any unavailable quote explicitly shows "Unavailable".
 */
class MarketRepository(private val httpClient: OkHttpClient) {

    private val wsClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
    }

    private var cachedQuotesMap = LinkedHashMap<String, MarketQuote>().apply {
        defaultUnavailableQuotes().forEach { put(it.id, it) }
    }

    companion object {
        private const val BINANCE_WS_URL =
            "wss://stream.binance.com:9443/stream?streams=btcusdt@ticker/ethusdt@ticker"
        private const val BINANCE_REST_URL =
            "https://api.binance.com/api/v3/ticker/24hr?symbols=%5B%22BTCUSDT%22,%22ETHUSDT%22%5D"
        private const val COINGECKO_URL =
            "https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum&vs_currencies=usd&include_24hr_change=true&include_last_updated_at=true"
        private const val FX_PRIMARY_URL = "https://open.er-api.com/v6/latest/USD"
        private const val FX_FALLBACK_URL =
            "https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/usd.json"

        private val yahooInstruments = listOf(
            Triple("kse100", "KSE-100", "^KSE"),
            Triple("sp500", "S&P 500", "^GSPC"),
            Triple("gold", "Gold", "GC=F"),
            Triple("oil", "Oil", "CL=F")
        )

        private val orderedIds = listOf("btc", "eth", "kse100", "sp500", "gold", "oil", "usdpkr")

        fun defaultUnavailableQuotes(): List<MarketQuote> = listOf(
            MarketQuote("btc", "Bitcoin", "BTC", null, null, null, 0L, false, false, "Binance/CoinGecko"),
            MarketQuote("eth", "Ethereum", "ETH", null, null, null, 0L, false, false, "Binance/CoinGecko"),
            MarketQuote("kse100", "KSE-100", "^KSE", null, null, null, 0L, true, false, "Yahoo Finance"),
            MarketQuote("sp500", "S&P 500", "^GSPC", null, null, null, 0L, true, false, "Yahoo Finance"),
            MarketQuote("gold", "Gold", "GC=F", null, null, null, 0L, true, false, "Yahoo Finance"),
            MarketQuote("oil", "Oil", "CL=F", null, null, null, 0L, true, false, "Yahoo Finance"),
            MarketQuote("usdpkr", "USD/PKR", "USD/PKR", null, null, null, 0L, true, false, "ExchangeRate-API")
        )
    }

    /**
     * Opens a live WebSocket stream for BTC & ETH real-time ticks.
     * Emits MarketQuote updates as prices change; closes cleanly when collector cancels.
     */
    fun streamLiveCryptoTicks(): Flow<MarketQuote> = callbackFlow {
        val request = Request.Builder()
            .url(BINANCE_WS_URL)
            .header("User-Agent", "TheWorldWire-Android/1.0")
            .build()

        val ws: WebSocket = wsClient.newWebSocket(request, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching {
                    val root = JSONObject(text)
                    val data = root.optJSONObject("data") ?: return
                    val symbol = data.optString("s")
                    val price = data.optString("c").toDoubleOrNull() ?: return
                    val changePct = data.optString("P").toDoubleOrNull()
                    val eventTime = data.optLong("E", System.currentTimeMillis())

                    val (id, label, shortSym) = when (symbol) {
                        "BTCUSDT" -> Triple("btc", "Bitcoin", "BTC")
                        "ETHUSDT" -> Triple("eth", "Ethereum", "ETH")
                        else -> return
                    }

                    val quote = MarketQuote(
                        id = id,
                        label = label,
                        symbol = shortSym,
                        priceFormatted = formatCryptoUsd(price),
                        numericPrice = price,
                        changePercent = changePct,
                        updatedAtMs = eventTime,
                        isDelayed = false,
                        isAvailable = true,
                        sourceName = "Binance Live",
                        isStreaming = true
                    )
                    trySend(quote)
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                // Close flow cleanly so ViewModel can retry or fall back to REST polling
                close()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                close()
            }
        })

        awaitClose {
            ws.cancel()
        }
    }

    /**
     * Polls crypto REST quotes (Binance 24h ticker -> CoinGecko fallback) for instant
     * startup and environments where WebSocket is unavailable.
     */
    suspend fun fetchCryptoSnapshot(existing: List<MarketQuote>): List<MarketQuote> =
        withContext(Dispatchers.IO) {
            val prevById = existing.associateBy { it.id }
            val fresh = fetchBinanceRest() ?: fetchCoinGecko()
            fresh.map { mergeTickDirection(prevById[it.id], it) }
        }

    /**
     * Polls equity indices, commodities (Yahoo Finance, delayed), and USD/PKR FX.
     */
    suspend fun fetchEquitiesCommoditiesFx(existing: List<MarketQuote>): List<MarketQuote> =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val prevById = existing.associateBy { it.id }

            val results = coroutineScope {
                val fxDeferred = async { fetchUsdPkr() }
                val yahooDeferreds = yahooInstruments.map { (id, label, symbol) ->
                    async { fetchYahooQuote(id, label, symbol) }
                }
                yahooDeferreds.awaitAll() + fxDeferred.await()
            }

            results.map { fresh ->
                val previous = prevById[fresh.id]
                if (fresh.isAvailable) {
                    mergeTickDirection(previous, fresh)
                } else if (previous != null && previous.isAvailable && now - previous.updatedAtMs < 15 * 60_000L) {
                    previous.copy(isDelayed = true)
                } else {
                    fresh
                }
            }
        }

    suspend fun fetchAllMarkets(existing: List<MarketQuote> = orderedQuotes()): List<MarketQuote> =
        withContext(Dispatchers.IO) {
            val (crypto, nonCrypto) = coroutineScope {
                val c = async { fetchCryptoSnapshot(existing) }
                val o = async { fetchEquitiesCommoditiesFx(existing) }
                c.await() to o.await()
            }
            val updates = (crypto + nonCrypto).associateBy { it.id }
            orderedIds.map { id ->
                val q = updates[id] ?: cachedQuotesMap[id] ?: defaultUnavailableQuotes().first { it.id == id }
                cachedQuotesMap[id] = q
                q
            }
        }

    fun mergeUpdate(current: List<MarketQuote>, incoming: MarketQuote): List<MarketQuote> {
        val byId = current.associateBy { it.id }.toMutableMap()
        val prev = byId[incoming.id]
        val updated = if (incoming.isAvailable) {
            mergeTickDirection(prev, incoming)
        } else incoming
        byId[incoming.id] = updated
        cachedQuotesMap[incoming.id] = updated
        return orderedIds.map { id ->
            byId[id] ?: cachedQuotesMap[id] ?: defaultUnavailableQuotes().first { it.id == id }
        }
    }

    private fun orderedQuotes(): List<MarketQuote> = orderedIds.map { id ->
        cachedQuotesMap[id] ?: defaultUnavailableQuotes().first { it.id == id }
    }

    private fun mergeTickDirection(previous: MarketQuote?, fresh: MarketQuote): MarketQuote {
        val oldPrice = previous?.numericPrice
        val newPrice = fresh.numericPrice
        val now = System.currentTimeMillis()
        val direction = when {
            oldPrice == null || newPrice == null -> MarketTickDirection.NONE
            newPrice > oldPrice + 0.0001 -> MarketTickDirection.UP
            newPrice < oldPrice - 0.0001 -> MarketTickDirection.DOWN
            else -> {
                // Keep recent flash alive for 2.5s
                if (now - (previous.lastTickAtMs) < 2500L) previous.lastDirection
                else MarketTickDirection.NONE
            }
        }
        val tickTime = when {
            oldPrice != null && newPrice != null && kotlin.math.abs(newPrice - oldPrice) > 0.0001 -> now
            else -> previous?.lastTickAtMs ?: 0L
        }
        return fresh.copy(lastDirection = direction, lastTickAtMs = tickTime)
    }

    private fun fetchBinanceRest(): List<MarketQuote>? {
        return try {
            val request = Request.Builder()
                .url(BINANCE_REST_URL)
                .header("Accept", "application/json")
                .header("User-Agent", "TheWorldWire-Android/1.0")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val array = JSONArray(response.body?.string().orEmpty())
                val now = System.currentTimeMillis()
                val quotes = mutableListOf<MarketQuote>()
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val sym = obj.optString("symbol")
                    val price = obj.optString("lastPrice").toDoubleOrNull() ?: continue
                    val change = obj.optString("priceChangePercent").toDoubleOrNull()
                    val closeTime = obj.optLong("closeTime", now)
                    val (id, label, shortSym) = when (sym) {
                        "BTCUSDT" -> Triple("btc", "Bitcoin", "BTC")
                        "ETHUSDT" -> Triple("eth", "Ethereum", "ETH")
                        else -> continue
                    }
                    quotes.add(
                        MarketQuote(
                            id = id,
                            label = label,
                            symbol = shortSym,
                            priceFormatted = formatCryptoUsd(price),
                            numericPrice = price,
                            changePercent = change,
                            updatedAtMs = closeTime,
                            isDelayed = false,
                            isAvailable = true,
                            sourceName = "Binance Live"
                        )
                    )
                }
                quotes.takeIf { it.size == 2 }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchCoinGecko(): List<MarketQuote> {
        val now = System.currentTimeMillis()
        val unavailable = listOf(
            MarketQuote("btc", "Bitcoin", "BTC", null, null, null, now, false, false, "CoinGecko"),
            MarketQuote("eth", "Ethereum", "ETH", null, null, null, now, false, false, "CoinGecko")
        )
        return try {
            val request = Request.Builder()
                .url(COINGECKO_URL)
                .header("Accept", "application/json")
                .header("User-Agent", "TheWorldWire-Android/1.0")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return unavailable
                val json = JSONObject(response.body?.string().orEmpty())

                fun parseCoin(key: String, id: String, label: String, sym: String): MarketQuote? {
                    val obj = json.optJSONObject(key) ?: return null
                    val price = obj.optDouble("usd", Double.NaN)
                    if (price.isNaN()) return null
                    val change = obj.optDouble("usd_24h_change", Double.NaN)
                    val updated = obj.optLong("last_updated_at", now / 1000L) * 1000L
                    return MarketQuote(
                        id = id,
                        label = label,
                        symbol = sym,
                        priceFormatted = formatCryptoUsd(price),
                        numericPrice = price,
                        changePercent = if (change.isNaN()) null else change,
                        updatedAtMs = updated,
                        isDelayed = false,
                        isAvailable = true,
                        sourceName = "CoinGecko"
                    )
                }

                listOf(
                    parseCoin("bitcoin", "btc", "Bitcoin", "BTC") ?: unavailable[0],
                    parseCoin("ethereum", "eth", "Ethereum", "ETH") ?: unavailable[1]
                )
            }
        } catch (_: Exception) {
            unavailable
        }
    }

    private fun fetchUsdPkr(): MarketQuote {
        val now = System.currentTimeMillis()
        // Primary: ExchangeRate-API
        runCatching {
            val request = Request.Builder()
                .url(FX_PRIMARY_URL)
                .header("Accept", "application/json")
                .header("User-Agent", "TheWorldWire-Android/1.0")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val json = JSONObject(response.body?.string().orEmpty())
                    val pkr = json.optJSONObject("rates")?.optDouble("PKR", Double.NaN) ?: Double.NaN
                    if (!pkr.isNaN() && pkr > 0.0) {
                        val updatedSec = json.optLong("time_last_update_unix", now / 1000L)
                        return MarketQuote(
                            id = "usdpkr",
                            label = "USD/PKR",
                            symbol = "USD/PKR",
                            priceFormatted = "Rs ${DecimalFormat("#,##0.00").format(pkr)}",
                            numericPrice = pkr,
                            changePercent = null,
                            updatedAtMs = updatedSec * 1000L,
                            isDelayed = true,
                            isAvailable = true,
                            sourceName = "ExchangeRate-API"
                        )
                    }
                }
            }
        }

        // Fallback: jsdelivr open currency-api
        runCatching {
            val request = Request.Builder()
                .url(FX_FALLBACK_URL)
                .header("Accept", "application/json")
                .header("User-Agent", "TheWorldWire-Android/1.0")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val json = JSONObject(response.body?.string().orEmpty())
                    val pkr = json.optJSONObject("usd")?.optDouble("pkr", Double.NaN) ?: Double.NaN
                    if (!pkr.isNaN() && pkr > 0.0) {
                        return MarketQuote(
                            id = "usdpkr",
                            label = "USD/PKR",
                            symbol = "USD/PKR",
                            priceFormatted = "Rs ${DecimalFormat("#,##0.00").format(pkr)}",
                            numericPrice = pkr,
                            changePercent = null,
                            updatedAtMs = now,
                            isDelayed = true,
                            isAvailable = true,
                            sourceName = "Currency-API"
                        )
                    }
                }
            }
        }

        return MarketQuote("usdpkr", "USD/PKR", "USD/PKR", null, null, null, now, true, false, "ExchangeRate-API")
    }

    private fun fetchYahooQuote(id: String, label: String, symbol: String): MarketQuote {
        val now = System.currentTimeMillis()
        val unavailable = MarketQuote(id, label, symbol, null, null, null, now, true, false, "Yahoo Finance")
        return try {
            val encodedSymbol = URLEncoder.encode(symbol, "UTF-8")
            val url = "https://query1.finance.yahoo.com/v8/finance/chart/$encodedSymbol?interval=1m&range=1d"
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Mobile Safari/537.36"
                )
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return unavailable
                val json = JSONObject(response.body?.string().orEmpty())
                val result = json.optJSONObject("chart")
                    ?.optJSONArray("result")
                    ?.optJSONObject(0) ?: return unavailable
                val meta = result.optJSONObject("meta") ?: return unavailable
                val price = meta.optDouble("regularMarketPrice", Double.NaN)
                val prevClose = meta.optDouble("chartPreviousClose", meta.optDouble("previousClose", Double.NaN))
                val marketTime = meta.optLong("regularMarketTime", now / 1000L) * 1000L
                if (price.isNaN() || price <= 0.0) return unavailable

                val changePct = if (!prevClose.isNaN() && prevClose > 0.0) {
                    ((price - prevClose) / prevClose) * 100.0
                } else null

                val formattedPrice = when (id) {
                    "gold", "oil" -> "$${DecimalFormat("#,##0.00").format(price)}"
                    "kse100" -> DecimalFormat("#,##0").format(price)
                    else -> DecimalFormat("#,##0.00").format(price)
                }

                // Mark Live if quote traded within the last 5 minutes, otherwise Delayed
                val isDelayed = (now - marketTime) > 5 * 60_000L

                MarketQuote(
                    id = id,
                    label = label,
                    symbol = symbol,
                    priceFormatted = formattedPrice,
                    numericPrice = price,
                    changePercent = changePct,
                    updatedAtMs = marketTime,
                    isDelayed = isDelayed,
                    isAvailable = true,
                    sourceName = "Yahoo Finance"
                )
            }
        } catch (_: Exception) {
            unavailable
        }
    }

    private fun formatCryptoUsd(price: Double): String {
        val formatter = if (price >= 1000) DecimalFormat("#,##0") else DecimalFormat("#,##0.00")
        return "$${formatter.format(price)}"
    }
}
