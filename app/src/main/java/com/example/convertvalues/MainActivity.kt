package com.example.convertvalues

import android.content.Context
import android.os.Bundle
import android.widget.ArrayAdapter
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException

class MainActivity : AppCompatActivity() {

    private val currencies = arrayOf("USD", "EUR", "RUB", "GBP")
    private var ratesToUsd: MutableMap<String, Double> = mutableMapOf(
        "USD" to 1.0, "EUR" to 0.92, "RUB" to 95.0, "GBP" to 0.79
    ) // временные значения, пока не загрузятся реальные

    private val client = OkHttpClient()
    private lateinit var convertButton: android.widget.Button
    private lateinit var refreshButton: android.widget.Button
    private lateinit var prefs: android.content.SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        prefs = getSharedPreferences("currency_rates", Context.MODE_PRIVATE)
        loadCachedRates()

        val amountInput = findViewById<android.widget.EditText>(R.id.amountInput)
        val fromCurrency = findViewById<android.widget.Spinner>(R.id.fromCurrency)
        val toCurrency =  findViewById<android.widget.Spinner>(R.id.toCurrency)
        val resultText = findViewById<android.widget.TextView>(R.id.resultText)
        convertButton = findViewById(R.id.convertButton)
        refreshButton = findViewById(R.id.refreshButton)

        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, currencies)
        fromCurrency.adapter = adapter
        toCurrency.adapter = adapter

        setLoadingState(true)
        fetchLiveRates()

        convertButton.setOnClickListener {
            val amountStr = amountInput.text.toString()
            if (amountStr.isEmpty()) {
                resultText.text = "Введите сумму"
                return@setOnClickListener
            }

            val amount = amountStr.toDouble()
            val from = fromCurrency.selectedItem.toString()
            val to = toCurrency.selectedItem.toString()

            val amountInUsd = amount / (ratesToUsd[from] ?: 1.0)
            val result = amountInUsd * (ratesToUsd[to] ?: 1.0)

            resultText.text = "%.2f %s = %.2f %s".format(amount, from, result, to)
        }

        refreshButton.setOnClickListener {
            setLoadingState(true)
            fetchLiveRates()
        }
    }

    private fun loadCachedRates() {
        for (currency in currencies) {
            val saved = prefs.getFloat(currency, -1f)
            if (saved > 0) {
                ratesToUsd[currency] = saved.toDouble()
            }
        }
    }

    private fun saveCachedRates() {
        val editor = prefs.edit()
        for (currency in currencies) {
            editor.putFloat(currency, (ratesToUsd[currency] ?: 1.0).toFloat())
        }
        editor.apply()
    }

    private fun setLoadingState(isLoading: Boolean) {
        convertButton.isEnabled = !isLoading
        refreshButton.isEnabled = !isLoading
        convertButton.text = if (isLoading) "Загрузка курсов..." else "Конвертировать"
        refreshButton.text = if (isLoading) "Обновление..." else "Обновить курс"
    }

    private fun fetchLiveRates() {
        val request = Request.Builder()
            .url("https://open.er-api.com/v6/latest/USD")
            .build()

        client.newCall(request).enqueue(object : okhttp3.Callback {
            override fun onFailure(call: okhttp3.Call, e: IOException) {
                runOnUiThread {
                    setLoadingState(false)
                    convertButton.text = "Конвертировать (курс приблизительный)"
                }
            }

            override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                val body = response.body?.string() ?: return
                val json = JSONObject(body)
                val rates = json.getJSONObject("rates")
                runOnUiThread {
                    for (currency in currencies) {
                        if (rates.has(currency)) {
                            ratesToUsd[currency] = rates.getDouble(currency)
                        }
                    }
                    saveCachedRates()
                    setLoadingState(false)
                }
            }
        })
    }
}