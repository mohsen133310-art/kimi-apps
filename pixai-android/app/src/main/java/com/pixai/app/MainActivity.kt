package com.pixai.app

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val purple = Color.rgb(118, 85, 220)
    private val page = Color.rgb(248, 247, 252)
    private val defaultApiBase = "https://pixai-pix1.mkwrwsha83.workers.dev"
    private val executor = Executors.newSingleThreadExecutor()
    private val history = mutableListOf<Pair<String, String>>()
    private lateinit var messages: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var send: Button
    private var apiBase = ""
    private var selectedModel = "pixai-1"
    private lateinit var modelSelector: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        apiBase = getPreferences(MODE_PRIVATE).getString("api_base", null)?.takeIf { it.isNotBlank() } ?: defaultApiBase
        selectedModel = getPreferences(MODE_PRIVATE).getString("selected_model", "pixai-1") ?: "pixai-1"
        buildUi()
        addMessage("assistant", "سلام! من PixAI هستم. مدل فعال: ${modelTitle()}. پیام خودت را بنویس تا شروع کنیم.")
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(page)
            setPadding(dp(16), dp(8), dp(16), dp(10))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(12))
        }
        modelSelector = TextView(this).apply {
            text = "✦  ${modelTitle()}  ▾"
            textSize = 20f
            setTextColor(Color.rgb(42, 35, 65))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(8), dp(12), dp(8))
            contentDescription = "انتخاب مدل هوش مصنوعی"
            setOnClickListener { showModelPicker() }
        }
        header.addView(modelSelector, LinearLayout.LayoutParams(0, dp(52), 1f))
        val settings = TextView(this).apply {
            text = "⚙"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(purple)
            contentDescription = "تنظیمات اتصال"
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener { showSettings() }
        }
        header.addView(settings)

        scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setPadding(0, dp(8), 0, dp(12))
        }
        messages = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(8), dp(2), dp(12))
        }
        scroll.addView(messages)

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(7), dp(7), dp(7))
            setBackgroundColor(Color.WHITE)
            background = rounded(Color.WHITE, dp(20))
            elevation = dp(3).toFloat()
        }
        input = EditText(this).apply {
            hint = "پیامت رو برای PixAI بنویس…"
            textSize = 15f
            setTextColor(Color.rgb(38, 34, 54))
            setHintTextColor(Color.rgb(150, 145, 164))
            setPadding(dp(12), dp(8), dp(8), dp(8))
            background = null
            minLines = 1
            maxLines = 4
            imeOptions = EditorInfo.IME_ACTION_SEND
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_SEND) { sendMessage(); true } else false
            }
        }
        composer.addView(input, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        send = Button(this).apply {
            text = "ارسال"
            textSize = 13f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = rounded(purple, dp(15))
            setPadding(dp(8), 0, dp(8), 0)
            setOnClickListener { sendMessage() }
        }
        composer.addView(send, LinearLayout.LayoutParams(dp(76), dp(48)))

        root.addView(header)
        root.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        root.addView(composer)
        setContentView(root)
    }

    private fun rounded(color: Int, radius: Int): android.graphics.drawable.GradientDrawable =
        android.graphics.drawable.GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius.toFloat()
        }

    private fun addMessage(role: String, text: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (role == "user") Gravity.END else Gravity.START
            setPadding(0, dp(5), 0, dp(5))
        }
        val bubble = TextView(this).apply {
            this.text = text
            textSize = 15f
            setTextColor(if (role == "user") Color.WHITE else Color.rgb(43, 38, 59))
            setPadding(dp(15), dp(12), dp(15), dp(12))
            background = rounded(
                if (role == "user") purple else Color.WHITE,
                dp(18)
            )
            maxWidth = (resources.displayMetrics.widthPixels * 0.82f).toInt()
            setLineSpacing(dp(3).toFloat(), 1f)
        }
        row.addView(bubble)
        messages.addView(row)
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun sendMessage() {
        val text = input.text.toString().trim()
        if (text.isEmpty()) return
        if (apiBase.isBlank()) {
            showSettings()
            Toast.makeText(this, "اول نشانی Worker را در تنظیمات وارد کن.", Toast.LENGTH_LONG).show()
            return
        }
        input.setText("")
        history.add("user" to text)
        addMessage("user", text)
        val waiting = TextView(this).apply {
            this.text = "PixAI در حال پاسخ‌گویی است…"
            textSize = 14f
            setTextColor(Color.GRAY)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        messages.addView(waiting)
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        send.isEnabled = false

        val snapshot = history.takeLast(20).toList()
        executor.execute {
            var reply = ""
            var error: String? = null
            try {
                val connection = (URL("$apiBase/api/mobile/chat").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20000
                    readTimeout = 60000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                val items = JSONArray()
                snapshot.forEach { (role, content) ->
                    items.put(JSONObject().put("role", role).put("content", content))
                }
                val body = JSONObject()
                    .put("messages", items)
                    .put("model", selectedModel)
                    .toString()
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val response = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONObject(response)
                if (status !in 200..299) error = json.optString("error", "خطای سرور ($status)")
                else reply = json.optString("reply", "")
                connection.disconnect()
            } catch (e: Exception) {
                error = e.message ?: "ارتباط برقرار نشد."
            }

            runOnUiThread {
                messages.removeView(waiting)
                send.isEnabled = true
                if (error != null) {
                    addMessage("assistant", "خطا: $error")
                } else {
                    history.add("assistant" to reply)
                    addMessage("assistant", reply.ifBlank { "پاسخی دریافت نشد." })
                }
            }
        }
    }

    private fun modelTitle(): String =
        if (selectedModel == "pixai-1-lite") "PixAI-1-lite" else "PixAI-1"

    private fun showModelPicker() {
        val choices = arrayOf(
            "PixAI-1 — مدل استدلالی و محصول اول؛ برای کارهای پیچیده‌تر",
            "PixAI-1-lite — بدون استدلال؛ سریع و مناسب استفادهٔ روزمره"
        )
        AlertDialog.Builder(this)
            .setTitle("انتخاب مدل")
            .setItems(choices) { _, which ->
                selectedModel = if (which == 1) "pixai-1-lite" else "pixai-1"
                getPreferences(MODE_PRIVATE).edit().putString("selected_model", selectedModel).apply()
                modelSelector.text = "✦  ${modelTitle()}  ▾"
                Toast.makeText(this, "مدل ${modelTitle()} انتخاب شد.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("بستن", null)
            .show()
    }

    private fun showSettings() {
        val field = EditText(this).apply {
            hint = "https://نام-ورکر.نام-حساب.workers.dev"
            setText(apiBase)
            setSingleLine(true)
            textSize = 14f
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(8), dp(22), 0)
            addView(field)
            addView(TextView(this@MainActivity).apply {
                text = "نشانی Worker باید دامنهٔ واقعی PixAI باشد و با / تمام نشود."
                textSize = 12f
                setTextColor(Color.GRAY)
                setPadding(0, dp(8), 0, 0)
            })
        }
        AlertDialog.Builder(this)
            .setTitle("اتصال به هوش مصنوعی")
            .setView(container)
            .setNegativeButton("انصراف", null)
            .setPositiveButton("ذخیره") { _, _ ->
                apiBase = ApiEndpoint.normalize(field.text.toString())
                getPreferences(MODE_PRIVATE).edit().putString("api_base", apiBase).apply()
                Toast.makeText(this, if (apiBase.isBlank()) "نشانی پاک شد." else "نشانی ذخیره شد.", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}
