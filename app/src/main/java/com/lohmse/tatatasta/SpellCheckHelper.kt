package com.lohmse.tatatasta

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.textservice.SpellCheckerSession
import android.view.textservice.SuggestionsInfo
import android.view.textservice.TextInfo
import android.view.textservice.TextServicesManager
import java.util.Locale

class SpellCheckHelper(context: Context) {

    private val textServicesManager: TextServicesManager? =
        context.getSystemService(Context.TEXT_SERVICES_MANAGER_SERVICE) as? TextServicesManager
    private val sessions = HashMap<Locale, SpellCheckerSession?>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var requestCounter = 0

    fun suggestions(word: String, locales: List<Locale>, callback: (List<String>) -> Unit) {
        val requestId = ++requestCounter
        val collected = ArrayList<String>()
        var pending = locales.size
        if (pending == 0) {
            callback(emptyList())
            return
        }
        for (locale in locales) {
            val session = sessions.getOrPut(locale) {
                textServicesManager?.newSpellCheckerSession(null, locale, null)
            }
            if (session == null) {
                if (--pending == 0) deliver(requestId, collected, callback)
                continue
            }
            try {
                session.getSuggestions(TextInfo(word), object : SpellCheckerSession.SuggestionsListener {
                    override fun onGetSuggestions(suggestionsInfos: Array<SuggestionsInfo>) {
                        for (info in suggestionsInfos) {
                            for (i in 0 until info.suggestionsCount) {
                                collected.add(info.getSuggestionAt(i))
                            }
                        }
                        if (--pending == 0) deliver(requestId, collected, callback)
                    }
                })
            } catch (e: Exception) {
                if (--pending == 0) deliver(requestId, collected, callback)
            }
        }
    }

    fun close() {
        for (session in sessions.values) {
            try {
                session?.close()
            } catch (e: Exception) {
                // Session bereits getrennt
            }
        }
        sessions.clear()
    }

    private fun deliver(requestId: Int, collected: List<String>, callback: (List<String>) -> Unit) {
        mainHandler.post {
            if (requestId == requestCounter) callback(collected.distinct())
        }
    }
}
