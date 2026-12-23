package com.jarvis.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val prefs = getSharedPreferences("jarvis", MODE_PRIVATE)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 160, 48, 48) }
        fun field(hint: String, key: String) = EditText(this).also {
            it.hint = hint; it.setText(prefs.getString(key, "")); box.addView(it)
        }
        fun button(label: String, run: () -> Unit) =
            box.addView(Button(this).apply { text = label; setOnClickListener { run() } })
        val url = field("Worker URL (https://...)", "url")
        val token = field("Secret token", "token")
        button("1. Allow mic, contacts, notifications") {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.READ_CONTACTS,
                Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        button("2. Allow display over other apps") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        button("3. Start Jarvis") {
            prefs.edit().putString("url", url.text.toString().trim()).putString("token", token.text.toString().trim()).apply()
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == 0)
                startForegroundService(Intent(this, JarvisService::class.java))
            else Toast.makeText(this, "Allow the microphone first", Toast.LENGTH_LONG).show()
        }
        button("Stop") { stopService(Intent(this, JarvisService::class.java)) }
        setContentView(box)
    }
}
