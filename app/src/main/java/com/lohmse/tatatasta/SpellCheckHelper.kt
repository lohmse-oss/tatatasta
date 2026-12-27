package com.lohmse.tatatasta

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.textservice.SentenceSuggestionsInfo
import android.view.textservice.SpellCheckerSession
import android.view.textservice.SuggestionsInfo
import android.view.textservice.TextInfo
import android.view.textservice.TextServicesManager
import java.util.Collections
import java.util.Locale
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicInteger

class SpellCheckHelper(context: Context) {

    private val textServicesManager: TextServicesManager? =
        context.getSystemService(Context.TEXT_SERVICES_MANAGER_SERVICE) as? TextServicesManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val directExecutor = Executor { command -> command.run() }
    private var requestCounter = 0

    fun suggestions(word: String, locales: List<Locale>, callback: (List<String>) -> Unit) {
        val requestId = ++requestCounter
        val tsm = textServicesManager
        if (tsm == null || locales.isEmpty() || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            callback(emptyList())
            return
        }
        val collected = Collections.synchronizedList(ArrayList<String>())
        val pending = AtomicInteger(locales.size)
        val sessions = Collections.synchronizedList(ArrayList<SpellCheckerSession>())

        fun deliver() {
            mainHandler.post {
                sessions.forEach {
                    try {
                        it.close()
                    } catch (e: Exception) {
                        // Session bereits getrennt
                    }
                }
                if (requestId == requestCounter) callback(collected.distinct())
            }
        }

        for (locale in locales) {
            val session = try {
                val params = SpellCheckerSession.SpellCheckerSessionParams.Builder()
                    .setLocale(locale)
                    .build()
                tsm.newSpellCheckerSession(params, directExecutor, locale, object : SpellCheckerSession.SpellCheckerSessionListener {
                    override fun onServiceConnected() = Unit
                    override fun onServiceDisconnected() = Unit
                    override fun onGetSuggestions(results: Array<SuggestionsInfo>) {
                        for (info in results) {
                            for (i in 0 until info.suggestionsCount) collected.add(info.getSuggestionAt(i))
                        }
                        if (pending.decrementAndGet() == 0) deliver()
                    }
                    override fun onGetSentenceSuggestions(results: Array<SentenceSuggestionsInfo>) {
                        for (sentenceInfo in results) {
                            var i = 0
                            while (true) {
                                val info = try {
                                    sentenceInfo.getSuggestionsInfoAt(i)
                                } catch (e: Exception) {
                                    null
                                } ?: break
                                for (j in 0 until info.suggestionsCount) collected.add(info.getSuggestionAt(j))
                                i++
                            }
                        }
                        if (pending.decrementAndGet() == 0) deliver()
                    }
                })
            } catch (e: Exception) {
                null
            }
            if (session == null) {
                if (pending.decrementAndGet() == 0) deliver()
                continue
            }
            sessions.add(session)
            try {
                @Suppress("DEPRECATION")
                session.getSuggestions(TextInfo(word), SUGGESTIONS_LIMIT)
            } catch (e: Exception) {
                try {
                    session.close()
                } catch (ignored: Exception) {
                    // Session bereits getrennt
                }
                if (pending.decrementAndGet() == 0) deliver()
            }
        }
    }

    companion object {
        private const val SUGGESTIONS_LIMIT = 8
    }
}
