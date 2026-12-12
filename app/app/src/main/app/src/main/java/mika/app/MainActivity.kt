package mika.app

import android.Manifest
import android.app.*
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.*
import android.webkit.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private var fileCallback: ValueCallback<Array<Uri>>? = null

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 999) {
            val res = if (resultCode == RESULT_OK && data?.data != null) arrayOf(data.data!!) else null
            fileCallback?.onReceiveValue(res)
            fileCallback = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scroll = ScrollView(this).apply { setBackgroundColor(0xFF140E24.toInt()) }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(44, 60, 44, 60)
        }

        val title = TextView(this).apply {
            text = "🎀 Mika 3D — Пульт управления"
            textSize = 21f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, 0, 0, 32)
        }

        val btnStart = Button(this).apply {
            text = "✨ Выпустить на рабочий стол"
            textSize = 15f
            setOnClickListener { checkAndStart() }
        }

        val btnStop = Button(this).apply {
            text = "❌ Убрать с экрана"
            textSize = 14f
            setOnClickListener { stopService(Intent(this@MainActivity, OverlayService::class.java)) }
        }

        val micSwitch = Switch(this).apply {
            text = "🎙️ Живой микрофон (авто-диалог)"
            textSize = 16f
            setTextColor(0xFFFFD6E6.toInt())
            setPadding(0, 32, 0, 32)
            isChecked = OverlayService.micEnabled
            setOnCheckedChangeListener { _, isChecked ->
                OverlayService.micEnabled = isChecked
                if (isChecked) OverlayService.instance?.startListeningLoop()
                else OverlayService.instance?.stopListeningLoop()
            }
        }

        val lblVoice = TextView(this).apply { text = "Персонаж:"; setTextColor(0xFFCCCCCC.toInt()) }
        val spVoice = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("🎀 Мита", "🌸 Жена (Японочка)", "🤖 Джарвис"))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    val ids = listOf("6dc11f3f67a543f6ad4537a4a347e224", "63bc41e652214372b15d9416a30a60b4", "3fc339d7c6474b11a221708e2a7b1c4b")
                    OverlayService.sendJS("window.setVoice && window.setVoice('${ids[pos]}')")
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }

        val lblLang = TextView(this).apply { text = "Язык общения:"; setTextColor(0xFFCCCCCC.toInt()); setPadding(0, 20, 0, 0) }
        val spLang = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("🇷🇺 Русский", "🇺🇸 English", "🇯🇵 日本語"))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    val langs = listOf("ru-RU", "en-US", "ja-JP")
                    OverlayService.currentLang = langs[pos]
                    OverlayService.sendJS("window.setLang && window.setLang('${langs[pos]}')")
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }

        val lblPose = TextView(this).apply { text = "Поза на экране:"; setTextColor(0xFFCCCCCC.toInt()); setPadding(0, 24, 0, 8) }
        val poseRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        listOf("🧍 Стой" to "idle", "💃 Танец" to "dance", "👋 Привет" to "wave").forEach { (label, code) ->
            poseRow.addView(Button(this).apply {
                text = label
                textSize = 12f
                setOnClickListener { OverlayService.sendJS("window.setPose && window.setPose('$code')") }
            })
        }

        val btnVrm = Button(this).apply {
            text = "📂 Загрузить свою модель (.vrm)"
            setOnClickListener {
                if (OverlayService.instance == null) {
                    Toast.makeText(this@MainActivity, "Сначала выпусти Мику на экран!", Toast.LENGTH_SHORT).show()
                } else {
                    OverlayService.instance?.openFileChooser { cb ->
                        fileCallback = cb
                        val i = Intent(Intent.ACTION_GET_CONTENT).apply { type = "*/*" }
                        @Suppress("DEPRECATION")
                        startActivityForResult(Intent.createChooser(i, "Выбери .vrm"), 999)
                    }
                }
            }
        }

        layout.addView(title)
        layout.addView(btnStart)
        layout.addView(btnStop)
        layout.addView(micSwitch)
        layout.addView(lblVoice)
        layout.addView(spVoice)
        layout.addView(lblLang)
        layout.addView(spLang)
        layout.addView(lblPose)
        layout.addView(poseRow)
        layout.addView(btnVrm)
        scroll.addView(layout)
        setContentView(scroll)
    }

    private fun checkAndStart() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Разреши показ поверх других окон!", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 101)
            return
        }
        val i = Intent(this, OverlayService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
        moveTaskToBack(true)
    }
}

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var web: WebView
    private var sr: SpeechRecognizer? = null
    private var isSpeakingNow = false
    private var pendingFileCb: ((ValueCallback<Array<Uri>>) -> Unit)? = null
    val mainHandler = Handler(Looper.getMainLooper())

    companion object {
        var instance: OverlayService? = null
        var micEnabled = true
        var currentLang = "ru-RU"
        fun sendJS(js: String) {
            instance?.mainHandler?.post { instance?.web?.evaluateJavascript(js, null) }
        }
    }

    fun openFileChooser(cb: (ValueCallback<Array<Uri>>) -> Unit) {
        pendingFileCb = cb
        sendJS("document.getElementById('fileInput').click()")
    }

    override fun onBind(intent: Intent?): IBinder? = null

    inner class MikaBridge {
        @JavascriptInterface
        fun onSpeakState(speaking: Boolean) {
            mainHandler.post {
                isSpeakingNow = speaking
                if (!speaking && micEnabled) {
                    mainHandler.postDelayed({ startListeningLoop() }, 400)
                } else if (speaking) {
                    sr?.cancel()
                }
            }
        }
    }

    fun stopListeningLoop() {
        mainHandler.post {
            try { sr?.destroy(); sr = null } catch (e: Exception) {}
        }
    }

    fun startListeningLoop() {
        mainHandler.post {
            if (!micEnabled || isSpeakingNow) return@post
            try {
                sr?.destroy()
                sr = SpeechRecognizer.createSpeechRecognizer(this)
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentLang)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                }
                sr?.setRecognitionListener(object : RecognitionListener {
                    override fun onResults(results: Bundle?) {
                        val text = results?.getStringArrayList("results_recognition")?.firstOrNull() ?: ""
                        if (text.isNotEmpty()) {
                            val safe = text.replace("'", "\\'").replace("\n", " ")
                            web.evaluateJavascript("window.askAI && window.askAI('$safe', false)", null)
                        } else if (micEnabled && !isSpeakingNow) {
                            mainHandler.postDelayed({ startListeningLoop() }, 500)
                        }
                    }
                    override fun onError(error: Int) {
                        if (micEnabled && !isSpeakingNow) {
                            mainHandler.postDelayed({ startListeningLoop() }, 800)
                        }
                    }
                    override fun onReadyForSpeech(p: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
