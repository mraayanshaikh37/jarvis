package com.jarvis.app

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.*
import android.os.*
import android.speech.*
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.concurrent.thread

class JarvisService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var tts: TextToSpeech
    private lateinit var wake: WakeWord
    private var recognizer: SpeechRecognizer? = null
    @Volatile private var listening = false
    private var worker: Thread? = null
    private var alive = true

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("j", "Jarvis", NotificationManager.IMPORTANCE_LOW))
        val note = Notification.Builder(this, "j").setContentTitle("Jarvis is listening")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now).build()
        startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        wake = WakeWord(this)
        tts = TextToSpeech(this) { listenForWake() }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { main.post { if (id == "ask") listenForCommand() else listenForWake() } }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) { main.post { listenForWake() } }
        })
    }

    private fun say(text: String, id: String = "reply") {
        tts.language = if (text.any { it in '\u0900'..'\u097F' }) Locale("hi", "IN") else Locale.UK
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
    }

    private fun listenForWake() {
        if (!alive || listening) return
        listening = true
        wake.reset()
        worker = thread {
            val min = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val mic = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, 12800))
            val buf = ShortArray(1280)
            var heard = false
            mic.startRecording()
            while (listening && !heard) {
                if (mic.read(buf, 0, buf.size) == buf.size) heard = wake.score(buf) > 0.5f
            }
            mic.release()
            if (heard) main.post { listening = false; say("Yes sir?", "ask") }
        }
    }

    private fun listenForCommand() {
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onResults(r: Bundle) {
                    val text = r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (text == null) listenForWake() else ask(text)
                }
                override fun onError(e: Int) { listenForWake() }
                override fun onReadyForSpeech(p: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(v: Float) {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(p: Bundle?) {}
                override fun onEvent(t: Int, p: Bundle?) {}
            })
            startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN"))
        }
    }

    private fun ask(text: String) {
        val prefs = getSharedPreferences("jarvis", MODE_PRIVATE)
        thread {
            val result = runCatching {
                val c = URL(prefs.getString("url", "")).openConnection() as HttpURLConnection
                c.connectTimeout = 10000; c.readTimeout = 20000; c.doOutput = true
                c.setRequestProperty("Authorization", "Bearer " + prefs.getString("token", ""))
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(JSONObject().put("text", text).toString().toByteArray()) }
                JSONObject(c.inputStream.bufferedReader().readText())
            }
            main.post {
                val json = result.getOrNull()
                if (json == null) say("Sorry sir, I can't reach the server.")
                else say(runCatching { Actions.run(this, json) }.getOrDefault("Sorry sir, I couldn't do that."))
            }
        }
    }

    override fun onDestroy() {
        alive = false; listening = false
        worker?.join(500)
        main.removeCallbacksAndMessages(null)
        recognizer?.destroy(); tts.shutdown()
        super.onDestroy()
    }
}
