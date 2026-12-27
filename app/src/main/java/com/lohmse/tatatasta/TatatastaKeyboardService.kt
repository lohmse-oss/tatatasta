package com.lohmse.tatatasta

import android.inputmethodservice.InputMethodService
import android.inputmethodservice.Keyboard
import android.inputmethodservice.KeyboardView
import android.view.View
import android.view.inputmethod.InputConnection

class TatatastaKeyboardService : InputMethodService(), KeyboardView.OnKeyboardActionListener {

    private lateinit var keyboardView: KeyboardView
    private var shiftActive = false

    override fun onCreateInputView(): View {
        keyboardView = layoutInflater.inflate(R.layout.keyboard_view, null) as KeyboardView
        keyboardView.keyboard = Keyboard(this, R.xml.qwertz)
        keyboardView.setOnKeyboardActionListener(this)
        keyboardView.isPreviewEnabled = false
        return keyboardView
    }

    override fun onStartInputView(editorInfo: android.view.inputmethod.EditorInfo?, restarting: Boolean) {
        super.onStartInputView(editorInfo, restarting)
        shiftActive = false
    }

    override fun onKey(primaryCode: Int, keyCodes: IntArray) {
        val inputConnection: InputConnection = currentInputConnection ?: return
        when (primaryCode) {
            Keyboard.KEYCODE_DELETE -> inputConnection.deleteSurroundingText(1, 0)
            Keyboard.KEYCODE_SHIFT -> shiftActive = !shiftActive
            10 -> inputConnection.commitText("\n", 1)
            else -> {
                val character = primaryCode.toChar()
                val text = if (shiftActive) character.uppercase().toString() else character.toString()
                inputConnection.commitText(text, 1)
                shiftActive = false
            }
        }
    }

    override fun onPress(primaryCode: Int) = Unit

    override fun onRelease(primaryCode: Int) = Unit

    override fun onText(text: CharSequence?) {
        text?.let { currentInputConnection?.commitText(it, 1) }
    }

    override fun swipeLeft() = Unit

    override fun swipeRight() = Unit

    override fun swipeDown() = Unit

    override fun swipeUp() = Unit
}
