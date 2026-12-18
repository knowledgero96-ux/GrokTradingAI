package com.example.groktradingai

/** Transparent rule-based paper checks. WHALE and SHILL remain unavailable without dedicated data feeds. */
data class AgentFloorDecision(val approved: Boolean, val report: String, val vetoReasons: List<String>)

object AgentFloor {
    fun assess(
        symbol: String, price: Double, signal: String, rsi: Double,
        emaBullish: Boolean, macdBullish: Boolean, quoteVolume5m: Double,
        volumeRatio: Double, candleCount: Int, tradeSize: Double,
        dailyLossHit: Boolean, positionsAtLimit: Boolean, balanceSufficient: Boolean
    ): AgentFloorDecision {
        val vetoes = mutableListOf<String>()
        val lines = mutableListOf<String>()
        val dataOk = price.isFinite() && price > 0.0 && quoteVolume5m.isFinite() &&
            volumeRatio.isFinite() && candleCount >= 50
        lines += "CHIEF: coordinating ${symbol} | ${if (dataOk) "checks running" else "DATA HOLD"}"
        lines += "SCOUT: " + if (dataOk) "valid Binance Spot 5m candles (${candleCount})" else "invalid/incomplete market data"
        if (!dataOk) vetoes += "SCOUT: invalid or insufficient market data"

        val rugOk = quoteVolume5m >= tradeSize * 10.0 && volumeRatio >= 0.50
        lines += "RUG: " + if (rugOk) "5-candle quote-volume proxy passed (${String.format("%.2f", volumeRatio)}x avg)" else "volume/liquidity proxy weak"
        if (!rugOk) vetoes += "RUG: 5m volume proxy below threshold"

        lines += "WHALE: N/A — holder-cluster feed not provided by klines"
        val sniperOk = signal == "BUY" && rsi in 30.0..65.0 && emaBullish && macdBullish
        lines += "SNIPER: " + if (sniperOk) "BUY setup confirmed" else "no fully confirmed BUY setup"
        if (!sniperOk) vetoes += "SNIPER: BUY/RSI/EMA/MACD confirmation missing"

        val riskOk = !dailyLossHit && !positionsAtLimit && balanceSufficient
        lines += "RISK: " + if (riskOk) "daily loss / positions / balance passed" else "FINAL VETO"
        if (dailyLossHit) vetoes += "RISK: daily loss limit reached"
        if (positionsAtLimit) vetoes += "RISK: maximum open positions reached"
        if (!balanceSufficient) vetoes += "RISK: insufficient paper balance"

        lines += "EXIT: hard -15%; +80% half exit; 15% peak trail"
        lines += "SHILL: N/A — social/paid-promotion feed unavailable"
        lines += "SIGNAL: ${signal} | RSI ${String.format("%.1f", rsi)} | EMA ${if (emaBullish) "BULLISH" else "NOT BULLISH"} | MACD ${if (macdBullish) "BULLISH" else "NOT BULLISH"}"
        lines += "JOURNAL: ${if (signal == "BUY" && vetoes.isEmpty()) "paper entry approved" else "analysis recorded; no entry"}"

        return AgentFloorDecision(signal == "BUY" && vetoes.isEmpty(), lines.joinToString("\n"), vetoes)
    }
}
