package com.nightwise.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.RingtoneManager
import android.net.Uri
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.activity.result.contract.ActivityResultContracts
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.json.JSONObject
import android.os.Build
import android.os.Bundle
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.webkit.WebViewAssetLoader

class MainActivity : ComponentActivity() {
    private lateinit var web: WebView
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var pageReady = false
    private var pendingImport: String? = null

    private var afterHealthPerms: ((Set<String>) -> Unit)? = null
    private val healthPerms = registerForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        afterHealthPerms?.invoke(granted)
        afterHealthPerms = null
    }

    private var pickingFor: String = ""
    private val pickTone = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val data = res.data ?: return@registerForActivityResult
        val uri: Uri? = if (Build.VERSION.SDK_INT >= 33) {
            data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        }
        val title = if (uri == null) "Default alarm sound" else try {
            RingtoneManager.getRingtone(this, uri)?.getTitle(this) ?: "Custom sound"
        } catch (_: Exception) { "Custom sound" }
        sendJs("nwSoundPicked", JSONObject().put("uri", uri?.toString() ?: "").put("title", title).toString())
    }

    fun pickSound(current: String) {
        runOnUiThread {
            val i = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM or RingtoneManager.TYPE_RINGTONE)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Alarm sound")
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            if (current.isNotEmpty()) i.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(current))
            pickingFor = current
            try { pickTone.launch(i) } catch (_: Exception) { }
        }
    }

    private val pickFile = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        fileCallback?.onReceiveValue(if (uri != null) arrayOf(uri) else null)
        fileCallback = null
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        val root = FrameLayout(this)
        root.setBackgroundColor(Color.parseColor("#0B1418"))
        web = WebView(this)
        web.setBackgroundColor(Color.parseColor("#0B1418"))
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.allowFileAccess = false
        // Respect the phone's font size setting.
        web.settings.textZoom = (resources.configuration.fontScale * 100).toInt().coerceIn(85, 200)
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                loader.shouldInterceptRequest(request.url)

            override fun onPageFinished(view: WebView, url: String) {
                pageReady = true
                deliverImport()
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (request.url.host == "appassets.androidplatform.net") return false
                try { startActivity(Intent(Intent.ACTION_VIEW, request.url)) } catch (_: Exception) { }
                return true
            }
        }
        // Lets the page's "Choose Sleep Cycle file" button open the Android file picker.
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView,
                callback: ValueCallback<Array<Uri>>,
                params: FileChooserParams
            ): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = callback
                return try {
                    pickFile.launch("*/*")
                    true
                } catch (_: Exception) {
                    fileCallback = null
                    false
                }
            }
        }
        web.addJavascriptInterface(Bridge(this), "Android")
        root.addView(web, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        setContentView(root)

        // Android 15 draws apps edge to edge: keep content clear of the status and navigation bars.
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            WindowInsetsCompat.CONSUMED
        }

        web.loadUrl("https://appassets.androidplatform.net/assets/index.html")
        handleShare(intent)

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                web.evaluateJavascript("window.nwBack?window.nwBack():false") { r ->
                    if (r != "true") finish()
                }
            }
        })
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShare(intent)
    }

    /** A Sleep Cycle CSV shared to Nightwise ("Share" → Nightwise) is read and handed to the importer. */
    private fun handleShare(incoming: Intent?) {
        val intent = incoming ?: return
        if (intent.action != Intent.ACTION_SEND) return
        val uri: Uri? = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        val text = try {
            if (uri != null) {
                contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            } else {
                intent.getStringExtra(Intent.EXTRA_TEXT)
            }
        } catch (_: Exception) { null }
        intent.action = Intent.ACTION_MAIN
        if (text.isNullOrBlank() || text.length > 8_000_000) return
        pendingImport = text
        deliverImport()
    }

    private fun deliverImport() {
        val t = pendingImport ?: return
        if (!pageReady) return
        pendingImport = null
        web.evaluateJavascript("window.nwImportText&&window.nwImportText(" + JSONObject.quote(t) + ")", null)
    }

    private fun sendJs(fn: String, json: String) {
        runOnUiThread {
            web.evaluateJavascript("window.$fn&&window.$fn(" + JSONObject.quote(json) + ")", null)
        }
    }

    /** Ask for Health Connect access if needed, then run [then] with the granted permissions. */
    private fun withHealth(then: (Set<String>) -> Unit, denied: () -> Unit) {
        runOnUiThread {
            if (!Health.available(this)) { denied(); return@runOnUiThread }
            val client = Health.client(this)
            lifecycleScope.launch {
                try {
                    val wanted = Health.wanted(client)
                    val granted = client.permissionController.getGrantedPermissions()
                    if (granted.containsAll(wanted)) {
                        then(granted)
                    } else {
                        afterHealthPerms = { g -> if (g.contains(Health.READ) || g.contains(Health.WRITE)) then(g) else denied() }
                        healthPerms.launch(wanted)
                    }
                } catch (_: Exception) { denied() }
            }
        }
    }

    fun healthImport() {
        withHealth({ granted ->
            if (!granted.contains(Health.READ)) {
                sendJs("nwHealthResult", Health.error("Nightwise wasn't allowed to read sleep in Health Connect."))
            } else {
                lifecycleScope.launch {
                    val result = try {
                        Health.readAll(Health.client(this@MainActivity), granted)
                    } catch (e: Exception) {
                        Health.error("Couldn't read from Health Connect: " + (e.message ?: "unknown error"))
                    }
                    sendJs("nwHealthResult", result)
                }
            }
        }, {
            sendJs("nwHealthResult", Health.error("Health Connect isn't available or access wasn't given. You can install or update it from the Play Store."))
        })
    }

    fun healthRequest() {
        withHealth({ g -> sendJs("nwHealthPerm", JSONObject().put("write", g.contains(Health.WRITE)).toString()) },
            { sendJs("nwHealthPerm", JSONObject().put("write", false).toString()) })
    }

    fun healthWrite(start: Long, end: Long, id: String) {
        runOnUiThread {
            if (!Health.available(this)) return@runOnUiThread
            lifecycleScope.launch {
                try {
                    val client = Health.client(this@MainActivity)
                    if (client.permissionController.getGrantedPermissions().contains(Health.WRITE)) {
                        Health.write(client, start, end, id)
                    }
                } catch (_: Exception) { }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::web.isInitialized) web.evaluateJavascript("window.nwResume&&window.nwResume()", null)
    }
}
