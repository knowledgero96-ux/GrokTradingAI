
package com.example.groktradingai

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.Canvas
import android.view.Gravity
import android.view.View
import android.widget.*
import android.content.Context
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

    private val coins = listOf(
        "BTCUSDT", "ETHUSDT", "BNBUSDT",
        "SOLUSDT", "XRPUSDT", "DOGEUSDT",
        "ADAUSDT", "TRXUSDT", "LINKUSDT", "AVAXUSDT"
    )

    private val intervals = listOf("5m", "15m", "1h")
    private val handler = Handler(Looper.getMainLooper())

    private val bg = Color.rgb(12, 18, 30)
    private val panel = Color.rgb(25, 34, 51)
    private val green = Color.rgb(45, 210, 135)
    private val red = Color.rgb(255, 90, 105)
    private val blue = Color.rgb(90, 155, 255)
    private val muted = Color.rgb(160, 175, 195)

    private lateinit var balanceView: TextView
    private lateinit var pnlView: TextView
    private lateinit var dailyView: TextView
    private lateinit var positionsView: TextView
    private lateinit var historyView: TextView
    private lateinit var output: TextView
    private lateinit var statusView: TextView
    private lateinit var intervalSpinner: Spinner
    private lateinit var autoScan: CheckBox
    private lateinit var autoTrade: CheckBox

    private var selectedInterval = "5m"

    private var balance = 100.0
    private var realizedPnl = 0.0
    private var dailyPnl = 0.0
    private var dailyKey = ""
    private var wins = 0
    private var losses = 0

    @Volatile private var scanning = false
    @Volatile private var autoScanEnabled = false
    @Volatile private var autoTradeEnabled = false

    private val tradeAmount = 1.0
    private val fee = 0.001
    private val stopLoss = 0.02
    private val takeProfit = 0.04
    private val dailyLossLimit = 5.0
    private val maxPositions = 3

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

    // Keep V3 preferences so existing demo data can be loaded.
    private val preferences by lazy {
        getSharedPreferences("GrokTradingV3", MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        loadState()
        resetDailyIfNeeded()
        buildUI()
        updateDashboard()

        statusView.text = "● READY | DEMO MODE"
        output.text = "Press SCAN MARKET to begin."
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun makeText(
        value: String,
        size: Float,
        color: Int = Color.WHITE
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            setPadding(dp(4), dp(7), dp(4), dp(7))
        }
    }

    private fun addPanel(
        root: LinearLayout,
        title: String,
        body: TextView
    ) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(10))
            setBackgroundColor(panel)
        }

        box.addView(
            makeText(title, 13f, blue)
        )

        box.addView(body)

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.bottomMargin = dp(10)
        root.addView(box, params)
    }

    private fun buildUI() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(15), dp(14), dp(20))
            setBackgroundColor(bg)
        }

        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)

        val title = makeText(
            "GROK TRADING AI",
            25f,
            Color.WHITE
        ).apply {
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
        }
        root.addView(title)

        root.addView(
            makeText(
                "V4.0  |  PROFESSIONAL DEMO TERMINAL",
                12f,
                green
            ).apply {
                gravity = Gravity.CENTER
            }
        )

        statusView = makeText(
            "● READY",
            13f,
            green
        )
        root.addView(statusView)

        addPanel(
            root,
            "AVAILABLE VIRTUAL BALANCE",
            TextView(this).apply {
                balanceView = this
                textSize = 26f
                setTextColor(green)
                setTypeface(null, Typeface.BOLD)
            }
        )

        addPanel(
            root,
            "PROFIT & LOSS",
            TextView(this).apply {
                pnlView = this
                textSize = 15f
                setTextColor(Color.WHITE)
            }
        )

        addPanel(
            root,
            "DAILY RISK CONTROL",
            TextView(this).apply {
                dailyView = this
                textSize = 14f
                setTextColor(Color.YELLOW)
            }
        )

        root.addView(makeText("TIMEFRAME", 14f, blue))

        intervalSpinner = Spinner(this)
        intervalSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            intervals
        )
        root.addView(intervalSpinner)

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

        autoScan = CheckBox(this).apply {
            text = "AUTO REFRESH (60 SECONDS)"
            setTextColor(Color.WHITE)
            buttonTintList =
                android.content.res.ColorStateList.valueOf(blue)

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
            setTextColor(green)
            buttonTintList =
                android.content.res.ColorStateList.valueOf(green)

            setOnCheckedChangeListener { _, checked ->
                autoTradeEnabled = checked

                Toast.makeText(
                    this@MainActivity,
                    if (checked) "Demo trading ON"
                    else "Demo trading OFF",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        root.addView(autoTrade)

        val scanButton = Button(this).apply {
            text = "SCAN 10 COINS"
            setOnClickListener { scanMarkets() }
        }
        root.addView(scanButton)

        val closeButton = Button(this).apply {
            text = "CLOSE ALL POSITIONS"
            setOnClickListener {
                val current = positions.keys.toList()
                for (symbol in current) {
                    val price = prices[symbol]
                    if (price != null) {
                        closePosition(symbol, price)
                    }
                }
                persistState()
                updateDashboard()
                output.text = "All available positions closed."
            }
        }
        root.addView(closeButton)

        val resetButton = Button(this).apply {
            text = "RESET DEMO ACCOUNT"
            setOnClickListener {
                balance = 100.0
                realizedPnl = 0.0
                dailyPnl = 0.0
                wins = 0
                losses = 0
                positions.clear()
                prices.clear()
                history.clear()
                persistState()
                updateDashboard()
                output.text = "Demo account reset."
            }
        }
        root.addView(resetButton)

        root.addView(makeText("MARKET ANALYSIS", 19f, blue))

        output = makeText(
            "Waiting for market data...",
            13f
        )
        addPanel(root, "LIVE MARKET SIGNALS", output)

        positionsView = makeText(
            "No open positions.",
            13f
        )
        addPanel(root, "OPEN POSITIONS  |  MAX 3", positionsView)

        historyView = makeText(
            "No trades yet.",
            13f
        )
        addPanel(root, "TRADE HISTORY", historyView)

        root.addView(
            makeText(
                "TRADE: 1 USDT | SL: 2% | TP: 4% | FEE: 0.1%",
                12f,
                muted
            )
        )

        root.addView(
            makeText(
                "SIMULATION ONLY - NO REAL ORDERS",
                12f,
                green
            ).apply {
                gravity = Gravity.CENTER
            }
        )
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

    private fun resetDailyIfNeeded() {
        val today = SimpleDateFormat(
            "yyyyMMdd",
            Locale.US
        ).format(Date())

        if (dailyKey != today) {
            dailyKey = today
            dailyPnl = 0.0
            persistState()
        }
    }

    private fun fetchCandles(
        symbol: String,
        interval: String
    ): List<Double> {
        val url = URL(
            "https://data-api.binance.vision/api/v3/klines" +
                "?symbol=$symbol&interval=$interval&limit=150"
        )

        val conn = url.openConnection() as HttpURLConnection
        conn.connectTimeout = 10000
        conn.readTimeout = 10000
        conn.requestMethod = "GET"

        try {
            val code = conn.responseCode

            if (code !in 200..299) {
                throw Exception("HTTP $code")
            }

            val response = conn.inputStream.bufferedReader().use {
                it.readText()
            }

            val array = JSONArray(response)
            val closes = mutableListOf<Double>()
            val now = System.currentTimeMillis()

            for (i in 0 until array.length()) {
                val candle = array.getJSONArray(i)
                val closeTime = candle.getLong(6)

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
        var ema = values.first()
        val result = mutableListOf<Double>()

        for (value in values) {
            ema += (value - ema) * multiplier
            result.add(ema)
        }

        return result
    }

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
            val g = if (change > 0) change else 0.0
            val l = if (change < 0) -change else 0.0

            avgGain = (avgGain * 13 + g) / 14
            avgLoss = (avgLoss * 13 + l) / 14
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
            symbol,
            closes[last],
            calculateRsi(closes),
            macdSeries[last],
            signalSeries[last],
            ema20[last],
            ema50[last],
            macdSeries[last - 1],
            signalSeries[last - 1]
        )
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

    private fun scanMarkets() {
        if (scanning) return

        scanning = true
        statusView.text = "● CONNECTING TO MARKET..."
        output.text = "Scanning 10 coins...\nPlease wait."

        val interval = selectedInterval

        thread {
            val results = mutableListOf<Market>()
            val errors = mutableListOf<String>()
            val pool = Executors.newFixedThreadPool(4)

            try {
                val futures = coins.map { symbol ->
                    pool.submit<Market> {
                        val candles = fetchCandles(symbol, interval)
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
                    statusView.text = "● CONNECTION ERROR"
                    output.text = errors.joinToString("\n")
                    return@runOnUiThread
                }

                resetDailyIfNeeded()

                statusView.text =
                    "● LIVE DATA | ${formatTime()}"

                val report = StringBuilder()

                for (m in results) {
                    prices[m.symbol] = m.price

                    if (autoTradeEnabled) {
                        processTrade(m)
                    }

                    val signal = getSignal(m)
                    val score = getStrength(m)

                    report.append(
                        "\n${m.symbol}\n" +
                        "Price: ${format(m.price)} USDT\n" +
                        "RSI: ${format(m.rsi)}\n" +
                        "MACD: ${format(m.macd)}\n" +
                        "Signal line: ${format(m.signal)}\n" +
                        "EMA20: ${format(m.ema20)}\n" +
                        "EMA50: ${format(m.ema50)}\n" +
                        "Trend: ${if (m.ema20 > m.ema50) "BULLISH" else "BEARISH"}\n" +
                        "AI Signal: $signal\n" +
                        "Indicator Score: $score/3\n" +
                        "Confidence: ${score * 100 / 3}%\n" +
                        "Position: ${if (positions.containsKey(m.symbol)) "OPEN" else "NONE"}\n" +
                        "----------------------\n"
                    )
                }

                if (errors.isNotEmpty()) {
                    report.append("\nUnavailable:\n")
                    report.append(errors.joinToString("\n"))
                }

                output.text = report.toString()
                updateDashboard()
                persistState()
            }
        }
    }

    private fun processTrade(m: Market) {
        val existing = positions[m.symbol]

        if (existing != null) {
            val change =
                (m.price - existing.entry) / existing.entry

            if (change <= -stopLoss ||
                change >= takeProfit ||
                getSignal(m) == "SELL"
            ) {
                closePosition(m.symbol, m.price)
            }
            return
        }

        if (dailyPnl <= -dailyLossLimit) {
            autoTradeEnabled = false
            autoTrade.isChecked = false
            return
        }

        if (getSignal(m) == "BUY" &&
            positions.size < maxPositions &&
            balance >= tradeAmount * (1.0 + fee)
        ) {
            openPosition(m.symbol, m.price)
        }
    }

    private fun openPosition(symbol: String, price: Double) {
        if (price <= 0.0 || positions.containsKey(symbol)) return
        if (positions.size >= maxPositions) return

        val cost = tradeAmount * (1.0 + fee)
        if (balance < cost) return

        val quantity = tradeAmount / price
        balance -= cost

        positions[symbol] = Position(
            price,
            quantity,
            cost
        )

        addHistory("BUY $symbol @ ${format(price)}")
    }

    private fun closePosition(symbol: String, price: Double) {
        val position = positions[symbol] ?: return
        if (price <= 0.0) return

        val proceeds =
            position.quantity * price * (1.0 - fee)

        val pnl = proceeds - position.cost

        balance += proceeds
        realizedPnl += pnl
        dailyPnl += pnl

        if (pnl >= 0) wins++ else losses++

        positions.remove(symbol)

        addHistory(
            "SELL $symbol @ ${format(price)} | " +
            "P/L: ${format(pnl)} USDT"
        )
    }

    private fun updateDashboard() {
        var unrealized = 0.0

        for ((symbol, p) in positions) {
            val current = prices[symbol] ?: p.entry
            val value =
                p.quantity * current * (1.0 - fee)

            unrealized += value - p.cost
        }

        balanceView.text =
            "${format(balance)} USDT"

        pnlView.text =
            "Realized: ${format(realizedPnl)} USDT\n" +
            "Unrealized: ${format(unrealized)} USDT\n" +
            "Total P/L: ${format(realizedPnl + unrealized)} USDT\n" +
            "Win rate: ${if (wins + losses == 0) 0 else wins * 100 / (wins + losses)}%\n" +
            "Wins: $wins | Losses: $losses"

        dailyView.text =
            "Today's P/L: ${format(dailyPnl)} USDT\n" +
            "Daily loss limit: -${format(dailyLossLimit)} USDT\n" +
            "Positions: ${positions.size}/$maxPositions"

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
            if (history.isEmpty()) {
                "No trades yet."
            } else {
                history.joinToString("\n\n")
            }
    }

    private fun addHistory(message: String) {
        val time = formatTime()
        history.add(0, "$time  $message")

        while (history.size > 50) {
            history.removeAt(history.lastIndex)
        }
    }

    private fun formatTime(): String =
        SimpleDateFormat(
            "HH:mm:ss",
            Locale.getDefault()
        ).format(Date())

    private fun format(value: Double): String =
        String.format(Locale.US, "%.4f", value)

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
            .putFloat("dailyPnl", dailyPnl.toFloat())
            .putString("dailyKey", dailyKey)
            .putInt("wins", wins)
            .putInt("losses", losses)
            .apply()
    }

    private fun loadState() {
        balance =
            preferences.getFloat("balance", 100f).toDouble()

        realizedPnl =
            preferences.getFloat("realizedPnl", 0f).toDouble()

        dailyPnl =
            preferences.getFloat("dailyPnl", 0f).toDouble()

        dailyKey =
            preferences.getString("dailyKey", "") ?: ""

        wins = preferences.getInt("wins", 0)
        losses = preferences.getInt("losses", 0)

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

    override fun onPause() {
        super.onPause()
        persistState()
    }

    override fun onDestroy() {
        handler.removeCallbacks(autoRunnable)
        persistState()
        super.onDestroy()
    }
}
