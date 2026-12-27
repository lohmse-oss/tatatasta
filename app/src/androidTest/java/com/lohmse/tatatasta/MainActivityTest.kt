package com.lohmse.tatatasta

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isChecked
import androidx.test.espresso.matcher.ViewMatchers.isNotChecked
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    private fun prefs() = InstrumentationRegistry.getInstrumentation().targetContext
        .getSharedPreferences("settings", Context.MODE_PRIVATE)

    @Test
    fun autoCapitalizeToggle_isSavedOnClick() {
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.cbAutoCapitalize)).check(matches(isChecked()))
            onView(withId(R.id.cbAutoCapitalize)).perform(click())
            onView(withId(R.id.cbAutoCapitalize)).check(matches(isNotChecked()))
            onView(withId(R.id.btnSaveSettings)).perform(click())
            assertFalse(prefs().getBoolean("auto_capitalize", true))
        }
    }

    @Test
    fun gifSearchToggle_isOffByDefault_andPersists() {
        prefs().edit().putBoolean("gif_search_enabled", false).apply()
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.cbGifSearch)).check(matches(isNotChecked()))
            onView(withId(R.id.cbGifSearch)).perform(click())
            onView(withId(R.id.btnSaveSettings)).perform(click())
            assertTrue(prefs().getBoolean("gif_search_enabled", false))
        }
    }
}
