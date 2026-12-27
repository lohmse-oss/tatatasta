package com.lohmse.tatatasta

import android.content.Context
import android.inputmethodservice.Keyboard
import android.inputmethodservice.KeyboardView
import android.view.MotionEvent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LearningKeyboardViewTest {

    private lateinit var context: Context
    private lateinit var store: WordStore
    private lateinit var view: LearningKeyboardView

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        store = WordStore(context)
        view = LearningKeyboardView(context)
        view.setWordStore(store)
        view.keyboard = Keyboard(context, R.xml.qwertz)
        view.setOnKeyboardActionListener(object : KeyboardView.OnKeyboardActionListener {
            override fun onKey(primaryCode: Int, keyCodes: IntArray) = Unit
            override fun onPress(primaryCode: Int) = Unit
            override fun onRelease(primaryCode: Int) = Unit
            override fun onText(text: CharSequence?) = Unit
            override fun swipeLeft() = Unit
            override fun swipeRight() = Unit
            override fun swipeDown() = Unit
            override fun swipeUp() = Unit
        })
    }

    private fun tapKey(code: Int, dx: Float = 0f, dy: Float = 0f) {
        val key = view.keyboard.getKeys().first { it.codes?.firstOrNull() == code }
        val x = key.x + key.width / 2f + dx
        val y = key.y + key.height / 2f + dy
        view.dispatchTouchEvent(MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, x, y, 0))
        view.dispatchTouchEvent(MotionEvent.obtain(0, 0, MotionEvent.ACTION_UP, x, y, 0))
    }

    @Test
    fun tap_isRecordedInWordStore() {
        repeat(5) { tapKey(113, dx = 3f, dy = -1f) }
        val offset = store.tapOffset(113)
        assertNotNull(offset)
        assertEquals(3f, offset!!.first, 0.001f)
        assertEquals(-1f, offset.second, 0.001f)
    }

    @Test
    fun tap_belowMinTaps_yieldsNoOffset() {
        repeat(4) { tapKey(119) }
        assertNull(store.tapOffset(119))
    }
}
