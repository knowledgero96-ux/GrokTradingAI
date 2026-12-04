
package com.example.groktradingai

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.max

class MainActivity : Activity() {

    private val coins = listOf(
        "BTCUSDT", "ETHUSDT", "BNBUSDT",
        "SOLUSDT", "XRPUSDT", "DOGEUSDT",
        "ADAUSDT", "TRXUSDT", "LINKUSDT", "AVAXUSDT"
    )

    private val handler = Handler(Looper.getMainLooper())

    private lateinit var output: TextView
    private lateinit var balanceView: TextView
    private lateinit var historyView: TextView
    private lateinit var autoSwitch: CheckBox

    private var balance = 100.0
    private var realizedPnl = 0.0

    @Volatile
    private var scanning = false

    @Volatile
    private var autoEnabled = false

    private val fee = 0.001
    private val tradeAmount = 1.0
    private val stopLoss = 0.02
    private val takeProfit = 0.04

    private data class Position(
        val entry: Double,
        val quantity: Double,
        val cost: Double
    )

    private data class Market(
        val symbol: String,
        val price: Double,
        val rsi: Double,
        val macd: Double,
        val signal: Double,
        val ema20: Double,
        val ema50: Double,
        val previousMacd: Double,
        val previousSignal: Double
    )

    private val positions = mutableMapOf<String, Position>()
    private val prices = mutableMapOf<String, Double>()
    private val history = mutableListOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
        }

        val title = TextView(this).apply {
            text = "GROK TRADING AI V2"
            textSize = 25f
            gravity = Gravity.CENTER
        }
        root.addView(title)

        val mode = TextView(this).apply {
            text = "PAPER TRADING MODE"
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 12)
        }
        root.addView(mode)

        balanceView = TextView(this).apply {
            textSize = 20f
            setPadding(0, 15, 0, 15)
        }
        root.addView(balanceView)

        autoSwitch = CheckBox(this).apply {
            text = "AUTO TRADING (SIMULATION ONLY)"
            isChecked = false
            setOnCheckedChangeListener { _, checked ->
                autoEnabled = checked
                if (checked) {
                    scanMarkets()
                    scheduleScan()
                } else {
                    handler.removeCallbacks(autoRunnable)
                }
            }
        }
        root.addView(autoSwitch)

        val scanButton = Button(this).apply {
            text = "SCAN 10 COINS"
            setOnClickListener { scanMarkets() }
        }
        root.addView(scanButton)

        output = TextView(this).apply {
            textSize = 14f
            setPadding(0, 20, 0, 20)
        }
        root.addView(output)

        val historyTitle = TextView(this).apply {
            text = "TRADE HISTORY"
            textSize = 19f
            setPadding(0, 15, 0, 10)
        }
        root.addView(historyTitle)

        historyView = TextView(this).apply {
            textSize = 13f
        }
        root.addView(historyView)

        root.addView(TextView(this).apply {
            text = "Simulation only. No real orders are placed."
            textSize = 12f
            setPadding(0, 20, 0, 10)
        })

        setContentView(ScrollView(this).apply {
            addView(root)
        })

        updateBalance()
        output.text = "Press SCAN 10 COINS to start."
    }

    private val autoRunnable = object : Runnable {
        override fun run() {
            if (autoEnabled) {
                scanMarkets()
                handler.postDelayed(this, 60_000)
            }
        }
    }

    private fun scheduleScan() {
        handler.removeCallbacks(autoRunnable)
        handler.postDelayed(autoRunnable, 60_000)
    }

    private fun fetchCandles(symbol: String): List<Double> {
        val url = URL(
            "https://data-api.binance.vision/api/v3/klines" +
                "?symbol=$symbol&interval=5m&limit=100"
        )

        val conn = url.openConnection() as HttpURLConnection
        conn.connectTimeout = 12000
        conn.readTimeout = 12000
        conn.requestMethod = "GET"

        try {
            val response = conn.inputStream.bufferedReader().use {
                it.readText()
            }

            val array = JSONArray(response)
            val closes = mutableListOf<Double>()

            for (i in 0 until array.length()) {
                val candle = array.getJSONArray(i)
                closes.add(candle.getString(4).toDouble())
            }

            return closes
        } finally {
            conn.disconnect()
        }
    }

    private fun emaSeries(
        values: List<Double>,
        period: Int
    ): List<Double> {
        if (values.isEmpty()) return emptyList()

        val multiplier = 2.0 / (period + 1)
        val result = mutableListOf<Double>()
        var ema = values.first()

        for (value in values) {
            ema = (value - ema) * multiplier + ema
            result.add(ema)
        }

        return result
    }

    private fun calculateRsi(values: List<Double>): Double {
        if (values.size < 15) return 50.0

        var gains = 0.0
        var losses = 0.0

        for (i in values.size - 14 until values.size) {
            val change = values[i] - values[i - 1]
            if (change > 0) gains += change
            else losses += -change
        }

        if (losses == 0.0) return 100.0

        val rs = (gains / 14.0) / (losses / 14.0)
        return 100.0 - (100.0 / (1.0 + rs))
    }

    private fun calculateMarket(
        symbol: String,
        closes: List<Double>
    ): Market {
        val ema12 = emaSeries(closes, 12)
        val ema26 = emaSeries(closes, 26)

        val macdSeries = closes.indices.map {
            ema12[it] - ema26[it]
        }

        val signalSeries = emaSeries(macdSeries, 9)
        val ema20 = emaSeries(closes, 20)
        val ema50 = emaSeries(closes, 50)

        val last = closes.lastIndex

        return Market(
            symbol = symbol,
            price = closes[last],
            rsi = calculateRsi(closes),
            macd = macdSeries[last],
            signal = signalSeries[last],
            ema20 = ema20[last],
            ema50 = ema50[last],
            previousMacd = macdSeries[last - 1],
            previousSignal = signalSeries[last - 1]
        )
    }

    private fun scanMarkets() {
        if (scanning) return

        scanning = true
        output.text = "Scanning 10 coins...\nPlease wait."

        thread {
            val results = mutableListOf<Market>()
            val errors = mutableListOf<String>()

            for (symbol in coins) {
                try {
                    val closes = fetchCandles(symbol)
                    if (closes.size >= 60) {
                        results.add(calculateMarket(symbol, closes))
                    }
                } catch (e: Exception) {
                    errors.add("$symbol: ${e.message ?: "Data unavailable"}")
                }
            }

            runOnUiThread {
                scanning = false

                if (results.isEmpty()) {
                    output.text = "No market data received.\n" +
                        errors.joinToString("\n")
                    return@runOnUiThread
                }

                val report = StringBuilder()

                for (market in results) {
                    prices[market.symbol] = market.price

                    if (autoEnabled) {
                        processTrade(market)
                    }

                    val trend =
                        if (market.ema20 > market.ema50) "BULLISH"
                        else "BEARISH"

                    val signal = getSignal(market)

                    report.append(
                        "\n${market.symbol}\n" +
                        "Price: ${format(market.price)} USDT\n" +
                        "RSI: ${format(market.rsi)}\n" +
                        "MACD: ${format(market.macd)}\n" +
                        "EMA20: ${format(market.ema20)}\n" +
                        "EMA50: ${format(market.ema50)}\n" +
                        "Trend: $trend\n" +
                        "Signal: $signal\n" +
                        "Position: " +
                        if (positions.containsKey(market.symbol))
                            "OPEN" else "NONE" +
                        "\n--------------------\n"
                    )
                }

                if (errors.isNotEmpty()) {
                    report.append("\nUnavailable pairs:\n")
                    report.append(errors.joinToString("\n"))
                }

                output.text = report.toString()
                updateBalance()
                updateHistory()
            }
        }
    }

    private fun getSignal(m: Market): String {
        val bullishCross =
            m.macd > m.signal &&
            m.previousMacd <= m.previousSignal

        val bearishCross =
            m.macd < m.signal &&
            m.previousMacd >= m.previousSignal

        return when {
            bullishCross &&
                m.ema20 > m.ema50 &&
                m.rsi in 30.0..65.0 -> "BUY"

            bearishCross -> "SELL"

            else -> "HOLD"
        }
    }

    private fun processTrade(m: Market) {
        val existing = positions[m.symbol]

        if (existing != null) {
            val change = (m.price - existing.entry) / existing.entry

            if (change <= -stopLoss ||
                change >= takeProfit ||
                getSignal(m) == "SELL"
            ) {
                closePosition(m.symbol, m.price)
            }
            return
        }

        if (getSignal(m) == "BUY" &&
            balance >= tradeAmount * (1.0 + fee)
        ) {
            openPosition(m.symbol, m.price)
        }
    }

    private fun openPosition(symbol: String, price: Double) {
        if (price <= 0.0 || positions.containsKey(symbol)) return

        val cost = tradeAmount * (1.0 + fee)
        if (balance < cost) return

        val quantity = tradeAmount / price

        balance -= cost

        positions[symbol] = Position(
            entry = price,
            quantity = quantity,
            cost = cost
        )

        addHistory(
            "BUY $symbol @ ${format(price)}"
        )
    }

    private fun closePosition(symbol: String, price: Double) {
        val position = positions[symbol] ?: return

        val proceeds = position.quantity * price * (1.0 - fee)
        val pnl = proceeds - position.cost

        balance += proceeds
        realizedPnl += pnl

        positions.remove(symbol)

        addHistory(
            "SELL $symbol @ ${format(price)} | P/L: ${format(pnl)} USDT"
        )
    }

    private fun addHistory(message: String) {
        val time = SimpleDateFormat(
            "HH:mm:ss",
            Locale.getDefault()
        ).format(Date())

        history.add(0, "$time  $message")

        if (history.size > 50) {
            history.removeAt(history.lastIndex)
        }
    }

    private fun format(value: Double): String {
        return String.format(Locale.US, "%.4f", value)
    }

    private fun updateBalance() {
        balanceView.text =
            "Available Balance: ${format(balance)} USDT\n" +
            "Realized P/L: ${format(realizedPnl)} USDT\n" +
            "Open Positions: ${positions.size}/10"
    }

    private fun updateHistory() {
        historyView.text =
            if (history.isEmpty()) "No trades yet."
            else history.joinToString("\n\n")
    }

    override fun onDestroy() {
        autoEnabled = false
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}

