package com.example.groktradingai

/** Deterministic, explainable 10-seat paper-trading floor; these are rule-based roles, not ten LLMs. */
data class AgentFloorDecision(val approved: Boolean, val report: String, val vetoReasons: List<String>)

object AgentFloor {
    fun assess(
        symbol: String, price: Double, signal: String, rsi: Double, emaBullish: Boolean,
        quoteVolume: Double, tradeSize: Double, dailyLossHit: Boolean,
        positionsAtLimit: Boolean, balanceSufficient: Boolean
    ): AgentFloorDecision {
        val vetoes = mutableListOf<String>()
        val lines = mutableListOf<String>()
        lines += "CHIEF: coordinating $symbol paper ticket"
        val scoutOk = price.isFinite() && price > 0.0 && quoteVolume.isFinite()
        lines += "SCOUT: " + if (scoutOk) "market feed available" else "market data invalid"
        if (!scoutOk) vetoes += "SCOUT: invalid market data"
        val rugOk = quoteVolume >= tradeSize * 10.0
        lines += "RUG: " + if (rugOk) "quote-volume proxy passed" else "quote-volume below 10x ticket"
        if (!rugOk) vetoes += "RUG: 5m quote-volume proxy below 10x entry size"
        lines += "WHALE: holder clusters N/A for Binance spot kline feed"
        val sniperOk = signal == "BUY" && rsi in 30.0..65.0 && emaBullish
        lines += "SNIPER: " + if (sniperOk) "entry setup confirmed" else "entry setup not confirmed"
        if (!sniperOk) vetoes += "SNIPER: entry conditions not met"
        if (dailyLossHit) vetoes += "RISK: daily loss limit reached"
        if (positionsAtLimit) vetoes += "RISK: maximum open positions reached"
        if (!balanceSufficient) vetoes += "RISK: insufficient paper balance"
        lines += "RISK: " + if (vetoes.isEmpty()) "FINAL VETO CLEAR" else "VETO - " + vetoes.size + " check(s) failed"
        lines += "EXIT: hard -15%; +80% half exit; 15% peak trail"
        lines += "SHILL: social / paid-promotion feed unavailable; not scored"
        lines += "SIGNAL: $signal | RSI $rsi"
        lines += "JOURNAL: decision recorded in local paper-trade report"
        return AgentFloorDecision(vetoes.isEmpty(), lines.joinToString("\n"), vetoes)
    }
}
