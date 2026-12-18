
package com.example.groktradingai

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.*
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import android.content.Context
import android.speech.tts.TextToSpeech
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.concurrent.thread
import kotlin.math.max
import kotlin.math.min

class MainActivity : Activity() {

    // 50 commonly traded Binance USDT Spot pairs; unavailable symbols are reported per scan.
    private val coins = listOf(
        "BTCUSDT", "ETHUSDT", "BNBUSDT", "SOLUSDT", "XRPUSDT",
        "DOGEUSDT", "ADAUSDT", "TRXUSDT", "LINKUSDT", "AVAXUSDT",
        "LTCUSDT", "BCHUSDT", "DOTUSDT", "UNIUSDT", "ATOMUSDT",
        "ETCUSDT", "NEARUSDT", "APTUSDT", "ARBUSDT", "OPUSDT",
        "SUIUSDT", "INJUSDT", "FILUSDT", "AAVEUSDT", "PEPEUSDT",
        "SHIBUSDT", "XLMUSDT", "HBARUSDT", "SEIUSDT", "TIAUSDT",
        "TONUSDT", "ICPUSDT", "RENDERUSDT", "FETUSDT", "GRTUSDT",
        "ALGOUSDT", "VETUSDT", "SANDUSDT", "MANAUSDT", "EOSUSDT",
        "CRVUSDT", "MKRUSDT", "SNXUSDT", "COMPUSDT", "LDOUSDT",
        "RUNEUSDT", "IMXUSDT", "JUPUSDT", "WLDUSDT", "PYTHUSDT",
        "AXSUSDT", "GALAUSDT", "GMTUSDT", "APEUSDT", "MASKUSDT",
        "DYDXUSDT", "ENSUSDT", "1INCHUSDT", "ZILUSDT", "QTUMUSDT",
        "KAVAUSDT", "EGLDUSDT", "IOTAUSDT", "XTZUSDT", "ZECUSDT",
        "DASHUSDT", "CHZUSDT", "ENJUSDT", "ANKRUSDT", "BATUSDT",
        "COTIUSDT", "STORJUSDT", "BANDUSDT", "LPTUSDT", "API3USDT",
        "ROSEUSDT", "CELOUSDT", "MINAUSDT", "FLOWUSDT", "KSMUSDT",
        "NEOUSDT", "ONTUSDT", "ICXUSDT", "RVNUSDT", "WAVESUSDT",
        "XECUSDT", "DENTUSDT", "HOTUSDT", "CELRUSDT", "SKLUSDT",
        "CTSIUSDT", "DODOUSDT", "TRBUSDT", "UMAUSDT", "YFIUSDT",
        "BICOUSDT", "HIGHUSDT", "GASUSDT", "PONDUSDT", "ACHUSDT"
    )

    private val intervals = listOf("5m", "15m", "1h")
    private val handler = Handler(Looper.getMainLooper())

    private val bg = Color.rgb(12, 18, 30)
    private val panel = Color.rgb(25, 34, 51)
    private val green = Color.rgb(45, 210, 135)
    private val red = Color.rgb(255, 90, 105)
    private val blue = Color.rgb(90, 155, 255)
    private val muted = Color.rgb(160, 175, 195)

    private lateinit var homePortfolioView: TextView
    private lateinit var homePnlView: TextView
    private lateinit var homeMarketsView: TextView
    private lateinit var homeAvailableView: TextView
    private lateinit var homePositionsView: TextView
    private lateinit var homeModeView: TextView
    private lateinit var homePairView: TextView
    private lateinit var balanceView: TextView
    private lateinit var pnlView: TextView
    private lateinit var dailyView: TextView
    private lateinit var positionsView: TextView
    private lateinit var historyView: TextView
    private lateinit var agentFloorView: TextView
    private lateinit var marketOverviewView: TextView
    private lateinit var watchlistView: TextView
    private lateinit var intelligenceView: TextView
    private lateinit var multiTimeframeView: TextView
    private lateinit var alertsView: TextView
    private lateinit var securityView: TextView
    private lateinit var autoTradeStatusView: TextView
    private lateinit var output: TextView
    private lateinit var statusView: TextView
    private lateinit var chartView: CandleChartView
    private lateinit var testnetStatusView: TextView

    private lateinit var coinSpinner: Spinner
    private lateinit var intervalSpinner: Spinner
    private lateinit var autoScan: CheckBox
    private lateinit var autoTrade: CheckBox
    private lateinit var voiceAlerts: CheckBox

    private lateinit var slInput: EditText
    private lateinit var tpInput: EditText
    private lateinit var dailyLimitInput: EditText
    private lateinit var maxPositionsInput: EditText

    private var selectedCoin = "BTCUSDT"
    private var selectedInterval = "5m"

    private var balance = 100.0
    private var realizedPnl = 0.0
    private var dailyPnl = 0.0
    private var dailyKey = ""
    private var lastAutoAction = "Waiting for first market scan"
    private var wins = 0
    private var losses = 0

    @Volatile private var scanning = false
    @Volatile private var autoScanEnabled = false
    @Volatile private var autoTradeEnabled = false
    @Volatile private var emergencyStop = false

    private var tradeAmount = 5.0
    private var fee = 0.001
    private var stopLoss = 0.02
    private var takeProfit = 0.04
    private var dailyLossLimit = 5.0
    private var maxPositions = 2

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    data class Candle(
        val time: Long,
        val open: Double,
        val high: Double,
        val low: Double,
        val close: Double,
        val volume: Double
    )

    private data class Position(
        val entry: Double,
        var quantity: Double,
        var cost: Double,
        var peakPrice: Double = entry,
        var halfTaken: Boolean = false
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
        val previousSignal: Double,
        val quoteVolume5m: Double,
        val volumeRatio: Double,
        val candleCount: Int
    )

    private val positions = mutableMapOf<String, Position>()
    private val prices = mutableMapOf<String, Double>()
    private val history = mutableListOf<String>()
    private val marketCache = mutableMapOf<String, List<Candle>>()
    private val lastSignals = mutableMapOf<String, String>()

    private val preferences by lazy {
        getSharedPreferences("GrokTradingV3", MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        loadState()
        resetDailyIfNeeded()
        initializeVoice()
        buildUI()
        updateDashboard()

        statusView.text = "● READY | PAPER TRADING"
        output.text = "V17.0 • Professional paper terminal. Configurable risk limits enabled; exchange orders remain disabled."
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
        body: View
    ) {
        val cardBackground = android.graphics.drawable.GradientDrawable().apply {
            setColor(Color.rgb(20, 29, 45))
            cornerRadius = dp(18).toFloat()
            setStroke(dp(1), Color.rgb(42, 58, 79))
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(13), dp(16), dp(14))
            background = cardBackground
            elevation = dp(2).toFloat()
        }

        box.addView(makeText(title, 13f, blue))
        box.addView(body)

        val params = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        params.bottomMargin = dp(10)
        root.addView(box, params)
    }

    private fun makeButton(
        label: String,
        action: () -> Unit
    ): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 14f
            setTextColor(Color.WHITE)
            backgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(37, 91, 145))
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener { action() }
        }
    }

    private fun makeSpinner(
        values: List<String>
    ): Spinner {
        return Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                values
            )
        }
    }

    private fun makeInput(
        value: String,
        hintText: String
    ): EditText {
        return EditText(this).apply {
            setText(value)
            hint = hintText
            textSize = 14f
            setTextColor(Color.WHITE)
            setHintTextColor(muted)
            setSingleLine(true)
            inputType =
                android.text.InputType.TYPE_CLASS_NUMBER or
                android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setPadding(dp(8), dp(5), dp(8), dp(5))
            setBackgroundColor(panel)
        }
    }

    private fun buildUI() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(18), dp(16), dp(24))
            setBackgroundColor(Color.rgb(8, 13, 23))
        }

        val shell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(8, 13, 23))
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        scroll.addView(root)
        shell.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        val bottomNav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(5), dp(5), dp(5), dp(7))
            setBackgroundColor(Color.rgb(17, 25, 39))
            elevation = dp(10).toFloat()
        }
        fun navigateTo(target: View?) {
            if (target == null) return
            val position = IntArray(2)
            val viewport = IntArray(2)
            target.getLocationOnScreen(position)
            scroll.getLocationOnScreen(viewport)
            scroll.smoothScrollTo(0, (position[1] - viewport[1] + scroll.scrollY).coerceAtLeast(0))
        }
        fun addNav(label: String, target: () -> View?) {
            val button = makeButton(label) { navigateTo(target()) }
            button.textSize = 11f
            bottomNav.addView(button, LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                setMargins(dp(2), 0, dp(2), 0)
            })
        }
        addNav("HOME") { homePortfolioView }
        addNav("MARKETS") { homeMarketsView }
        addNav("TRADE") { coinSpinner }
        addNav("HISTORY") { historyView }
        addNav("SETTINGS") { slInput }
        shell.addView(bottomNav)
        setContentView(shell)

        // V18.0 BINANCE-INSPIRED HOME DASHBOARD
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(8), dp(2), dp(16))
        }
        val brandMark = TextView(this).apply {
            text = "G"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(10, 14, 20))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(240, 185, 11))
                cornerRadius = dp(13).toFloat()
            }
        }
        header.addView(brandMark, LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(11) })
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(makeText("GROK TRADING", 19f, Color.WHITE).apply {
            setTypeface(null, Typeface.BOLD); setPadding(0, 0, 0, 0)
        })
        brand.addView(makeText("SPOT MARKET TERMINAL", 9f, muted).apply { setPadding(0, dp(2), 0, 0) })
        header.addView(brand, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(makeText("V18.0", 10f, Color.rgb(240, 185, 11)).apply {
            gravity = Gravity.CENTER
            setPadding(dp(11), dp(7), dp(11), dp(7))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(43, 37, 20)); cornerRadius = dp(12).toFloat()
                setStroke(dp(1), Color.rgb(117, 91, 22))
            }
        })
        root.addView(header)

        val statusStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(20, 27, 37)); cornerRadius = dp(12).toFloat()
                setStroke(dp(1), Color.rgb(49, 58, 70))
            }
        }
        homeModeView = makeText("● PAPER TRADING  •  LIVE ORDERS OFF", 10f, green).apply {
            setPadding(0, 0, 0, 0); setTypeface(null, Typeface.BOLD)
        }
        statusStrip.addView(homeModeView, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        statusStrip.addView(makeText("BINANCE SPOT", 9f, muted).apply { setPadding(0, 0, 0, 0) })
        root.addView(statusStrip)

        val testnetCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(9), dp(12), dp(9))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(17, 24, 34)); cornerRadius = dp(12).toFloat()
                setStroke(dp(1), Color.rgb(39, 48, 61))
            }
        }
        testnetStatusView = makeText("TESTNET: NOT CHECKED", 10f, muted).apply { setPadding(0, 0, 0, 0) }
        testnetCard.addView(testnetStatusView, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val probe = makeButton("CHECK") { checkSpotTestnet() }.apply {
            textSize = 10f
            minHeight = dp(36)
            minimumHeight = dp(36)
        }
        testnetCard.addView(probe)
        val testnetParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        testnetParams.topMargin = dp(9)
        root.addView(testnetCard, testnetParams)

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(17), dp(18), dp(17))
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(32, 39, 49), Color.rgb(19, 27, 38), Color.rgb(15, 22, 32))
            ).apply {
                cornerRadius = dp(19).toFloat()
                setStroke(dp(1), Color.rgb(65, 74, 86))
            }
            elevation = dp(2).toFloat()
        }
        hero.addView(makeText("TOTAL ESTIMATED EQUITY  ·  USDT", 10f, muted).apply {
            setPadding(0, 0, 0, dp(6))
        })
        homePortfolioView = makeText("100.0000", 32f, Color.WHITE).apply {
            setTypeface(null, Typeface.BOLD); setPadding(0, 0, 0, dp(2))
        }
        hero.addView(homePortfolioView)
        homePnlView = makeText("TOTAL P/L   +0.0000 USDT", 12f, green).apply {
            setTypeface(null, Typeface.BOLD); setPadding(0, 0, 0, dp(9))
        }
        hero.addView(homePnlView)
        hero.addView(makeText("SIMULATED ACCOUNT  ·  NOT REAL EXCHANGE FUNDS", 9f, muted).apply {
            setPadding(0, 0, 0, 0)
        })
        val heroParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        heroParams.topMargin = dp(12); heroParams.bottomMargin = dp(10)
        root.addView(hero, heroParams)

        fun metricTile(label: String, value: TextView): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(12), dp(8), dp(12))
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(Color.rgb(20, 27, 37)); cornerRadius = dp(14).toFloat()
                    setStroke(dp(1), Color.rgb(47, 56, 69))
                }
                addView(makeText(label, 9f, muted).apply { setPadding(0, 0, 0, dp(5)) })
                addView(value)
            }
        }
        homeAvailableView = makeText("100.0000", 17f, Color.WHITE).apply {
            setTypeface(null, Typeface.BOLD); setPadding(0, 0, 0, 0)
        }
        homePositionsView = makeText("0 / 2", 17f, Color.WHITE).apply {
            setTypeface(null, Typeface.BOLD); setPadding(0, 0, 0, 0)
        }
        val metricsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        metricsRow.addView(metricTile("AVAILABLE BALANCE", homeAvailableView),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(5) })
        metricsRow.addView(metricTile("OPEN POSITIONS", homePositionsView),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(5) })
        root.addView(metricsRow)

        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(10))
        }
        val scanButton = makeButton("↻  SCAN MARKETS") { scanMarkets() }.apply {
            backgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(30, 133, 100))
            setTextColor(Color.WHITE)
        }
        actionRow.addView(scanButton, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(5) })
        val stopButton = makeButton("■  STOP") { activateEmergencyStop() }.apply {
            backgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(153, 54, 62))
            setTextColor(Color.WHITE)
        }
        actionRow.addView(stopButton, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(5) })
        root.addView(actionRow)

        homePairView = makeText("BTC/USDT     -- USDT", 15f, Color.WHITE).apply {
            setTypeface(null, Typeface.BOLD); setPadding(0, dp(2), 0, dp(2))
        }
        addPanel(root, "SELECTED MARKET  /  SPOT", homePairView)
        homeMarketsView = makeText("Prices load after market scan. Tap SCAN MARKETS to refresh.", 12f, muted)
        addPanel(root, "MARKET WATCH  /  USDT PAIRS", homeMarketsView)

        statusView = makeText("● READY  |  PAPER MODE", 12f, green).apply {
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(15, 54, 48))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.rgb(36, 115, 91))
            }
        }
        root.addView(statusView)

        addPanel(
            root,
            "PAPER ACCOUNT • AVAILABLE USDT",
            TextView(this).apply {
                balanceView = this
                textSize = 27f
                setTextColor(green)
                setTypeface(null, Typeface.BOLD)
            }
        )

        addPanel(
            root,
            "ADVANCED PORTFOLIO DASHBOARD",
            TextView(this).apply {
                pnlView = this
                textSize = 14f
            }
        )

        marketOverviewView = makeText("No market scan yet. Tap SCAN ALL 100 COINS.", 13f, muted)
        addPanel(root, "MARKET BREADTH • LIVE SCAN SUMMARY", marketOverviewView)
        watchlistView = makeText("Top signals will appear after the first scan.", 13f)
        addPanel(root, "TOP OPPORTUNITIES • INDICATOR RANKING", watchlistView)
        intelligenceView = makeText("Order book and sentiment feeds are available on refresh.", 13f, muted)
        addPanel(root, "ORDER BOOK • MARKET SENTIMENT", intelligenceView)
        multiTimeframeView = makeText("Run 5m / 15m / 1h confirmation for the selected coin.", 13f, muted)
        addPanel(root, "MULTI-TIMEFRAME ANALYSIS", multiTimeframeView)
        alertsView = makeText("No alerts yet.", 13f, muted)
        addPanel(root, "SMART ALERTS • EXPLAINABLE SIGNALS", alertsView)
        securityView = makeText("PAPER ONLY • no exchange API keys stored • live orders disabled.", 13f, muted)
        addPanel(root, "SECURITY CENTER", securityView)

        addPanel(
            root,
            "DAILY RISK MONITOR",
            TextView(this).apply {
                dailyView = this
                textSize = 14f
                setTextColor(Color.YELLOW)
            }
        )

        root.addView(makeText("SELECT COIN", 14f, blue))

        coinSpinner = makeSpinner(coins)
        root.addView(coinSpinner)

        coinSpinner.onItemSelectedListener =
            object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: android.widget.AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    selectedCoin = coins[position]
                    showSelectedChart()
                }

                override fun onNothingSelected(
                    parent: android.widget.AdapterView<*>?
                ) {}
            }

        root.addView(makeText("TIMEFRAME", 14f, blue))

        intervalSpinner = makeSpinner(intervals)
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

        addPanel(
            root,
            "LIVE CANDLESTICK CHART",
            CandleChartView(this).also {
                chartView = it
                it.layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(230)
                )
            }
        )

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
            text = "AUTO PAPER TRADING • 5 USDT / SIMULATION"
            setTextColor(green)
            buttonTintList =
                android.content.res.ColorStateList.valueOf(green)

            setOnCheckedChangeListener { _, checked ->
                if (checked && emergencyStop) {
                    isChecked = false
                    Toast.makeText(this@MainActivity, "Emergency stop is active. Use CLEAR EMERGENCY STOP first.", Toast.LENGTH_LONG).show()
                    return@setOnCheckedChangeListener
                }
                autoTradeEnabled = checked
                if (checked) {
                    lastAutoAction = "Auto mode enabled; starting automatic market scans"
                    autoScan.isChecked = true
                } else {
                    lastAutoAction = "Auto mode paused by user"
                }
                updateDashboard()
                Toast.makeText(
                    this@MainActivity,
                    if (checked) "Auto Paper Trading ON • Auto Scan started"
                    else "Paper Trading OFF",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        root.addView(autoTrade)

        autoTradeStatusView = makeText("Auto mode is OFF. Turn it ON to scan and trade automatically.", 13f, muted)
        addPanel(root, "AUTO TRADE MONITOR", autoTradeStatusView)

        voiceAlerts = CheckBox(this).apply {
            text = "TAMIL VOICE ALERTS"
            setTextColor(Color.WHITE)
            buttonTintList =
                android.content.res.ColorStateList.valueOf(blue)
        }
        root.addView(voiceAlerts)

        root.addView(
            makeButton("SCAN ALL 100 COINS") {
                scanMarkets()
            }
        )

        root.addView(
            makeButton("BACKTEST SELECTED COIN") {
                runBacktest()
            }
        )
        root.addView(makeButton("MULTI-TIMEFRAME ANALYSIS") { runMultiTimeframe() })
        root.addView(makeButton("EXPORT TRADE HISTORY CSV") { exportTradeHistoryCsv() })
        root.addView(makeButton("REFRESH ORDER BOOK + SENTIMENT") { refreshIntelligence() })
        root.addView(makeButton("EMERGENCY STOP • DISABLE AUTO MODE") { activateEmergencyStop() })
        root.addView(makeButton("CLEAR EMERGENCY STOP • MANUAL RESUME") { confirmClearEmergencyStop() })

        root.addView(
            makeButton("CLOSE ALL PAPER POSITIONS") {
                val current = positions.keys.toList()
                for (symbol in current) {
                    val price = prices[symbol]
                    if (price != null) {
                        closePosition(symbol, price)
                    }
                }
                persistState()
                updateDashboard()
                output.text = "All available paper positions closed."
            }
        )

        root.addView(
            makeButton("RESET PAPER ACCOUNT") {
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
                output.text = "Paper account reset to 100 USDT."
            }
        )

        root.addView(makeText("RISK MANAGEMENT SETTINGS", 18f, blue))

        root.addView(makeText("Stop Loss (%)", 13f))
        slInput = makeInput("2", "Example: 2")
        root.addView(slInput)

        root.addView(makeText("Take Profit (%)", 13f))
        tpInput = makeInput("4", "Example: 4")
        root.addView(tpInput)

        root.addView(makeText("Maximum Daily Loss (USDT)", 13f))
        dailyLimitInput = makeInput(format(dailyLossLimit), "Example: 5")
        slInput.setText(format(stopLoss * 100.0))
        tpInput.setText(format(takeProfit * 100.0))
        root.addView(dailyLimitInput)

        root.addView(makeText("Maximum Open Positions (1–5)", 13f))
        maxPositionsInput = makeInput(maxPositions.toString(), "Example: 2")
        root.addView(maxPositionsInput)

        root.addView(
            makeButton("APPLY RISK SETTINGS") {
                applyRiskSettings()
            }
        )

        root.addView(makeText("MARKET ANALYSIS", 19f, blue))

        output = makeText("Waiting for market data...", 13f)
        addPanel(root, "AI INDICATOR ANALYSIS", output)
        agentFloorView = makeText("10-seat rule-based floor ready. Waiting for a paper signal.", 12f, muted)
        addPanel(root, "10-AGENT FLOOR • RISK HAS FINAL VETO", agentFloorView)

        positionsView = makeText("No open positions.", 13f)
        addPanel(root, "OPEN POSITIONS | MAX $maxPositions", positionsView)

        historyView = makeText("No trades yet.", 13f)
        addPanel(root, "TRADE HISTORY", historyView)

        root.addView(
            makeText(
                "TRADE SIZE: 5 USDT | FEE: 0.1%",
                12f,
                muted
            )
        )

        val modeNotice = makeText(
            "PAPER MODE ONLY • LIVE ORDERS DISABLED • V17.0",
            11f,
            Color.rgb(255, 205, 110)
        ).apply {
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(12), dp(10), dp(12))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(59, 43, 22))
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.rgb(125, 91, 39))
            }
        }
        root.addView(modeNotice)
    }

    private fun initializeVoice() {
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val result = tts?.setLanguage(Locale("ta", "IN"))
                ttsReady =
                    result != TextToSpeech.LANG_MISSING_DATA &&
                    result != TextToSpeech.LANG_NOT_SUPPORTED
            }
        }
    }

    private fun speak(message: String) {
        if (voiceAlerts.isChecked && ttsReady) {
            tts?.speak(
                message,
                TextToSpeech.QUEUE_ADD,
                null,
                "grok_${System.currentTimeMillis()}"
            )
        }
    }

    private fun applyRiskSettings() {
        val sl = slInput.text.toString().toDoubleOrNull()
        val tp = tpInput.text.toString().toDoubleOrNull()
        val daily = dailyLimitInput.text.toString().toDoubleOrNull()
        val maxOpen = maxPositionsInput.text.toString().toIntOrNull()

        if (sl == null || tp == null || daily == null || maxOpen == null ||
            sl < 0.2 || tp < 0.5 || daily < 0.5 ||
            sl > 10 || tp > 20 || daily > 10 || maxOpen !in 1..5 || tp <= sl
        ) {
            Toast.makeText(
                this,
                "Enter valid risk values.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        stopLoss = sl / 100.0
        takeProfit = tp / 100.0
        dailyLossLimit = daily
        maxPositions = maxOpen
        persistState()

        Toast.makeText(
            this,
            "Risk settings saved: SL ${format(stopLoss * 100)}% • TP ${format(takeProfit * 100)}% • Daily loss ${format(dailyLossLimit)} USDT • Max positions $maxPositions.",
            Toast.LENGTH_SHORT
        ).show()

        updateDashboard()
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
    ): List<Candle> {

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
            val candles = mutableListOf<Candle>()
            val now = System.currentTimeMillis()

            for (i in 0 until array.length()) {
                val item = array.getJSONArray(i)

                val closeTime = item.getLong(6)

                // Ignore the currently forming candle.
                if (closeTime <= now) {
                    candles.add(
                        Candle(
                            item.getLong(0),
                            item.getString(1).toDouble(),
                            item.getString(2).toDouble(),
                            item.getString(3).toDouble(),
                            item.getString(4).toDouble(),
                            item.getString(5).toDouble()
                        )
                    )
                }
            }

            return candles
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
            val g = max(0.0, change)
            val l = max(0.0, -change)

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
        candles: List<Candle>
    ): Market {

        val closes = candles.map { it.close }

        val ema12 = emaSeries(closes, 12)
        val ema26 = emaSeries(closes, 26)

        val macdSeries = closes.indices.map {
            ema12[it] - ema26[it]
        }

        val signalSeries = emaSeries(macdSeries, 9)
        val ema20 = emaSeries(closes, 20)
        val ema50 = emaSeries(closes, 50)

        val last = closes.lastIndex

        val quoteVolumes = candles.map { it.close * it.volume }
        val recentFiveQuoteVolume = quoteVolumes.takeLast(5).sum()
        val previousTwentyAverage = quoteVolumes.dropLast(1).takeLast(20).average().takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        val latestVolumeRatio = if (previousTwentyAverage > 0.0) quoteVolumes.last() / previousTwentyAverage else 0.0

        return Market(
            symbol, closes[last], calculateRsi(closes), macdSeries[last], signalSeries[last],
            ema20[last], ema50[last], macdSeries[last - 1], signalSeries[last - 1],
            recentFiveQuoteVolume, latestVolumeRatio, candles.size
        )
    }

    private fun getSignal(m: Market): String {
        val bullishCross = m.macd > m.signal && m.previousMacd <= m.previousSignal
        val bearishCross = m.macd < m.signal && m.previousMacd >= m.previousSignal
        val candles = marketCache[m.symbol] ?: emptyList()
        val v13 = V13Indicators.calculate(candles)
        val trendConfirmed = m.price > v13.vwap && v13.supertrendBullish && v13.adxProxy >= 15.0
        return when {
            bullishCross && m.ema20 > m.ema50 && m.rsi in 30.0..65.0 && trendConfirmed -> "BUY"
            bearishCross -> "SELL"
            else -> "HOLD"
        }
    }

    private fun getStrength(m: Market): Int {
        var score = 0
        if (m.ema20 > m.ema50) score++
        if (m.macd > m.signal) score++
        if (m.rsi in 30.0..65.0) score++
        val data = marketCache[m.symbol]
        if (data != null) {
            val v13 = V13Indicators.calculate(data)
            if (m.price > v13.vwap) score++
            if (v13.supertrendBullish) score++
            if (v13.adxProxy >= 20.0) score++
        }
        return score
    }

    private fun assessAgentFloor(m: Market, signal: String): AgentFloorDecision {
        return AgentFloor.assess(
            symbol = m.symbol, price = m.price, signal = signal, rsi = m.rsi,
            emaBullish = m.ema20 > m.ema50, macdBullish = m.macd > m.signal,
            quoteVolume5m = m.quoteVolume5m, volumeRatio = m.volumeRatio,
            candleCount = m.candleCount, tradeSize = tradeAmount,
            dailyLossHit = dailyPnl <= -dailyLossLimit,
            positionsAtLimit = positions.size >= maxPositions,
            balanceSufficient = balance >= tradeAmount * (1.0 + fee)
        )
    }

    // Safe V16.0 readiness probe: public Spot Testnet endpoints only.
    // This deliberately does not accept/store API keys or submit orders.
    private fun checkSpotTestnet() {
        testnetStatusView.text = "TESTNET: CHECKING..."
        testnetStatusView.setTextColor(blue)
        thread {
            var resultText = "TESTNET: CONNECTION FAILED"
            var success = false
            try {
                val ping = URL("https://testnet.binance.vision/api/v3/ping")
                    .openConnection() as HttpURLConnection
                ping.requestMethod = "GET"
                ping.connectTimeout = 7000
                ping.readTimeout = 7000
                val pingCode = ping.responseCode
                ping.disconnect()
                if (pingCode !in 200..299) throw Exception("Ping HTTP $pingCode")

                val time = URL("https://testnet.binance.vision/api/v3/time")
                    .openConnection() as HttpURLConnection
                time.requestMethod = "GET"
                time.connectTimeout = 7000
                time.readTimeout = 7000
                val timeCode = time.responseCode
                val timeBody = if (timeCode in 200..299) {
                    time.inputStream.bufferedReader().use { it.readText() }
                } else ""
                time.disconnect()
                if (timeCode !in 200..299) throw Exception("Time HTTP $timeCode")
                val serverTime = JSONObject(timeBody).optLong("serverTime", 0L)
                if (serverTime <= 0L) throw Exception("Invalid server time")
                success = true
                resultText = "TESTNET: ONLINE • PUBLIC API OK\nServer time: " +
                    SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(serverTime))
            } catch (e: Exception) {
                resultText = "TESTNET: UNAVAILABLE\n" + (e.message ?: "Network error")
            }
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    testnetStatusView.text = resultText
                    testnetStatusView.setTextColor(if (success) green else red)
                    output.text = resultText +
                        "\n\nSafety: This is a public connectivity test only. No API credentials or orders are used. Paper trading remains unchanged."
                }
            }
        }
    }

    private fun scanMarkets() {
        if (emergencyStop) {
            Toast.makeText(this, "Emergency Stop is active. Automatic scan blocked.", Toast.LENGTH_SHORT).show()
            return
        }
        if (scanning) return

        scanning = true
        statusView.text = "● CONNECTING TO MARKET..."
        output.text = "Scanning all 100 USDT Spot pairs on Binance selected timeframe...\nPlease wait."

        val interval = selectedInterval

        thread {
            val results = mutableListOf<Market>()
            val errors = mutableListOf<String>()
            val newCandles = mutableMapOf<String, List<Candle>>()
            val pool = Executors.newFixedThreadPool(4)

            try {
                val futures = coins.map { symbol ->
                    pool.submit<Pair<Market, List<Candle>>> {
                        val candles = fetchCandles(symbol, interval)
                        if (candles.size < 60) {
                            throw Exception("Not enough candles")
                        }

                        Pair(
                            calculateMarket(symbol, candles),
                            candles
                        )
                    }
                }

                for (i in futures.indices) {
                    try {
                        val result = futures[i].get()
                        results.add(result.first)
                        newCandles[result.first.symbol] = result.second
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

                if (isFinishing || isDestroyed) return@runOnUiThread

                if (results.isEmpty()) {
                    statusView.text = "● CONNECTION ERROR"
                    output.text = errors.joinToString("\n")
                    return@runOnUiThread
                }

                resetDailyIfNeeded()
                marketCache.putAll(newCandles)

                statusView.text =
                    "● LIVE DATA | ${formatTime()}"

                val report = StringBuilder()

                for (m in results) {
                    prices[m.symbol] = m.price

                    val signal = getSignal(m)
                    val score = getStrength(m)
                    val floor = assessAgentFloor(m, signal)
                    val extra = V13Indicators.calculate(newCandles[m.symbol] ?: emptyList())
                    agentFloorView.text = "${m.symbol} | ${if (floor.approved) "APPROVED" else if (signal == "BUY") "RISK VETO" else "WAIT"}\n${floor.report}"

                    val previous = lastSignals[m.symbol]
                    if (previous != null && previous != signal &&
                        signal != "HOLD"
                    ) {
                        alertsView.text = "[" + formatTime() + "] " + m.symbol + " " + signal + " | RSI " + format(m.rsi) + " | EMA " + (if (m.ema20 > m.ema50) "BULL" else "BEAR") + "\n" + alertsView.text.take(800)
                        speak("${m.symbol} ${signal} signal")
                    }
                    lastSignals[m.symbol] = signal

                    if (autoTradeEnabled) {
                        processTrade(m, floor)
                    }

                    report.append(
                        "\n${m.symbol}\n" +
                        "Price: ${format(m.price)} USDT\n" +
                        "RSI: ${format(m.rsi)}\n" +
                        "MACD: ${format(m.macd)}\n" +
                        "Signal line: ${format(m.signal)}\n" +
                        "EMA20: ${format(m.ema20)}\n" +
                        "EMA50: ${format(m.ema50)}\n" +
                        "Trend: ${if (m.ema20 > m.ema50) "BULLISH" else "BEARISH"}\n" +
                        "AI Indicator Signal: $signal\n" +
                        "Indicator Score: $score/6\n" +
                        "Indicator Agreement: ${score * 100 / 6}%\n" +
                        "VWAP: ${format(extra.vwap)} | Bollinger: ${format(extra.bbLower)} - ${format(extra.bbUpper)}\n" +
                        "ATR: ${format(extra.atr)} | ADX proxy: ${format(extra.adxProxy)} | Supertrend: ${if (extra.supertrendBullish) "BULL" else "BEAR"}\n" +
                        "5-candle Quote Volume: ${format(m.quoteVolume5m)} USDT proxy\n" +
                        "Latest/20-bar Volume: ${format(m.volumeRatio)}x\n" +
                        "10-Agent: ${if (floor.approved) "APPROVED" else if (signal == "BUY") "VETO" else "WAIT"}\n" +
                        "Position: ${if (positions.containsKey(m.symbol)) "OPEN" else "NONE"}\n" +
                        "----------------------\n"
                    )
                }

                if (errors.isNotEmpty()) {
                    report.append("\nUnavailable:\n")
                    report.append(errors.joinToString("\n"))
                }

                val buyCount = results.count { getSignal(it) == "BUY" }
                val sellCount = results.count { getSignal(it) == "SELL" }
                val holdCount = results.size - buyCount - sellCount
                val bullishCount = results.count { it.ema20 > it.ema50 }
                val avgRsi = results.map { it.rsi }.average()
                val aboveVwap = results.count { m -> m.price > V13Indicators.calculate(newCandles[m.symbol] ?: emptyList()).vwap }
                marketOverviewView.text =
                    "Pairs loaded: ${results.size}/${coins.size} | Unavailable: ${errors.size}\n" +
                    "BUY: $buyCount   SELL: $sellCount   HOLD: $holdCount\n" +
                    "Bullish EMA trend: $bullishCount/${results.size} | Bearish: ${results.size - bullishCount}\n" +
                    "Average RSI: ${format(avgRsi)} | Above VWAP: $aboveVwap\n" +
                    "Timeframe: $interval | Last refresh: ${formatTime()}\n" +
                    "Last refresh: ${formatTime()}"

                watchlistView.text = results
                    .sortedWith(compareByDescending<Market> { getStrength(it) }.thenBy { kotlin.math.abs(it.rsi - 50.0) })
                    .take(8)
                    .joinToString("\n") { m ->
                        val signal = getSignal(m)
                        val score = getStrength(m)
                        "${m.symbol}  •  $signal  •  confidence ${score * 100 / 6}%  •  RSI ${format(m.rsi)}  •  ${if (m.ema20 > m.ema50) "BULL" else "BEAR"}"
                    }

                output.text = report.toString()
                showSelectedChart()
                updateDashboard()
                persistState()
            }
        }
    }

    private fun exportTradeHistoryCsv() {
        if (history.isEmpty()) {
            Toast.makeText(this, "No trade history to export yet.", Toast.LENGTH_SHORT).show()
            return
        }
        fun csv(value: String): String = "\"" + value.replace("\"", "\"\"") + "\""
        val content = buildString {
            append("timestamp,record\n")
            history.asReversed().forEach { row ->
                append(csv(formatTime())).append(",").append(csv(row)).append("\n")
            }
        }
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(android.content.Intent.EXTRA_SUBJECT, "Grok Trading AI V17.0 Paper Trade History")
            putExtra(android.content.Intent.EXTRA_TEXT, content)
        }
        startActivity(android.content.Intent.createChooser(send, "Export paper trade history"))
    }

    private fun confirmClearEmergencyStop() {
        if (!emergencyStop) {
            Toast.makeText(this, "Emergency stop is already clear.", Toast.LENGTH_SHORT).show()
            return
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("Clear Emergency Stop?")
            .setMessage("This only unlocks the app. Auto Scan and Auto Paper Trading will remain OFF. You must enable them manually.")
            .setNegativeButton("CANCEL", null)
            .setPositiveButton("CLEAR STOP") { _, _ -> clearEmergencyStop() }
            .show()
    }

    private fun clearEmergencyStop() {
        emergencyStop = false
        autoTradeEnabled = false
        autoScanEnabled = false
        handler.removeCallbacks(autoRunnable)
        if (::autoTrade.isInitialized) autoTrade.isChecked = false
        if (::autoScan.isInitialized) autoScan.isChecked = false
        lastAutoAction = "Emergency stop cleared manually • auto modes remain OFF"
        if (::alertsView.isInitialized) {
            alertsView.text = "[" + formatTime() + "] Emergency stop cleared manually. Auto modes remain OFF."
        }
        if (::statusView.isInitialized) {
            statusView.text = "● PAPER MODE READY • AUTO OFF"
            statusView.setTextColor(green)
        }
        if (::output.isInitialized) {
            output.text = "EMERGENCY STOP CLEARED\nAuto Scan OFF • Auto Paper Trading OFF\nNo automatic trades will start until you enable a mode manually."
        }
        if (::autoTradeStatusView.isInitialized) updateDashboard()
        persistState()
        Toast.makeText(this, "Emergency stop cleared • Auto modes remain OFF", Toast.LENGTH_LONG).show()
    }

    private fun activateEmergencyStop() {
        // Latch the stop before touching UI so an in-flight scan cannot open new trades.
        emergencyStop = true
        autoTradeEnabled = false
        autoScanEnabled = false
        handler.removeCallbacks(autoRunnable)

        if (::autoTrade.isInitialized) autoTrade.isChecked = false
        if (::autoScan.isInitialized) autoScan.isChecked = false

        lastAutoAction = "EMERGENCY STOP ACTIVE • new auto entries blocked"
        if (::alertsView.isInitialized) {
            alertsView.text = "[" + formatTime() + "] EMERGENCY STOP activated. New auto trades blocked."
        }
        if (::output.isInitialized) {
            output.text = "EMERGENCY STOP ACTIVE\nAuto Scan OFF • Auto Paper Trading OFF\nNew automatic paper entries are blocked. Existing paper positions remain open."
        }
        if (::statusView.isInitialized) {
            statusView.text = "● EMERGENCY STOP ACTIVE"
            statusView.setTextColor(red)
        }
        if (::autoTradeStatusView.isInitialized) updateDashboard()
        persistState()
        Toast.makeText(this, "EMERGENCY STOP ACTIVE • Auto trading disabled", Toast.LENGTH_LONG).show()
    }

    private fun runMultiTimeframe() {
        val symbol = selectedCoin
        multiTimeframeView.text = "Fetching 5m / 15m / 1h for " + symbol + "..."
        thread {
            val lines = mutableListOf<String>()
            for (tf in listOf("5m", "15m", "1h")) {
                try {
                    val candles = fetchCandles(symbol, tf)
                    if (candles.size >= 60) {
                        val m = calculateMarket(symbol, candles)
                        lines += tf + ": EMA " + (if (m.ema20 > m.ema50) "BULL" else "BEAR") + " | RSI " + format(m.rsi) + " | MACD " + (if (m.macd > m.signal) "BULL" else "BEAR")
                    } else lines += tf + ": insufficient candles"
                } catch (e: Exception) { lines += tf + ": unavailable (" + e.message + ")" }
            }
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    val bullish = lines.count { it.contains("EMA BULL") }
                    multiTimeframeView.text = lines.joinToString("\n") + "\nConsensus: " + (if (bullish >= 2) "2+ timeframes bullish" else "mixed / wait")
                }
            }
        }
    }

    private fun refreshIntelligence() {
        val symbol = selectedCoin
        intelligenceView.text = "Loading order book and sentiment feeds..."
        thread {
            val lines = mutableListOf<String>()
            try {
                val c = URL("https://data-api.binance.vision/api/v3/depth?symbol=" + symbol + "&limit=5").openConnection() as HttpURLConnection
                c.connectTimeout = 7000
                c.readTimeout = 7000
                val j = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                c.disconnect()
                val bids = j.getJSONArray("bids")
                val asks = j.getJSONArray("asks")
                var bidQty = 0.0
                var askQty = 0.0
                for (i in 0 until bids.length()) bidQty += bids.getJSONArray(i).getString(1).toDouble()
                for (i in 0 until asks.length()) askQty += asks.getJSONArray(i).getString(1).toDouble()
                val bid = bids.getJSONArray(0).getString(0).toDouble()
                val ask = asks.getJSONArray(0).getString(0).toDouble()
                val mid = (bid + ask) / 2.0
                val spread = if (mid > 0.0) (ask - bid) / mid * 100.0 else 0.0
                lines += "ORDER BOOK " + symbol + " | Bid qty " + format(bidQty) + " | Ask qty " + format(askQty) + " | Imbalance " + format(if (bidQty + askQty > 0.0) (bidQty - askQty) / (bidQty + askQty) * 100.0 else 0.0) + "% | Spread " + format(spread) + "%"
            } catch (e: Exception) { lines += "ORDER BOOK unavailable: " + e.message }
            try {
                val c = URL("https://api.alternative.me/fng/?limit=1").openConnection() as HttpURLConnection
                c.connectTimeout = 7000
                c.readTimeout = 7000
                val j = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                c.disconnect()
                val item = j.getJSONArray("data").getJSONObject(0)
                lines += "FEAR & GREED " + item.optString("value") + " (" + item.optString("value_classification") + ")"
            } catch (_: Exception) { lines += "FEAR & GREED feed unavailable" }
            try {
                val c = URL("https://api.coingecko.com/api/v3/global").openConnection() as HttpURLConnection
                c.connectTimeout = 7000
                c.readTimeout = 7000
                val j = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                c.disconnect()
                val btc = j.getJSONObject("data").getJSONObject("market_cap_percentage").optDouble("btc", Double.NaN)
                lines += "BTC DOMINANCE " + (if (btc.isFinite()) format(btc) + "%" else "unavailable")
            } catch (_: Exception) { lines += "BTC dominance feed unavailable" }
            runOnUiThread { if (!isFinishing && !isDestroyed) intelligenceView.text = lines.joinToString("\n") }
        }
    }

    private fun showSelectedChart() {
        val candles = marketCache[selectedCoin] ?: emptyList()
        chartView.setCandles(selectedCoin, candles)
    }

    private fun processTrade(m: Market, floor: AgentFloorDecision) {
        if (emergencyStop || !autoTradeEnabled) return
        val signal = getSignal(m)
        val existing = positions[m.symbol]
        if (existing != null) {
            existing.peakPrice = max(existing.peakPrice, m.price)
            val change = (m.price - existing.entry) / existing.entry
            when {
                change <= -stopLoss -> closePosition(m.symbol, m.price)
                existing.halfTaken && m.price <= existing.peakPrice * 0.85 -> closePosition(m.symbol, m.price)
                !existing.halfTaken && change >= takeProfit -> closeHalfPosition(m.symbol, m.price)
                signal == "SELL" -> closePosition(m.symbol, m.price)
                else -> lastAutoAction = "HOLDING ${m.symbol} • P/L ${format(change * 100)}% • Peak ${format(existing.peakPrice)}"
            }
            return
        }

        if (dailyPnl <= -dailyLossLimit) {
            lastAutoAction = "Paused: daily loss limit reached"
            autoTradeEnabled = false
            autoTrade.isChecked = false
            speak("Daily loss limit reached")
            return
        }

        if (signal == "BUY") {
            agentFloorView.text = "${m.symbol} | ${if (floor.approved) "APPROVED" else "RISK VETO"}\n${floor.report}"
            if (floor.approved) openPosition(m.symbol, m.price)
            else {
                lastAutoAction = "RISK VETO: ${m.symbol} • ${floor.vetoReasons.joinToString("; ")}"
                addHistory("VETO ${m.symbol} | ${floor.vetoReasons.joinToString("; ")}")
            }
        } else if (signal == "SELL") {
            lastAutoAction = "SELL signal ${m.symbol}, no open position to close"
        } else {
            lastAutoAction = "Scanning ${m.symbol}: HOLD • waiting for BUY/SELL setup"
        }
    }

    private fun openPosition(symbol: String, price: Double) {
        if (price <= 0.0 || positions.containsKey(symbol)) return
        if (positions.size >= maxPositions) return

        val snapshot = V13Indicators.calculate(marketCache[symbol] ?: emptyList())
        val equity = balance + positions.entries.sumOf { it.value.quantity * (prices[it.key] ?: it.value.entry) }
        val stopDistance = max(price * stopLoss, snapshot.atr * 2.0)
        val riskBudget = equity * 0.01
        val notional = min(tradeAmount, if (stopDistance > 0.0) riskBudget * price / stopDistance else tradeAmount)
        if (notional < 1.0) return
        val cost = notional * (1.0 + fee)
        if (balance < cost) return

        val quantity = notional / price
        balance -= cost

        positions[symbol] = Position(
            price,
            quantity,
            cost
        )
        lastAutoAction = "PAPER BUY opened: $symbol @ ${format(price)}"

        addHistory("BUY $symbol @ ${format(price)} | Qty: ${format(quantity)} | Risk-sized notional: ${format(notional)} USDT | Locked: ${format(cost)} USDT")
        alertsView.text = "[" + formatTime() + "] BUY paper setup: " + symbol + "\n" + alertsView.text.take(800)
        speak("$symbol paper buy opened")
    }

    private fun closeHalfPosition(symbol: String, price: Double) {
        val position = positions[symbol] ?: return
        if (price <= 0.0 || position.halfTaken || position.quantity <= 0.0) return
        val sellQuantity = position.quantity / 2.0
        val allocatedCost = position.cost / 2.0
        val proceeds = sellQuantity * price * (1.0 - fee)
        val pnl = proceeds - allocatedCost
        balance += proceeds
        realizedPnl += pnl
        dailyPnl += pnl
        if (pnl >= 0.0) wins++ else losses++
        position.quantity -= sellQuantity
        position.cost -= allocatedCost
        position.halfTaken = true
        addHistory("PARTIAL SELL $symbol @ ${format(price)} | 50% original quantity | P/L ${format(pnl)} USDT")
        lastAutoAction = "Take-profit target reached: sold half of $symbol; trailing remaining half 15% below peak"
        speak("$symbol target reached. Half position sold.")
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
        lastAutoAction = "PAPER SELL closed: $symbol • P/L ${format(pnl)} USDT"

        val exitFee = position.quantity * price * fee
        alertsView.text = "[" + formatTime() + "] Paper position closed: " + symbol + " | P/L " + format(pnl) + " USDT\n" + alertsView.text.take(800)
        addHistory(
            "SELL $symbol @ ${format(price)} | Exit fee: ${format(exitFee)} USDT | " +
            "P/L: ${format(pnl)} USDT"
        )

        speak(
            "$symbol position closed. " +
            "Profit loss ${format(pnl)} USDT"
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

        val locked = positions.values.sumOf { it.cost }
        val totalPnl = realizedPnl + unrealized
        val equity = balance +
            positions.entries.sumOf {
                it.value.quantity *
                    (prices[it.key] ?: it.value.entry) *
                    (1.0 - fee)
            }

        balanceView.text = "${format(balance)} USDT"
        homeAvailableView.text = format(balance)
        homePositionsView.text = "${positions.size} / $maxPositions"
        homePortfolioView.text = "${format(equity)} USDT"
        val selectedPrice = prices[selectedCoin]
        homePairView.text = "$selectedCoin   " + (selectedPrice?.let { "${format(it)} USDT" } ?: "Waiting for scan")
        homePnlView.text = "Total P/L  ${if (totalPnl >= 0) "+" else ""}${format(totalPnl)} USDT"
        homePnlView.setTextColor(if (totalPnl >= 0) green else red)
        homeModeView.text = if (emergencyStop) "● EMERGENCY STOP ACTIVE  |  PAPER ONLY"
            else if (autoTradeEnabled) "● AUTO PAPER TRADING ON  |  LIVE ORDERS DISABLED"
            else "● PAPER ACCOUNT  |  AUTO MODE OFF"
        homeModeView.setTextColor(if (emergencyStop) Color.rgb(255, 110, 110) else green)
        val topMarkets = prices.entries.sortedByDescending { it.value }.take(8)
        homeMarketsView.text = if (topMarkets.isEmpty()) {
            "No prices loaded yet. Tap SCAN to refresh market data."
        } else {
            topMarkets.joinToString("\\n") { (symbol, price) ->
                "$symbol      ${format(price)} USDT"
            }
        }

        pnlView.text =
            "Available USDT: ${format(balance)}\n" +
            "Locked USDT: ${format(locked)}\n" +
            "Total Equity (after estimated exit fee): ${format(equity)} USDT\n" +
            "Realized P/L: ${format(realizedPnl)} USDT\n" +
            "Unrealized P/L: ${format(unrealized)} USDT\n" +
            "Total P/L: ${format(totalPnl)} USDT\n" +
            "Win Rate: ${if (wins + losses == 0) 0 else wins * 100 / (wins + losses)}%\n" +
            "Wins: $wins | Losses: $losses"

        dailyView.text =
            "Today's P/L: ${format(dailyPnl)} USDT\n" +
            "Daily loss limit: -${format(dailyLossLimit)} USDT\n" +
            "Positions: ${positions.size}/$maxPositions\n" +
            "Auto Paper Trading: ${if (autoTradeEnabled) "ON" else "OFF"}"

        autoTradeStatusView.text =
            "Mode: ${if (autoTradeEnabled) "AUTO PAPER TRADING ON" else "OFF"}\n" +
            "Scan: ${if (autoScanEnabled) "Automatic every 60 seconds" else "Manual"}\n" +
            "Last action: $lastAutoAction\n" +
            "Open positions: ${positions.size}/$maxPositions\n" +
            "Note: Indicator-based simulation; not real Binance orders."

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

        securityView.text = "Mode: PAPER ONLY • Live orders disabled\nEmergency stop: " + (if (emergencyStop) "ACTIVE" else "ready") + "\nStored exchange API keys: NONE\nPaper data: local SharedPreferences"

        historyView.text =
            if (history.isEmpty()) {
                "No trades yet."
            } else {
                history.joinToString("\n\n")
            }
    }

    private fun runBacktest() {
        val candles = marketCache[selectedCoin]

        if (candles == null || candles.size < 60) {
            Toast.makeText(
                this,
                "Scan market first to download candles.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val closes = candles.map { it.close }
        val ema20 = emaSeries(closes, 20)
        val ema50 = emaSeries(closes, 50)

        var virtualCash = 100.0
        var quantity = 0.0
        var entryCost = 0.0
        var completedTrades = 0
        var winningTrades = 0
        var losingTrades = 0
        var grossWins = 0.0
        var grossLosses = 0.0
        var equityPeak = 100.0
        var maxDrawdown = 0.0

        for (i in 51 until closes.size) {
            val buyCross =
                ema20[i] > ema50[i] &&
                ema20[i - 1] <= ema50[i - 1]

            val sellCross =
                ema20[i] < ema50[i] &&
                ema20[i - 1] >= ema50[i - 1]

            val price = closes[i]

            if (quantity == 0.0 && buyCross) {
                val cost = min(1.0, virtualCash / (1.0 + fee))
                if (cost > 0.0) {
                    quantity = cost / price
                    entryCost = cost * (1.0 + fee)
                    virtualCash -= entryCost
                }
            } else if (quantity > 0.0 && sellCross) {
                val proceeds = quantity * price * (1.0 - fee)
                val pnl = proceeds - entryCost
                virtualCash += proceeds

                completedTrades++
                if (pnl >= 0) { winningTrades++; grossWins += pnl } else { losingTrades++; grossLosses += -pnl }

                quantity = 0.0
                entryCost = 0.0
            }
            val markedEquity = virtualCash + quantity * price
            equityPeak = max(equityPeak, markedEquity)
            if (equityPeak > 0.0) maxDrawdown = max(maxDrawdown, (equityPeak - markedEquity) / equityPeak * 100.0)
        }

        if (quantity > 0.0) {
            val proceeds = quantity * closes.last() * (1.0 - fee)
            val pnl = proceeds - entryCost
            virtualCash += proceeds

            completedTrades++
            if (pnl >= 0) { winningTrades++; grossWins += pnl } else { losingTrades++; grossLosses += -pnl }
        }

        val profit = virtualCash - 100.0
        val profitFactor = if (grossLosses > 0.0) grossWins / grossLosses else if (grossWins > 0.0) Double.POSITIVE_INFINITY else 0.0

        output.text =
            "BACKTEST RESULT | $selectedCoin\n\n" +
            "Strategy: EMA 20 / EMA 50 Crossover\n" +
            "Timeframe: $selectedInterval\n" +
            "Candles tested: ${candles.size}\n" +
            "Starting balance: 100 USDT\n" +
            "Final balance: ${format(virtualCash)} USDT\n" +
            "Net P/L: ${format(profit)} USDT\n" +
            "Completed trades: $completedTrades\n" +
            "Winning trades: $winningTrades\n" +
            "Losing trades: $losingTrades\n" +
            "Win rate: ${if (completedTrades == 0) 0 else winningTrades * 100 / completedTrades}%\n" +
            "Profit factor: ${if (profitFactor.isInfinite()) "N/A (no losses)" else format(profitFactor)}\n" +
            "Maximum drawdown: ${format(maxDrawdown)}%\n\n" +
            "Historical simulation only. Not a prediction."

        Toast.makeText(
            this,
            "Backtest completed",
            Toast.LENGTH_SHORT
        ).show()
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
                    .put("peakPrice", p.peakPrice)
                    .put("halfTaken", p.halfTaken)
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
            .putFloat("stopLoss", stopLoss.toFloat())
            .putFloat("takeProfit", takeProfit.toFloat())
            .putFloat("dailyLossLimit", dailyLossLimit.toFloat())
            .putInt("maxPositions", maxPositions)
            .putBoolean("emergencyStop", emergencyStop)
            .putString("lastAutoAction", lastAutoAction)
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
        stopLoss = preferences.getFloat("stopLoss", 0.02f).toDouble()
        takeProfit = preferences.getFloat("takeProfit", 0.04f).toDouble()
        dailyLossLimit = preferences.getFloat("dailyLossLimit", 5f).toDouble()
        maxPositions = preferences.getInt("maxPositions", 2).coerceIn(1, 5)
        emergencyStop = preferences.getBoolean("emergencyStop", false)
        lastAutoAction = preferences.getString("lastAutoAction", "Waiting for first market scan") ?: "Waiting for first market scan"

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
                    item.getDouble("cost"),
                    item.optDouble("peakPrice", item.getDouble("entry")),
                    item.optBoolean("halfTaken", false)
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
        persistState()
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacks(autoRunnable)
        persistState()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }

    // Custom Android Canvas Candlestick Chart
    inner class CandleChartView(context: Context) : View(context) {

        private val candlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        private var candles: List<Candle> = emptyList()
        private var coinName = ""

        init {
            setBackgroundColor(panel)

            textPaint.color = Color.WHITE
            textPaint.textSize = dp(10).toFloat()

            gridPaint.color = Color.rgb(55, 68, 88)
            gridPaint.strokeWidth = dp(1).toFloat()
        }

        fun setCandles(
            name: String,
            data: List<Candle>
        ) {
            coinName = name
            candles = data.takeLast(50)
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)

            val left = dp(48).toFloat()
            val right = width - dp(12).toFloat()
            val top = dp(28).toFloat()
            val bottom = height - dp(28).toFloat()

            canvas.drawColor(panel)

            textPaint.color = Color.WHITE
            canvas.drawText(
                if (coinName.isEmpty()) "Waiting for chart..." else coinName,
                left,
                dp(17).toFloat(),
                textPaint
            )

            if (candles.size < 2) {
                canvas.drawText(
                    "Scan market to load candles",
                    left,
                    height / 2f,
                    textPaint
                )
                return
            }

            val high = candles.maxOf { it.high }
            val low = candles.minOf { it.low }
            val range = max(high - low, 0.00000001)

            for (i in 0..4) {
                val y = top + (bottom - top) * i / 4f
                canvas.drawLine(left, y, right, y, gridPaint)

                val price = high - range * i / 4.0
                textPaint.color = muted
                canvas.drawText(
                    String.format(Locale.US, "%.4f", price),
                    dp(2).toFloat(),
                    y + dp(4),
                    textPaint
                )
            }

            val slot = (right - left) / candles.size
            val candleWidth = max(dp(2).toFloat(), slot * 0.55f)

            candles.forEachIndexed { index, candle ->
                val x = left + slot * index + slot / 2f

                fun mapY(value: Double): Float {
                    return bottom -
                        ((value - low) / range).toFloat() *
                        (bottom - top)
                }

                val openY = mapY(candle.open)
                val closeY = mapY(candle.close)
                val highY = mapY(candle.high)
                val lowY = mapY(candle.low)

                val color =
                    if (candle.close >= candle.open) green else red

                candlePaint.color = color
                candlePaint.strokeWidth = dp(1).toFloat()

                canvas.drawLine(
                    x,
                    highY,
                    x,
                    lowY,
                    candlePaint
                )

                val rect = RectF(
                    x - candleWidth / 2f,
                    min(openY, closeY),
                    x + candleWidth / 2f,
                    max(openY, closeY).let {
                        max(it, min(openY, closeY) + dp(2))
                    }
                )

                canvas.drawRect(rect, candlePaint)
            }

            val latest = candles.last()
            textPaint.color =
                if (latest.close >= latest.open) green else red

            canvas.drawText(
                "Last: ${String.format(Locale.US, "%.4f", latest.close)}",
                left,
                height - dp(8).toFloat(),
                textPaint
            )
        }
    }
}
