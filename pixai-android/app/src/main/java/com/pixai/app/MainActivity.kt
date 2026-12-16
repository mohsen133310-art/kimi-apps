package com.pixai.app

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import android.util.Base64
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
import android.widget.ImageView
import android.widget.Spinner
import android.widget.ArrayAdapter
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {
    private val purple = Color.rgb(118, 85, 220)
    private val page = Color.rgb(248, 247, 252)
    private val defaultApiBase = "https://pixai-pix1.mkwrwsha83.workers.dev"
    private val executor = Executors.newSingleThreadExecutor()
    private val history = mutableListOf<Pair<String, String>>()
    private val savedChats = mutableListOf<JSONObject>()
    private var currentChatId = ""
    private var nickname = ""
    private var personalization = ""
    private var personalMemory = ""
    private var reasoningLevel = "medium"
    private var sessionId = ""
    private var selectedImageDataUrl: String? = null
    private lateinit var messages: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var send: Button
    private var apiBase = ""
    private var selectedModel = "pixai-1-lite"
    private lateinit var modelSelector: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        apiBase = getPreferences(MODE_PRIVATE).getString("api_base", null)?.takeIf { it.isNotBlank() } ?: defaultApiBase
        selectedModel = getPreferences(MODE_PRIVATE).getString("selected_model", "pixai-1-lite") ?: "pixai-1"
        sessionId = getPreferences(MODE_PRIVATE).getString("session_id", null) ?: UUID.randomUUID().toString().also { getPreferences(MODE_PRIVATE).edit().putString("session_id", it).apply() }
        nickname = getPreferences(MODE_PRIVATE).getString("nickname", "") ?: ""
        personalization = getPreferences(MODE_PRIVATE).getString("personalization", "") ?: ""
        personalMemory = getPreferences(MODE_PRIVATE).getString("personal_memory", "") ?: ""
        reasoningLevel = getPreferences(MODE_PRIVATE).getString("reasoning_level", "medium") ?: "medium"
        loadSavedChats()
        buildUi()
        val active = savedChats.firstOrNull { it.optString("id") == currentChatId }
        if (active != null) restoreChatContent(active) else addMessage("assistant", "سلام! من PixAI هستم. مدل فعال: ${modelTitle()}. پیام خودت را بنویس تا شروع کنیم.")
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
        val menuButton = TextView(this).apply {
            text = "☰"
            textSize = 25f
            setTextColor(purple)
            gravity = Gravity.CENTER
            contentDescription = "منوی اصلی"
            setPadding(dp(6), dp(8), dp(12), dp(8))
            setOnClickListener { showAppMenu() }
        }
        header.addView(menuButton, LinearLayout.LayoutParams(dp(42), dp(52)))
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
        val attach = TextView(this).apply {
            text = "＋"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(purple)
            contentDescription = "پیوست عکس"
            setOnClickListener { startActivityForResult(Intent.createChooser(Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }, "انتخاب عکس"), 4102) }
        }
        composer.addView(attach, LinearLayout.LayoutParams(dp(42), dp(48)))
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
        val maxBubbleWidth = (resources.displayMetrics.widthPixels * 0.84f).toInt()
        if (role == "assistant") {
            val trimmed = text.trim()
            val jsonCard = if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
                try {
                    if (trimmed.startsWith("{")) JSONObject(trimmed).toString(2) else JSONArray(trimmed).toString(2)
                } catch (_: Exception) { null }
            } else null
            if (jsonCard != null) {
                addCopyCard(row, jsonCard, maxBubbleWidth, "JSON")
                messages.addView(row)
                scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
                return
            }
            val codePattern = Regex("`{3}([A-Za-z0-9_+.-]*)\\s*\\n([\\s\\S]*?)`{3}")
            var cursor = 0
            for (match in codePattern.findAll(text)) {
                val before = text.substring(cursor, match.range.first).trim()
                if (before.isNotEmpty()) addTextBubble(row, before, maxBubbleWidth, false)
                val language = match.groupValues[1].ifBlank { "CODE" }
                addCopyCard(row, match.groupValues[2].trimEnd(), maxBubbleWidth, language)
                cursor = match.range.last + 1
            }
            val remainder = text.substring(cursor).trim()
            if (remainder.isNotEmpty()) addTextBubble(row, remainder, maxBubbleWidth, false)
            if (text.isBlank()) addTextBubble(row, "پاسخی دریافت نشد.", maxBubbleWidth, false)
        } else {
            addTextBubble(row, text, maxBubbleWidth, true)
        }
        messages.addView(row)
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun addTextBubble(row: LinearLayout, value: String, maxWidth: Int, isUser: Boolean) {
        val bubble = TextView(this).apply {
            this.text = value
            textSize = 15f
            setTextColor(if (isUser) Color.WHITE else Color.rgb(43, 38, 59))
            setPadding(dp(15), dp(12), dp(15), dp(12))
            background = rounded(if (isUser) purple else Color.WHITE, dp(18))
            this.maxWidth = maxWidth
            setLineSpacing(dp(3).toFloat(), 1f)
            setTextIsSelectable(true)
        }
        row.addView(bubble)
    }

    private fun addCopyCard(row: LinearLayout, value: String, maxWidth: Int, label: String) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(Color.WHITE, dp(16))
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = label
            textSize = 12f
            setTextColor(purple)
            typeface = Typeface.DEFAULT_BOLD
        }
        top.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val copy = Button(this).apply {
            text = "کپی"
            textSize = 12f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = rounded(purple, dp(10))
            setPadding(dp(8), 0, dp(8), 0)
            setOnClickListener { copyToClipboard(value) }
        }
        top.addView(copy, LinearLayout.LayoutParams(dp(64), dp(38)))
        card.addView(top)
        val codeText = TextView(this).apply {
            text = value
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.rgb(42, 38, 55))
            setPadding(dp(8), dp(10), dp(8), dp(8))
            setTextIsSelectable(true)
        }
        card.addView(codeText)
        row.addView(card)
    }

    private fun copyToClipboard(value: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("PixAI", value))
        Toast.makeText(this, "کپی شد", Toast.LENGTH_SHORT).show()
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
        saveCurrentChat()
        val waiting = TextView(this).apply {
            this.text = "در حال ارسال درخواست به سرور PixAI…"
            textSize = 14f
            setTextColor(purple)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        messages.addView(waiting)
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        send.isEnabled = false

        val snapshot = history.takeLast(20).toList()
        val imageSnapshot = selectedImageDataUrl
        selectedImageDataUrl = null
        executor.execute {
            var reply = ""
            var error: String? = null
            try {
                val connection = (URL("$apiBase/api/mobile/chat?session=$sessionId").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20000
                    readTimeout = 120000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                val items = JSONArray()
                snapshot.forEach { (role, content) ->
                    items.put(JSONObject().put("role", role).put("content", content))
                }
                val bodyObject = JSONObject()
                    .put("messages", items)
                    .put("model", selectedModel)
                    .put("preferences", JSONObject()
                        .put("nickname", nickname)
                        .put("personalization", personalization)
                        .put("memory", personalMemory)
                        .put("reasoningLevel", reasoningLevel))
                if (imageSnapshot != null) bodyObject.put("imageDataUrl", imageSnapshot)
                val body = bodyObject.toString()
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                runOnUiThread { waiting.text = "درخواست ارسال شد؛ ${modelTitle()} در حال پاسخ‌گویی است…" }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                runOnUiThread { waiting.text = "پاسخ دریافت شد؛ در حال نمایش…" }
                val json = try { JSONObject(response) } catch (_: Exception) {
                    throw IllegalStateException(if (response.isBlank()) "سرور پاسخ خالی فرستاد." else "پاسخ سرور قابل‌خواندن نیست: ${response.take(180)}")
                }
                if (status !in 200..299) {
                    error = json.optString("error").takeIf { it.isNotBlank() } ?: "خطای سرور ($status)"
                } else {
                    reply = json.optString("reply", "").takeIf { it.isNotBlank() }
                        ?: json.optString("output", "").takeIf { it.isNotBlank() }
                        ?: json.optString("message", "").takeIf { it.isNotBlank() }
                        ?: ""
                    if (reply.isBlank()) error = json.optString("error").takeIf { it.isNotBlank() }
                        ?: "سرور پاسخ متنی نفرستاد. دوباره تلاش کن."
                    val generated = json.optString("generatedImage", "")
                    val drawing = json.optJSONObject("drawing")
                    runOnUiThread {
                        if (generated.isNotBlank() && generated != "null") addGeneratedImage(generated)
                        if (drawing != null) addDrawing(drawing)
                    }
                }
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
                    saveCurrentChat()
                }
            }
        }
    }


    private fun addGeneratedImage(encoded: String) {
        try {
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return
            val row = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.START; setPadding(0, dp(5), 0, dp(8)) }
            val caption = TextView(this).apply { text = "تصویر ساخته‌شده توسط PixAI"; textSize = 13f; setTextColor(purple); setPadding(dp(8), dp(4), dp(8), dp(6)) }
            val image = ImageView(this).apply { setImageBitmap(bitmap); adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER; background = rounded(Color.WHITE, dp(16)); setPadding(dp(4), dp(4), dp(4), dp(4)) }
            row.addView(caption)
            row.addView(image, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(300)))
            messages.addView(row)
            scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        } catch (_: Exception) { addMessage("assistant", "تصویر ساخته شد، اما نمایش آن ناموفق بود.") }
    }

    private fun addDrawing(scene: JSONObject) {
        val row = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.START; setPadding(0, dp(5), 0, dp(8)) }
        val caption = TextView(this).apply { text = "نقاشی دوبعدی PixAI"; textSize = 13f; setTextColor(purple); setPadding(dp(8), dp(4), dp(8), dp(6)) }
        row.addView(caption)
        row.addView(PixDrawingView(this, scene), LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(230)))
        messages.addView(row)
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 4102 || resultCode != RESULT_OK || data?.data == null) return
        try {
            val original = contentResolver.openInputStream(data.data!!)?.use { BitmapFactory.decodeStream(it) } ?: throw IllegalStateException("عکس خوانده نشد")
            val ratio = minOf(1f, 1280f / maxOf(original.width, original.height))
            val scaled = if (ratio < 1f) Bitmap.createScaledBitmap(original, (original.width * ratio).toInt(), (original.height * ratio).toInt(), true) else original
            val output = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 78, output)
            selectedImageDataUrl = "data:image/jpeg;base64," + Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
            Toast.makeText(this, "عکس پیوست شد؛ پیام را ارسال کن.", Toast.LENGTH_LONG).show()
            if (scaled !== original) scaled.recycle()
            original.recycle()
        } catch (e: Exception) {
            Toast.makeText(this, "خواندن عکس ناموفق بود: " + (e.message ?: ""), Toast.LENGTH_LONG).show()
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

    private fun loadSavedChats() {
        savedChats.clear()
        try {
            val raw = getPreferences(MODE_PRIVATE).getString("saved_chats", "[]") ?: "[]"
            val array = JSONArray(raw)
            for (i in 0 until array.length()) array.optJSONObject(i)?.let { savedChats.add(it) }
        } catch (_: Exception) { }
        currentChatId = getPreferences(MODE_PRIVATE).getString("current_chat_id", "") ?: ""
        if (currentChatId.isBlank() || savedChats.none { it.optString("id") == currentChatId }) currentChatId = UUID.randomUUID().toString()
    }

    private fun saveCurrentChat() {
        if (history.isEmpty()) return
        var chat = savedChats.firstOrNull { it.optString("id") == currentChatId }
        if (chat == null) { chat = JSONObject().put("id", currentChatId); savedChats.add(0, chat) }
        val items = JSONArray()
        history.forEach { (role, content) -> items.put(JSONObject().put("role", role).put("content", content)) }
        val title = history.firstOrNull { it.first == "user" }?.second ?: "گفتگوی تازه"
        chat.put("title", title.replace("\n", " ").take(34)).put("messages", items).put("updatedAt", System.currentTimeMillis())
        val ordered = savedChats.sortedByDescending { it.optLong("updatedAt") }.take(30)
        savedChats.clear(); savedChats.addAll(ordered)
        val array = JSONArray(); savedChats.forEach { array.put(it) }
        getPreferences(MODE_PRIVATE).edit().putString("saved_chats", array.toString()).putString("current_chat_id", currentChatId).apply()
    }

    private fun restoreChatContent(chat: JSONObject) {
        history.clear(); messages.removeAllViews()
        currentChatId = chat.optString("id", UUID.randomUUID().toString())
        val items = chat.optJSONArray("messages") ?: JSONArray()
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val role = item.optString("role", "user"); val content = item.optString("content", "")
            if (content.isNotBlank()) { history.add(role to content); addMessage(role, content) }
        }
        if (history.isEmpty()) addMessage("assistant", "این گفت‌وگو هنوز پیامی ندارد.")
        getPreferences(MODE_PRIVATE).edit().putString("current_chat_id", currentChatId).apply()
    }

    private fun showAppMenu() {
        val options = arrayOf(
            "＋  گفتگوی جدید",
            "⌕  جست‌وجو در گفتگوها",
            "◷  گفتگوهای قبلی",
            "⌫  پاک‌کردن گفتگوی فعلی",
            "⚙  تنظیمات و شخصی‌سازی",
            "ⓘ  درباره PixAI"
        )
        AlertDialog.Builder(this).setTitle("PixAI").setItems(options) { _, which ->
            when (which) {
                0 -> startNewChat()
                1 -> showSearchChats()
                2 -> showChatHistory()
                3 -> confirmClearCurrentChat()
                4 -> showSettings()
                5 -> AlertDialog.Builder(this).setTitle("درباره PixAI")
                    .setMessage("دستیار هوشمند PixAI\\nمدل‌ها: PixAI-1 و PixAI-1-lite\\nگفتگوها روی همین گوشی ذخیره می‌شوند.")
                    .setPositiveButton("باشه", null).show()
            }
        }.setNegativeButton("بستن", null).show()
    }

    private fun showSearchChats() {
        val searchField = EditText(this).apply {
            hint = "عنوان یا متن گفتگو را جست‌وجو کن"
            setSingleLine(true)
            setPadding(dp(18), dp(12), dp(18), dp(12))
        }
        AlertDialog.Builder(this).setTitle("جست‌وجوی گفتگوها").setView(searchField)
            .setNegativeButton("انصراف", null)
            .setPositiveButton("جست‌وجو") { _, _ -> showChatHistory(searchField.text.toString().trim()) }
            .show()
    }

    private fun showChatHistory(filter: String = "") {
        saveCurrentChat()
        val query = filter.trim()
        val chats = savedChats.sortedByDescending { it.optLong("updatedAt") }.filter { chat ->
            if (query.isBlank()) true else {
                val title = chat.optString("title", "")
                val body = chat.optJSONArray("messages")?.toString() ?: ""
                title.contains(query, true) || body.contains(query, true)
            }
        }
        if (chats.isEmpty()) {
            Toast.makeText(this, if (query.isBlank()) "هنوز گفتگوی ذخیره‌شده‌ای نداری." else "گفتگویی پیدا نشد.", Toast.LENGTH_SHORT).show()
            return
        }
        val labels = chats.map { it.optString("title", "گفتگوی بدون نام") }.toTypedArray()
        AlertDialog.Builder(this).setTitle(if (query.isBlank()) "گفتگوهای قبلی" else "نتایج جست‌وجو")
            .setItems(labels) { _, which -> restoreChatContent(chats[which]) }
            .setNegativeButton("بستن", null).show()
    }

    private fun confirmClearCurrentChat() {
        AlertDialog.Builder(this).setTitle("پاک‌کردن گفتگو")
            .setMessage("پیام‌های این گفت‌وگو پاک شوند؟")
            .setNegativeButton("انصراف", null)
            .setPositiveButton("پاک کن") { _, _ ->
                history.clear()
                messages.removeAllViews()
                savedChats.removeAll { it.optString("id") == currentChatId }
                val array = JSONArray()
                savedChats.forEach { array.put(it) }
                getPreferences(MODE_PRIVATE).edit().putString("saved_chats", array.toString()).apply()
                addMessage("assistant", "گفتگو پاک شد. از چه چیزی شروع کنیم؟")
            }.show()
    }

    private fun startNewChat() {
        saveCurrentChat(); currentChatId = UUID.randomUUID().toString(); history.clear(); messages.removeAllViews()
        addMessage("assistant", "گفتگوی تازه شروع شد. چه کاری انجام بدهم؟")
        getPreferences(MODE_PRIVATE).edit().putString("current_chat_id", currentChatId).apply()
    }

    private fun showSettings() {
        val container = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(6), dp(20), 0) }
        fun field(hintText: String, value: String, multiline: Boolean = false): EditText = EditText(this).apply {
            hint = hintText; setText(value); textSize = 14f; setPadding(dp(12), dp(8), dp(12), dp(8))
            if (multiline) { minLines = 2; maxLines = 4; gravity = Gravity.TOP } else setSingleLine(true)
        }
        fun addLabeled(labelText: String, edit: EditText) {
            container.addView(TextView(this).apply { text = labelText; textSize = 12f; setTextColor(purple); setPadding(0, dp(8), 0, dp(2)) })
            container.addView(edit)
        }
        val apiField = field("نشانی Worker", apiBase)
        val nicknameField = field("مثلاً کوروش", nickname)
        val memoryField = field("چیزهایی که PixAI اجازه دارد به خاطر بسپارد", personalMemory, true)
        val personalField = field("سبک پاسخ، زبان و ترجیحاتت", personalization, true)
        addLabeled("نشانی اتصال", apiField)
        addLabeled("دوست داری PixAI تو را چه صدا کند؟", nicknameField)
        addLabeled("حافظهٔ شخصی (روی همین گوشی ذخیره می‌شود)", memoryField)
        addLabeled("شخصی‌سازی پاسخ‌ها", personalField)
        container.addView(TextView(this).apply { text = "میزان تفکر PixAI-1"; textSize = 12f; setTextColor(purple); setPadding(0, dp(10), 0, dp(3)) })
        val options = arrayOf("خاموش", "کم", "متوسط", "زیاد")
        val values = arrayOf("off", "low", "medium", "high")
        val spinner = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, options); setSelection(values.indexOf(reasoningLevel).coerceAtLeast(0)) }
        container.addView(spinner)
        val settingsScroll = ScrollView(this).apply { addView(container) }
        AlertDialog.Builder(this).setTitle("تنظیمات PixAI").setView(settingsScroll).setNegativeButton("انصراف", null)
            .setPositiveButton("ذخیره") { _, _ ->
                apiBase = ApiEndpoint.normalize(apiField.text.toString())
                nickname = nicknameField.text.toString().trim().take(40)
                personalMemory = memoryField.text.toString().trim().take(1200)
                personalization = personalField.text.toString().trim().take(600)
                reasoningLevel = values[spinner.selectedItemPosition]
                getPreferences(MODE_PRIVATE).edit().putString("api_base", apiBase).putString("nickname", nickname)
                    .putString("personal_memory", personalMemory).putString("personalization", personalization)
                    .putString("reasoning_level", reasoningLevel).apply()
                Toast.makeText(this, "تنظیمات ذخیره شد.", Toast.LENGTH_SHORT).show()
            }.show()
    }
    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}


private class PixDrawingView(context: Context, private val scene: JSONObject) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shapes = scene.optJSONArray("shapes") ?: JSONArray()
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(parseColor(scene.optString("background"), Color.WHITE))
        val save = canvas.save()
        canvas.scale(width / 1000f, height / 570f)
        for (i in 0 until minOf(shapes.length(), 45)) {
            val shape = shapes.optJSONObject(i) ?: continue
            val type = shape.optString("type")
            paint.strokeWidth = shape.optDouble("strokeWidth", 4.0).toFloat().coerceIn(1f, 24f)
            when (type) {
                "line" -> { paint.style = Paint.Style.STROKE; paint.color = parseColor(shape.optString("color"), Color.BLACK); canvas.drawLine(shape.optDouble("x1").toFloat(), shape.optDouble("y1").toFloat(), shape.optDouble("x2").toFloat(), shape.optDouble("y2").toFloat(), paint) }
                "rect" -> {
                    val l=shape.optDouble("x").toFloat(); val t=shape.optDouble("y").toFloat(); val r=(shape.optDouble("x")+shape.optDouble("w")).toFloat(); val b=(shape.optDouble("y")+shape.optDouble("h")).toFloat()
                    paint.style=Paint.Style.FILL; paint.color=parseColor(shape.optString("fill"),Color.WHITE); canvas.drawRect(l,t,r,b,paint)
                    paint.style=Paint.Style.STROKE; paint.color=parseColor(shape.optString("stroke"),Color.BLACK); canvas.drawRect(l,t,r,b,paint)
                }
                "ellipse" -> {
                    val l=(shape.optDouble("cx")-shape.optDouble("rx")).toFloat(); val t=(shape.optDouble("cy")-shape.optDouble("ry")).toFloat(); val r=(shape.optDouble("cx")+shape.optDouble("rx")).toFloat(); val b=(shape.optDouble("cy")+shape.optDouble("ry")).toFloat()
                    paint.style=Paint.Style.FILL; paint.color=parseColor(shape.optString("fill"),Color.WHITE); canvas.drawOval(l,t,r,b,paint)
                    paint.style=Paint.Style.STROKE; paint.color=parseColor(shape.optString("stroke"),Color.BLACK); canvas.drawOval(l,t,r,b,paint)
                }
                "polygon" -> {
                    val points=shape.optJSONArray("points") ?: continue
                    if (points.length()<3) continue
                    val path=Path()
                    for (j in 0 until points.length()) { val p=points.optJSONArray(j) ?: continue; val x=p.optDouble(0).toFloat(); val y=p.optDouble(1).toFloat(); if(j==0) path.moveTo(x,y) else path.lineTo(x,y) }
                    path.close()
                    paint.style=Paint.Style.FILL; paint.color=parseColor(shape.optString("fill"),Color.WHITE); canvas.drawPath(path,paint)
                    paint.style=Paint.Style.STROKE; paint.color=parseColor(shape.optString("stroke"),Color.BLACK); canvas.drawPath(path,paint)
                }
            }
        }
        canvas.restoreToCount(save)
    }
    private fun parseColor(value: String, fallback: Int): Int = try { Color.parseColor(value) } catch (_: Exception) { fallback }
}
