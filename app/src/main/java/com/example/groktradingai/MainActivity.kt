
package com.example.groktradingai

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.concurrent.thread

class MainActivity : Activity() {
    data class Candle(
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double
)
    class CandleChartView(context: Context) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        canvas.drawColor(android.graphics.Color.BLACK)

        paint.color = android.graphics.Color.GRAY
        paint.strokeWidth = 2f

        canvas.drawLine(
            20f, height / 2f,
            width - 20f, height / 2f,
            paint
        )
    }
    }
    

    private val coins = listOf(
        "BTCUSDT", "ETHUSDT", "BNBUSDT",
        "SOLUSDT", "XRPUSDT", "DOGEUSDT",
        "ADAUSDT", "TRXUSDT", "LINKUSDT", "AVAXUSDT"
    )

    private val intervals = listOf("5m", "15m", "1h")

    private val handler = Handler(Looper.getMainLooper())

    private lateinit var chartView: CandleChartView
    private lateinit var output: TextView
    private lateinit var balanceView: TextView
    private lateinit var historyView: TextView
    private lateinit var positionsView: TextView
    private lateinit var statusView: TextView
    private lateinit var intervalSpinner: Spinner
    private lateinit var autoScan: CheckBox
    private lateinit var autoTrade: CheckBox

    private var selectedInterval = "5m"
    private var balance = 100.0
    private var realizedPnl = 0.0

    @Volatile private var scanning = false
    @Volatile private var autoScanEnabled = false
    @Volatile private var autoTradeEnabled = false

    private val tradeAmount = 1.0
    private val fee = 0.001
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

    private val preferences by lazy {
        getSharedPreferences("GrokTradingV3", MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        loadState()
        buildUI()
        updateDashboard()

        output.text = "Press SCAN MARKET to start."
        statusView.text = "Connection: Not checked"
    }

    private fun buildUI() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 20, 20, 20)
            setBackgroundColor(Color.rgb(18, 24, 38))
        }

        fun addText(
            text: String,
            size: Float,
            color: Int = Color.WHITE
        ): TextView {
            return TextView(this).apply {
                this.text = text
                textSize = size
                setTextColor(color)
                setPadding(0, 10, 0, 10)
                root.addView(this)
            }
        }

        addText("GROK TRADING AI V3", 25f)
            .gravity = Gravity.CENTER

        addText("PAPER TRADING • NO REAL ORDERS", 14f,
            Color.rgb(80, 220, 140)).gravity = Gravity.CENTER

        statusView = addText("Connection: Not checked", 14f,
            Color.YELLOW)

        balanceView = addText("", 17f)

        addText("TIMEFRAME", 14f)

        intervalSpinner = Spinner(this)
        intervalSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            intervals
        )
        intervalSpinner.setSelection(0)
        intervalSpinner.onItemSelectedListener =
            object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: android.widget.AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    selectedInterval = intervals[position]
                }

                override fun onNothingSelected(
                    parent: android.widget.AdapterView<*>?
                ) {}
            }
        root.addView(intervalSpinner)

        autoScan = CheckBox(this).apply {
            text = "AUTO REFRESH MARKET (60 SEC)"
            setTextColor(Color.WHITE)
            isChecked = false
            setOnCheckedChangeListener { _, checked ->
                autoScanEnabled = checked
                if (checked) {
                    scanMarkets()
                    scheduleScan()
                } else {
                    handler.removeCallbacks(autoRunnable)
                }
            }
        }
        root.addView(autoScan)

        autoTrade = CheckBox(this).apply {
            text = "AUTO PAPER TRADING"
            setTextColor(Color.YELLOW)
            isChecked = false
            setOnCheckedChangeListener { _, checked ->
                autoTradeEnabled = checked
                if (checked) {
                    Toast.makeText(
                        this@MainActivity,
                        "Paper trading enabled only",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        root.addView(autoTrade)

        val scanButton = Button(this).apply {
            text = "SCAN 10 COINS"
            setOnClickListener { scanMarkets() }
        }
        root.addView(scanButton)

        val resetButton = Button(this).apply {
            text = "RESET PAPER ACCOUNT"
            setOnClickListener {
                balance = 100.0
                realizedPnl = 0.0
                positions.clear()
                prices.clear()
                history.clear()
                persistState()
                updateDashboard()
                output.text = "Paper account reset."
                Toast.makeText(
                    this@MainActivity,
                    "Paper account reset",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        root.addView(resetButton)

        addText("MARKET ANALYSIS", 20f)

        output = addText("Waiting for market data...", 14f)
        chartView = CandleChartView(this).apply {
    layoutParams = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        300
    )
}
root.addView(chartView)

        addText("OPEN POSITIONS", 20f)
        positionsView = addText("No open positions.", 14f)

        addText("TRADE HISTORY", 20f)
        historyView = addText("No trades yet.", 13f)

        addText(
            "Rules: Trade 1 USDT | SL 2% | TP 4% | Fee 0.1%",
            12f,
            Color.LTGRAY
        )

        addText(
            "Simulation only. No real orders are placed.",
            12f,
            Color.GREEN
        )

        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)
    }

    private val autoRunnable = object : Runnable {
        override fun run() {
            if (autoScanEnabled) {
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
                "?symbol=$symbol&interval=$selectedInterval&limit=150"
        )

        val conn = url.openConnection() as HttpURLConnection
        conn.connectTimeout = 10000
        conn.readTimeout = 10000
        conn.requestMethod = "GET"

        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) {
                conn.inputStream
            } else {
                conn.errorStream
            }

            val response = stream.bufferedReader().use {
                it.readText()
            }

            if (code !in 200..299) {
                throw Exception("HTTP $code: $response")
            }

            val array = JSONArray(response)
            val closes = mutableListOf<Double>()
            val now = System.currentTimeMillis()

            for (i in 0 until array.length()) {
                val candle = array.getJSONArray(i)
                val closeTime = candle.getLong(6)

                // Ignore the candle that is still forming
                if (closeTime <= now) {
                    closes.add(candle.getString(4).toDouble())
                }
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
            ema += (value - ema) * multiplier
            result.add(ema)
        }

        return result
    }

    // Wilder RSI
    private fun calculateRsi(values: List<Double>): Double {
        if (values.size < 15) return 50.0

        var gain = 0.0
        var loss = 0.0

        for (i in 1..14) {
            val change = values[i] - values[i - 1]
            if (change > 0) gain += change
            else loss -= change
        }

        var avgGain = gain / 14.0
        var avgLoss = loss / 14.0

        for (i in 15 until values.size) {
            val change = values[i] - values[i - 1]
            val currentGain = if (change > 0) change else 0.0
            val currentLoss = if (change < 0) -change else 0.0

            avgGain = (avgGain * 13 + currentGain) / 14
            avgLoss = (avgLoss * 13 + currentLoss) / 14
        }

        if (avgLoss == 0.0) {
            return if (avgGain == 0.0) 50.0 else 100.0
        }

        val rs = avgGain / avgLoss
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
        statusView.text = "Connection: Connecting..."
        output.text = "Scanning 10 coins...\nPlease wait."

        thread {
            val results = mutableListOf<Market>()
            val errors = mutableListOf<String>()

            val pool = Executors.newFixedThreadPool(4)

            try {
                val futures = coins.map { symbol ->
                    pool.submit<Market> {
                        val candles = fetchCandles(symbol)
                        if (candles.size < 60) {
                            throw Exception("Not enough candles")
                        }
                        calculateMarket(symbol, candles)
                    }
                }

                for (i in futures.indices) {
                    try {
                        results.add(futures[i].get())
                    } catch (e: Exception) {
                        errors.add(
                            "${coins[i]}: ${e.cause?.message ?: e.message}"
                        )
                    }
                }
            } finally {
                pool.shutdownNow()
            }

            runOnUiThread {
                scanning = false

                if (results.isEmpty()) {
                    statusView.text = "Connection: ERROR"
                    output.text = "Market data unavailable.\n" +
                        errors.joinToString("\n")
                    return@runOnUiThread
                }

                statusView.text =
                    "Connection: LIVE DATA | Updated: " +
                    SimpleDateFormat(
                        "HH:mm:ss",
                        Locale.getDefault()
                    ).format(Date())

                val report = StringBuilder()

                for (market in results) {
                    prices[market.symbol] = market.price

                    if (autoTradeEnabled) {
                        processTrade(market)
                    }

                    val trend =
                        if (market.ema20 > market.ema50)
                            "BULLISH" else "BEARISH"

                    val signal = getSignal(market)
                    val strength = getStrength(market)

                    report.append(
                        "\n${market.symbol}\n" +
                        "Price: ${format(market.price)} USDT\n" +
                        "RSI 14: ${format(market.rsi)}\n" +
                        "MACD: ${format(market.macd)}\n" +
                        "MACD Signal: ${format(market.signal)}\n" +
                        "EMA20: ${format(market.ema20)}\n" +
                        "EMA50: ${format(market.ema50)}\n" +
                        "Trend: $trend\n" +
                        "Signal: $signal\n" +
                        "Strength: $strength/3\n" +
                        "Position: " +
                        (if (positions.containsKey(market.symbol))
                            "OPEN" else "NONE") +
                        "\n------------------------\n"
                    )
                }

                if (errors.isNotEmpty()) {
                    report.append("\nUnavailable pairs:\n")
                    report.append(errors.joinToString("\n"))
                }

                output.text = report.toString()
                updateDashboard()
                persistState()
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

    private fun getStrength(m: Market): Int {
        var score = 0

        if (m.ema20 > m.ema50) score++
        if (m.macd > m.signal) score++
        if (m.rsi in 30.0..65.0) score++

        return score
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
            positions.size < 10 &&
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

        addHistory("BUY $symbol @ ${format(price)}")
    }

    private fun closePosition(symbol: String, price: Double) {
        val position = positions[symbol] ?: return

        val proceeds = position.quantity * price * (1.0 - fee)
        val pnl = proceeds - position.cost

        balance += proceeds
        realizedPnl += pnl
        positions.remove(symbol)

        addHistory(
            "SELL $symbol @ ${format(price)} | " +
                "P/L: ${format(pnl)} USDT"
        )
    }

    private fun updateDashboard() {
        var unrealizedPnl = 0.0

        for ((symbol, position) in positions) {
            val currentPrice = prices[symbol] ?: position.entry
            val currentValue =
                position.quantity * currentPrice * (1.0 - fee)

            unrealizedPnl += currentValue - position.cost
        }

        balanceView.text =
            "Available: ${format(balance)} USDT\n" +
            "Realized P/L: ${format(realizedPnl)} USDT\n" +
            "Unrealized P/L: ${format(unrealizedPnl)} USDT\n" +
            "Total P/L: ${format(realizedPnl + unrealizedPnl)} USDT\n" +
            "Open Positions: ${positions.size}/10"

        positionsView.text =
            if (positions.isEmpty()) {
                "No open positions."
            } else {
                positions.entries.joinToString("\n\n") {
                    val symbol = it.key
                    val p = it.value
                    val current = prices[symbol] ?: p.entry
                    val pnl =
                        p.quantity * current * (1.0 - fee) - p.cost

                    "$symbol\n" +
                    "Entry: ${format(p.entry)}\n" +
                    "Current: ${format(current)}\n" +
                    "P/L: ${format(pnl)} USDT"
                }
            }

        historyView.text =
            if (history.isEmpty()) "No trades yet."
            else history.joinToString("\n\n")
    }

    private fun addHistory(message: String) {
        val time = SimpleDateFormat(
            "HH:mm:ss",
            Locale.getDefault()
        ).format(Date())

        history.add(0, "$time  $message")

        while (history.size > 50) {
            history.removeAt(history.lastIndex)
        }
    }

    private fun format(value: Double): String {
        return String.format(Locale.US, "%.4f", value)
    }

    private fun persistState() {
        val positionArray = JSONArray()

        for ((symbol, p) in positions) {
            positionArray.put(
                JSONObject()
                    .put("symbol", symbol)
                    .put("entry", p.entry)
                    .put("quantity", p.quantity)
                    .put("cost", p.cost)
            )
        }

        val historyArray = JSONArray()
        history.forEach { historyArray.put(it) }

        preferences.edit()
            .putString("positions", positionArray.toString())
            .putString("history", historyArray.toString())
            .putFloat("balance", balance.toFloat())
            .putFloat("realizedPnl", realizedPnl.toFloat())
            .apply()
    }

    private fun loadState() {
        balance = preferences.getFloat("balance", 100f).toDouble()
        realizedPnl =
            preferences.getFloat("realizedPnl", 0f).toDouble()

        try {
            val positionArray = JSONArray(
                preferences.getString("positions", "[]")
            )

            for (i in 0 until positionArray.length()) {
                val item = positionArray.getJSONObject(i)
                val symbol = item.getString("symbol")

                positions[symbol] = Position(
                    item.getDouble("entry"),
                    item.getDouble("quantity"),
                    item.getDouble("cost")
                )
            }

            val historyArray = JSONArray(
                preferences.getString("history", "[]")
            )

            for (i in 0 until historyArray.length()) {
    history.add(historyArray.getString(i))
            }
                } catch (_: Exception) {
            positions.clear()
            history.clear()
        }
    }
}
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
