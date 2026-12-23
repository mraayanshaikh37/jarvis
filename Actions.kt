package com.jarvis.app

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract.CommonDataKinds.Phone
import org.json.JSONObject

object Actions {
    fun run(c: Context, j: JSONObject): String {
        val target = j.optString("target")
        val reply = j.optString("reply", "Done, sir.")
        fun go(i: Intent) = c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        when (j.optString("action")) {
            "open_app" -> {
                val pm = c.packageManager
                val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                val name = target.lowercase()
                if (name.isBlank()) return "Which app, sir?"
                val app = apps.firstOrNull { it.loadLabel(pm).toString().lowercase() == name }
                    ?: apps.firstOrNull { it.loadLabel(pm).toString().lowercase().contains(name) }
                    ?: return "I couldn't find $target, sir."
                go(pm.getLaunchIntentForPackage(app.activityInfo.packageName)!!)
            }
            "search" -> go(Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, target))
            "youtube" -> go(Intent(Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(target))))
            "call" -> {
                val number = numberFor(c, target) ?: return "I couldn't find $target in your contacts."
                go(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)))
            }
            "sms" -> {
                val number = numberFor(c, target) ?: return "I couldn't find $target in your contacts."
                go(Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null))
                    .putExtra("sms_body", j.optString("message")))
            }
            "alarm" -> go(Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, j.getInt("hour"))
                .putExtra(AlarmClock.EXTRA_MINUTES, j.optInt("minute"))
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true))
            "timer" -> go(Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, j.getInt("seconds"))
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true))
            "torch_on", "torch_off" -> {
                val cm = c.getSystemService(CameraManager::class.java)
                val id = cm.cameraIdList.first {
                    cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                }
                cm.setTorchMode(id, j.optString("action") == "torch_on")
            }
        }
        return reply
    }

    private fun numberFor(c: Context, name: String): String? {
        if (name.isBlank()) return null
        val uri = Uri.withAppendedPath(Phone.CONTENT_FILTER_URI, Uri.encode(name))
        return c.contentResolver.query(uri, arrayOf(Phone.NUMBER), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
    }
}
