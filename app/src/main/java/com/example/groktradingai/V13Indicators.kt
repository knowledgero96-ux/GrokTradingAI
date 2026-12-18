package com.example.groktradingai

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

data class V13IndicatorSnapshot(
    val vwap: Double, val bbUpper: Double, val bbLower: Double,
    val atr: Double, val adxProxy: Double, val supertrendBullish: Boolean
)

object V13Indicators {
    fun calculate(candles: List<MainActivity.Candle>): V13IndicatorSnapshot {
        if (candles.isEmpty()) return V13IndicatorSnapshot(0.0, 0.0, 0.0, 0.0, 0.0, false)
        val recent = candles.takeLast(20)
        val volume = recent.sumOf { it.volume }.coerceAtLeast(1e-12)
        val vwap = recent.sumOf { ((it.high + it.low + it.close) / 3.0) * it.volume } / volume
        val closes = recent.map { it.close }
        val mean = closes.average()
        val sd = sqrt(closes.map { (it - mean) * (it - mean) }.average())
        val ranges = candles.drop(1).mapIndexed { index, c ->
            max(c.high - c.low, max(abs(c.high - candles[index].close), abs(c.low - candles[index].close)))
        }
        val atr = ranges.takeLast(14).average().takeIf { it.isFinite() } ?: 0.0
        var plus = 0.0
        var minus = 0.0
        for (i in max(1, candles.size - 15) until candles.size) {
            val up = candles[i].high - candles[i - 1].high
            val down = candles[i - 1].low - candles[i].low
            if (up > down && up > 0.0) plus += up
            if (down > up && down > 0.0) minus += down
        }
        val adxProxy = if (plus + minus > 0.0) abs(plus - minus) / (plus + minus) * 100.0 else 0.0
        val last = candles.last()
        val supertrend = last.close >= (last.high + last.low) / 2.0 - 3.0 * atr
        return V13IndicatorSnapshot(vwap, mean + 2.0 * sd, mean - 2.0 * sd, atr, adxProxy, supertrend)
    }
}
