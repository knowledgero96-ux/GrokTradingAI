package com.example.groktradingai

import android.app.Activity
import android.os.Bundle
import android.view.ViewGroup
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var output: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 30, 24, 24)
        }

        val title = TextView(this).apply {
            text = "Grok Trading AI"
            textSize = 26f
        }
        layout.addView(title)

        val button = Button(this).apply {
            text = "Refresh BTC & ETH Prices"
            setOnClickListener { loadPrices() }
        }
        layout.addView(button)

        output = TextView(this).apply {
            text = "Press the button to load crypto prices."
            textSize = 17f
            setPadding(0, 25, 0, 0)
        }
        layout.addView(output)

        setContentView(ScrollView(this).apply {
            addView(layout)
        })
    }

    private fun loadPrices() {
        output.text = "Loading..."
        thread {
            try {
                val url = URL(
                    "https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum&vs_currencies=usd,inr&include_24hr_change=true"
                )
                val conn = url.openConnection() as HttpURLConnection
                val data = conn.inputStream.bufferedReader().use {
                    it.readText()
                }
                conn.disconnect()

                val json = JSONObject(data)
                val btc = json.getJSONObject("bitcoin")
                val eth = json.getJSONObject("ethereum")

                val result = "BITCOIN (BTC)\n" +
                    "USD: $" + btc.getDouble("usd") +
                    "\nINR: ₹" + btc.getDouble("inr") +
                    "\n24h Change: " +
                    btc.optDouble("usd_24h_change") + "%\n\n" +
                    "ETHEREUM (ETH)\n" +
                    "USD: $" + eth.getDouble("usd") +
                    "\nINR: ₹" + eth.getDouble("inr") +
                    "\n24h Change: " +
                    eth.optDouble("usd_24h_change") + "%"

                runOnUiThread {
                    output.text = result
                }
            } catch (e: Exception) {
                runOnUiThread {
                    output.text = "Error loading prices: ${e.message}"
                }
            }
        }
    }
}
