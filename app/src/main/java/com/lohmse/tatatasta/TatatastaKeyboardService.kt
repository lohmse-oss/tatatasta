package com.lohmse.tatatasta

import android.content.ClipDescription
import android.graphics.Color
import android.inputmethodservice.InputMethodService
import android.inputmethodservice.Keyboard
import android.inputmethodservice.KeyboardView
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputContentInfo
import android.widget.Button
import android.widget.EditText
import android.widget.GridView
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

class TatatastaKeyboardService : InputMethodService(), KeyboardView.OnKeyboardActionListener {

    private lateinit var keyboardView: LearningKeyboardView
    private lateinit var candidatesRow: LinearLayout
    private lateinit var wordStore: WordStore
    private lateinit var spellCheckHelper: SpellCheckHelper
    private lateinit var contextPredictor: ContextPredictor
    private val mainHandler = Handler(Looper.getMainLooper())

    private var gifPanel: View? = null
    private var gifAdapter: GifAdapter? = null

    private var shiftActive = false
    private var composingWord = ""

    override fun onCreate() {
        super.onCreate()
        wordStore = WordStore(this)
        spellCheckHelper = SpellCheckHelper(this)
        contextPredictor = TfliteContextPredictor(this, NGramPredictor(wordStore))
    }

    override fun onCreateInputView(): View {
        keyboardView = layoutInflater.inflate(R.layout.keyboard_view, null) as LearningKeyboardView
        keyboardView.keyboard = Keyboard(this, R.xml.qwertz)
        keyboardView.setOnKeyboardActionListener(this)
        keyboardView.isPreviewEnabled = false
        keyboardView.setWordStore(wordStore)
        return keyboardView
    }

    override fun onCreateCandidatesView(): View {
        val scroll = layoutInflater.inflate(R.layout.candidates_view, null) as HorizontalScrollView
        candidatesRow = scroll.findViewById(R.id.candidates_row)
        return scroll
    }

    override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(editorInfo, restarting)
        shiftActive = false
        composingWord = ""
        wordStore.resetContext()
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
        candidatesStart: Int, candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        if (newSelStart != oldSelEnd || newSelEnd != oldSelEnd) {
            composingWord = currentWordBeforeCursor()
        }
        updateSuggestions()
    }

    override fun onKey(primaryCode: Int, keyCodes: IntArray) {
        val inputConnection: InputConnection = currentInputConnection ?: return
        when (primaryCode) {
            Keyboard.KEYCODE_DELETE -> {
                if (composingWord.isNotEmpty()) {
                    composingWord = composingWord.dropLast(1)
                    inputConnection.setComposingText(composingWord, 1)
                } else {
                    inputConnection.deleteSurroundingText(1, 0)
                }
            }
            Keyboard.KEYCODE_SHIFT -> shiftActive = !shiftActive
            GIF_KEY_CODE -> showGifPanel()
            10 -> {
                finishWord(inputConnection)
                inputConnection.commitText("\n", 1)
                if (autoCapitalizeEnabled()) shiftActive = true
            }
            32 -> {
                finishWord(inputConnection)
                inputConnection.commitText(" ", 1)
                if (autoCapitalizeEnabled()) shiftActive = true
            }
            44, 46 -> {
                finishWord(inputConnection)
                inputConnection.commitText(primaryCode.toChar().toString(), 1)
            }
            else -> {
                val character = primaryCode.toChar()
                val text = if (shiftActive) character.uppercase() else character.toString()
                composingWord += text
                inputConnection.setComposingText(composingWord, 1)
                shiftActive = false
            }
        }
        updateSuggestions()
    }

    override fun onPress(primaryCode: Int) = Unit

    override fun onRelease(primaryCode: Int) = Unit

    override fun onText(text: CharSequence?) {
        val inputConnection = currentInputConnection ?: return
        finishWord(inputConnection)
        text?.let { inputConnection.commitText(it, 1) }
    }

    override fun swipeLeft() = Unit

    override fun swipeRight() = Unit

    override fun swipeDown() = Unit

    override fun swipeUp() = Unit

    private fun finishWord(inputConnection: InputConnection) {
        if (composingWord.isNotEmpty()) {
            wordStore.addWord(composingWord, 1)
            inputConnection.finishComposingText()
            composingWord = ""
        }
    }

    private fun currentWordBeforeCursor(): String {
        val inputConnection = currentInputConnection ?: return ""
        val before = inputConnection.getTextBeforeCursor(64, 0)?.toString() ?: return ""
        return before.takeLastWhile { it.isLetter() }
    }

    private fun previousWordBeforeCursor(): String {
        val inputConnection = currentInputConnection ?: return ""
        var before = inputConnection.getTextBeforeCursor(128, 0)?.toString() ?: ""
        if (composingWord.isNotEmpty() && before.endsWith(composingWord)) {
            before = before.removeSuffix(composingWord)
        }
        return before.split(Regex("[^\\p{L}]+")).filter { it.isNotEmpty() }.lastOrNull() ?: ""
    }

    private fun updateSuggestions() {
        val word = composingWord.ifEmpty { currentWordBeforeCursor() }
        val previous = previousWordBeforeCursor()
        if (word.length < 2) {
            val contextOnly = contextPredictor.predict(listOf(previous), wordStore.contextSuggestions(previous, 8), 5)
            if (contextOnly.isNotEmpty()) showCandidates(contextOnly) else clearCandidates()
            return
        }
        val learned = wordStore.suggestions(word, 5)
        val compounds = wordStore.compoundSuggestions(word, 4)
        spellCheckHelper.suggestions(word, listOf(Locale.GERMANY, Locale.US)) { spellSuggestions ->
            val contextBase = learned + compounds + wordStore.contextSuggestions(previous, 5)
            val contextPredictions = contextPredictor.predict(listOf(previous, word), contextBase, 5)
            val merged = (contextPredictions + learned + compounds + spellSuggestions)
                .distinct()
                .filter { it.lowercase() != word.lowercase() }
                .take(8)
            val capitalized = word.firstOrNull()?.isUpperCase() == true
            showCandidates(if (capitalized) merged.map { it.replaceFirstChar { c -> c.uppercaseChar() } } else merged)
        }
    }

    private fun autoCapitalizeEnabled(): Boolean =
        getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE).getBoolean(KEY_AUTO_CAPITALIZE, true)

    private fun showCandidates(items: List<String>) {
        if (!::candidatesRow.isInitialized) return
        if (items.isEmpty()) {
            clearCandidates()
            return
        }
        candidatesRow.removeAllViews()
        for (item in items) {
            val textView = TextView(this).apply {
                text = item
                textSize = 18f
                setPadding(32, 16, 32, 16)
                setTextColor(Color.DKGRAY)
                setOnClickListener { applySuggestion(item) }
            }
            candidatesRow.addView(textView)
        }
        setCandidatesViewShown(true)
    }

    private fun clearCandidates() {
        if (::candidatesRow.isInitialized) candidatesRow.removeAllViews()
        setCandidatesViewShown(false)
    }

    private fun applySuggestion(suggestion: String) {
        val inputConnection = currentInputConnection ?: return
        val adjusted = if (composingWord.firstOrNull()?.isUpperCase() == true) {
            suggestion.replaceFirstChar { it.uppercaseChar() }
        } else {
            suggestion
        }
        inputConnection.beginBatchEdit()
        inputConnection.setComposingText(adjusted, 1)
        inputConnection.finishComposingText()
        inputConnection.endBatchEdit()
        composingWord = ""
        wordStore.addWord(adjusted, 3)
        updateSuggestions()
    }

    private fun showGifPanel() {
        clearCandidates()
        if (gifPanel == null) {
            val panel = layoutInflater.inflate(R.layout.gif_panel, null)
            gifAdapter = GifAdapter(this)
            val grid = panel.findViewById<GridView>(R.id.gif_grid)
            grid.adapter = gifAdapter
            grid.setOnItemClickListener { _, _, position, _ ->
                gifAdapter?.let { sendGif(it.getItem(position)) }
            }
            panel.findViewById<Button>(R.id.btn_gif_back).setOnClickListener { setInputView(keyboardView) }
            panel.findViewById<Button>(R.id.btn_gif_search).setOnClickListener {
                val query = panel.findViewById<EditText>(R.id.et_gif_search).text.toString()
                if (query.isBlank()) loadLocalGifs() else searchGifs(query)
            }
            gifPanel = panel
        }
        loadLocalGifs()
        setInputView(gifPanel)
    }

    private fun loadLocalGifs() {
        val dir = File(filesDir, "gifs")
        val items = dir.listFiles()
            ?.filter { it.extension.equals("gif", ignoreCase = true) }
            ?.map { GifItem(name = it.name, thumbFile = it, fullUrl = it.absolutePath, isLocal = true) }
            ?: emptyList()
        gifAdapter?.update(items)
    }

    private fun searchGifs(query: String) {
        val prefs = getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_GIF_SEARCH_ENABLED, false)
        val apiKey = prefs.getString(KEY_TENOR_API_KEY, null).orEmpty()
        if (!enabled || apiKey.isEmpty()) {
            loadLocalGifs()
            return
        }
        Thread {
            try {
                val url = URL(
                    "https://tenor.googleapis.com/v2/search?q=${URLEncoder.encode(query, "UTF-8")}" +
                        "&key=$apiKey&limit=24&media_filter=tinygif,gif"
                )
                val json = JSONObject(url.readText())
                val results = json.getJSONArray("results")
                val items = (0 until results.length()).map { i ->
                    val result = results.getJSONObject(i)
                    val formats = result.getJSONObject("media_formats")
                    GifItem(
                        name = "",
                        thumbUrl = formats.getJSONObject("tinygif").getString("url"),
                        fullUrl = formats.getJSONObject("gif").getString("url"),
                        isLocal = false
                    )
                }
                mainHandler.post { gifAdapter?.update(items) }
            } catch (e: Exception) {
                mainHandler.post { loadLocalGifs() }
            }
        }.start()
    }

    private fun sendGif(item: GifItem) {
        val inputConnection = currentInputConnection ?: return
        if (item.isLocal) {
            val uri = Uri.parse("content://$GIF_AUTHORITY/${item.name}")
            try {
                val handled = inputConnection.commitContent(
                    InputContentInfo(uri, GIF_CLIP_DESCRIPTION, null),
                    InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,
                    null
                )
                if (handled) return
            } catch (e: Exception) {
                // Fallback auf URL/Dateipfad unten
            }
            inputConnection.commitText(item.fullUrl, 1)
        } else {
            Thread {
                try {
                    val connection = URL(item.fullUrl).openConnection()
                    val dir = File(cacheDir, "gifs").apply { mkdirs() }
                    val file = File(dir, "gif_${item.fullUrl.hashCode()}.gif")
                    connection.getInputStream().use { input -> input.copyTo(file.outputStream()) }
                    val uri = Uri.parse("content://$GIF_AUTHORITY/${file.name}")
                    mainHandler.post {
                        try {
                            val handled = inputConnection.commitContent(
                                InputContentInfo(uri, GIF_CLIP_DESCRIPTION, null),
                                InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,
                                null
                            )
                            if (!handled) inputConnection.commitText(item.fullUrl, 1)
                        } catch (e: Exception) {
                            inputConnection.commitText(item.fullUrl, 1)
                        }
                    }
                } catch (e: Exception) {
                    mainHandler.post { inputConnection.commitText(item.fullUrl, 1) }
                }
            }.start()
        }
    }

    companion object {
        private val GIF_CLIP_DESCRIPTION = ClipDescription("gif", arrayOf("image/gif"))
        private const val GIF_KEY_CODE = -10
        private const val GIF_AUTHORITY = "com.lohmse.tatatasta.gifprovider"
        private const val SETTINGS_PREFS = "settings"
        private const val KEY_GIF_SEARCH_ENABLED = "gif_search_enabled"
        private const val KEY_TENOR_API_KEY = "tenor_api_key"
        private const val KEY_AUTO_CAPITALIZE = "auto_capitalize"
    }
}
