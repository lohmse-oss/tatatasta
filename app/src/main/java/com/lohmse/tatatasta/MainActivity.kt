package com.lohmse.tatatasta

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val prefs = getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE)
        val cbGifSearch = findViewById<CheckBox>(R.id.cbGifSearch)
        val etTenorKey = findViewById<EditText>(R.id.etTenorKey)
        val cbAutoCapitalize = findViewById<CheckBox>(R.id.cbAutoCapitalize)
        cbGifSearch.isChecked = prefs.getBoolean(KEY_GIF_SEARCH_ENABLED, false)
        etTenorKey.setText(prefs.getString(KEY_TENOR_API_KEY, ""))
        cbAutoCapitalize.isChecked = prefs.getBoolean(KEY_AUTO_CAPITALIZE, true)

        findViewById<Button>(R.id.btnOpenKeyboardSettings).setOnClickListener {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        findViewById<Button>(R.id.btnSaveSettings).setOnClickListener {
            prefs.edit()
                .putBoolean(KEY_GIF_SEARCH_ENABLED, cbGifSearch.isChecked)
                .putString(KEY_TENOR_API_KEY, etTenorKey.text.toString().trim())
                .putBoolean(KEY_AUTO_CAPITALIZE, cbAutoCapitalize.isChecked)
                .apply()
        }
    }

    companion object {
        private const val SETTINGS_PREFS = "settings"
        private const val KEY_GIF_SEARCH_ENABLED = "gif_search_enabled"
        private const val KEY_TENOR_API_KEY = "tenor_api_key"
        private const val KEY_AUTO_CAPITALIZE = "auto_capitalize"
    }
}
