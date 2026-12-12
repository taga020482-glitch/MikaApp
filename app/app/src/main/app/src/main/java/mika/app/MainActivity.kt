package mika.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Base64
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 888 && resultCode == RESULT_OK && data?.data != null) {
            val uri = data.data!!
            Toast.makeText(this, "Загружаю модель...", Toast.LENGTH_SHORT).show()
            Thread {
                try {
                    val bytes = contentResolver.openInputStream(uri)?.readBytes()
                    if (bytes != null) {
                        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                        OverlayService.sendJS("window.loadBase64Vrm && window.loadBase64Vrm('$b64')")
                    }
                } catch (e: Exception) {}
            }.start()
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
            text = "Mika 3D — Пульт управления"
            textSize = 20f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, 0, 0, 32)
        }

        val btnStart = Button(this).apply {
            text = "Выпустить на рабочий стол"
            textSize = 15f
            setOnClickListener { checkAndStart() }
        }

        val btnStop = Button(this).apply {
            text = "Убрать с экрана"
            textSize = 14f
            setOnClickListener { stopService(Intent(this@MainActivity, OverlayService::class.java)) }
        }

        val btnVrm = Button(this).apply {
            text = "Загрузить свою модель (.vrm)"
            textSize = 14f
            setOnClickListener {
                if (OverlayService.instance == null) {
                    Toast.makeText(this@MainActivity, "Сначала выпусти её на экран!", Toast.LENGTH_SHORT).show()
                } else {
                    val i = Intent(Intent.ACTION_GET_CONTENT).apply { type = "*/*" }
                    @Suppress("DEPRECATION")
                    startActivityForResult(Intent.createChooser(i, "Выбери .vrm файл"), 888)
                }
            }
        }

        val micSwitch = Switch(this).apply {
            text = "Живой микрофон (авто-диалог)"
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
                listOf("Мита", "Жена (Японочка)", "Джарвис"))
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
                listOf("Русский", "English", "Japanese"))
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
        listOf("Стой" to "idle", "Танец" to "dance", "Привет" to "wave").forEach { (label, code) ->
            poseRow.addView(Button(this).apply {
                text = label
                textSize = 12f
                setOnClickListener { OverlayService.sendJS("window.setPose && window.setPose('$code')") }
            })
        }

        layout.addView(title); layout.addView(btnStart); layout.addView(btnStop); layout.addView(btnVrm)
        layout.addView(micSwitch); layout.addView(lblVoice); layout.addView(spVoice)
        layout.addView(lblLang); layout.addView(spLang); layout.addView(lblPose); layout.addView(poseRow)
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
}class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var web: WebView
    private var sr: SpeechRecognizer? = null
    private var isSpeakingNow = false
    val mainHandler = Handler(Looper.getMainLooper())

    companion object {
        var instance: OverlayService? = null
        var micEnabled = true
        var currentLang = "ru-RU"
        fun sendJS(js: String) {
            instance?.mainHandler?.post { instance?.web?.evaluateJavascript(js, null) }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    inner class MikaBridge {
        @JavascriptInterface
        fun onSpeakState(speaking: Boolean) {
            mainHandler.post {
                isSpeakingNow = speaking
                if (!speaking && micEnabled) mainHandler.postDelayed({ startListeningLoop() }, 400)
                else if (speaking) { try { sr?.cancel() } catch (e: Exception) {} }
            }
        }
    }

    fun stopListeningLoop() {
        mainHandler.post { try { sr?.destroy(); sr = null } catch (e: Exception) {} }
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
                        } else if (micEnabled && !isSpeakingNow) mainHandler.postDelayed({ startListeningLoop() }, 500)
                    }
                    override fun onError(error: Int) {
                        if (micEnabled && !isSpeakingNow) mainHandler.postDelayed({ startListeningLoop() }, 800)
                    }
                    override fun onReadyForSpeech(p: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(v: Float) {}
                    override fun onBufferReceived(b: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onPartialResults(p: Bundle?) {}
                    override fun onEvent(t: Int, p: Bundle?) {}
                })
                sr?.startListening(intent)
            } catch (e: Exception) {}
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        val chId = "mika_ch"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(chId, "Mika 3D", NotificationManager.IMPORTANCE_LOW)
            )
        }
        startForeground(1, NotificationCompat.Builder(this, chId)
            .setContentTitle("Mika 3D на рабочем столе")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now).build())

        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        val dm = resources.displayMetrics
        val params = WindowManager.LayoutParams(
            (dm.widthPixels * 0.65).toInt(), (dm.heightPixels * 0.56).toInt(), flag,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (dm.widthPixels * 0.18).toInt(); y = (dm.heightPixels * 0.25).toInt()
        }

        web = WebView(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            settings.apply {
                javaScriptEnabled = true; domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false; allowFileAccess = true
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            }
            addJavascriptInterface(MikaBridge(), "AndroidMika")
            webViewClient = WebViewClient()
            loadUrl("file:///android_asset/index.html")
        }

        var ix = 0; var iy = 0; var tx = 0f; var ty = 0f; var dragging = false
        web.setOnTouchListener { _, e ->
            if (e.pointerCount >= 2) {
                when (e.actionMasked) {
                    MotionEvent.ACTION_POINTER_DOWN -> { dragging = true; ix = params.x; iy = params.y; tx = e.rawX; ty = e.rawY }
                    MotionEvent.ACTION_MOVE -> if (dragging) {
                        params.x = ix + (e.rawX - tx).toInt(); params.y = iy + (e.rawY - ty).toInt()
                        wm.updateViewLayout(web, params)
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> dragging = false
                }
                true
            } else {
                if (e.action == MotionEvent.ACTION_UP) dragging = false
                false
            }
        }
        wm.addView(web, params)
        if (micEnabled) mainHandler.postDelayed({ startListeningLoop() }, 1500)
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        stopListeningLoop()
        if (::web.isInitialized) web.destroy()
        if (::wm.isInitialized && ::web.isInitialized) wm.removeView(web)
    }
}
