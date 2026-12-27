package com.lohmse.tatatasta

import android.content.Context
import android.inputmethodservice.Keyboard
import android.inputmethodservice.KeyboardView
import android.util.AttributeSet
import android.view.MotionEvent

class LearningKeyboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : KeyboardView(context, attrs) {

    private var wordStore: WordStore? = null

    fun setWordStore(store: WordStore) {
        wordStore = store
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val kb = keyboard
        val store = wordStore
        if (kb != null && store != null) {
            if (event.action == MotionEvent.ACTION_UP) {
                nearestKey(kb, event.x, event.y)?.let { key ->
                    val code = key.codes?.firstOrNull() ?: 0
                    store.recordTap(code, event.x - (key.x + key.width / 2f), event.y - (key.y + key.height / 2f))
                }
            }
            val code = nearestKey(kb, event.x, event.y)?.codes?.firstOrNull() ?: 0
            val offset = store.tapOffset(code)
            if (offset != null && (offset.first != 0f || offset.second != 0f)) {
                val shifted = MotionEvent.obtain(event)
                shifted.offsetLocation(-offset.first, -offset.second)
                val handled = super.onTouchEvent(shifted)
                shifted.recycle()
                return handled
            }
        }
        return super.onTouchEvent(event)
    }

    private fun nearestKey(kb: Keyboard, x: Float, y: Float): Keyboard.Key? {
        var best: Keyboard.Key? = null
        var bestDistance = Float.MAX_VALUE
        for (key in kb.getKeys()) {
            if (key.isInside(x.toInt(), y.toInt())) return key
            val centerX = key.x + key.width / 2f
            val centerY = key.y + key.height / 2f
            val distance = (centerX - x) * (centerX - x) + (centerY - y) * (centerY - y)
            if (distance < bestDistance) {
                bestDistance = distance
                best = key
            }
        }
        return best
    }
}
