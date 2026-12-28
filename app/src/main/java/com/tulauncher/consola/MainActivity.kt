package com.tulauncher.consola

import android.app.Activity
import android.app.AlertDialog
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.hardware.input.InputManager
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
    private lateinit var webView: WebView
    private val prefs by lazy { getSharedPreferences("consolahub", Context.MODE_PRIVATE) }
    private var receiverRegistered = false
    private var pendingImageTarget: String? = null
    private var exitDialog: AlertDialog? = null
    private val inputManager by lazy { getSystemService(Context.INPUT_SERVICE) as InputManager }
    private val inputListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = publishGamepads()
        override fun onInputDeviceRemoved(deviceId: Int) = publishGamepads()
        override fun onInputDeviceChanged(deviceId: Int) = publishGamepads()
    }

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            if (action in PACKAGE_ACTIONS) {
                val pkg = intent.data?.schemeSpecificPart.orEmpty()
                val event = JSONObject().put("action", action).put("package", pkg).toString()
                if (::webView.isInitialized && !isDestroyed) webView.post { webView.evaluateJavascript("window.onNativePackageChanged && window.onNativePackageChanged($event)", null) }
                AndroidBridge().refreshApps()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawableResource(android.R.color.black)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        webView = WebView(this)
        webView.setBackgroundColor(android.graphics.Color.BLACK)
        webView.settings.javaScriptEnabled = true
        webView.settings.mediaPlaybackRequiresUserGesture = true
        webView.settings.domStorageEnabled = true
        webView.settings.allowFileAccess = true
        webView.settings.allowContentAccess = true
        webView.settings.allowFileAccessFromFileURLs = false
        webView.settings.allowUniversalAccessFromFileURLs = false
        webView.settings.cacheMode = android.webkit.WebSettings.LOAD_NO_CACHE
        webView.isLongClickable = false
        webView.setOnLongClickListener { true }
        webView.webViewClient = WebViewClient()
        webView.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(message: android.webkit.ConsoleMessage): Boolean {
                Log.d("ConsolaHub-Web", message.message() + " (" + message.sourceId() + ":" + message.lineNumber() + ")")
                return true
            }
        }
        webView.addJavascriptInterface(AndroidBridge(), "AndroidLauncher")
        setContentView(webView)
        val packageInfo = packageManager.getPackageInfo(packageName, 0)
        @Suppress("DEPRECATION") val installedVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) packageInfo.longVersionCode else packageInfo.versionCode.toLong()
        val versionStamp = "$installedVersionCode:${packageInfo.versionName}"
        if (prefs.getString("web_version_stamp", null) != versionStamp) {
            webView.clearCache(true)
            prefs.edit().putString("web_version_stamp", versionStamp).apply()
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!::webView.isInitialized) return
                webView.evaluateJavascript("window.P54Navigation ? window.P54Navigation.back() : false") { handled ->
                    if (handled != "true" && !isFinishing && exitDialog?.isShowing != true) showExitDialog()
                }
            }
        })
        publishGamepads()
        webView.loadUrl("file:///android_asset/index.html")
    }

    override fun onStart() {
        super.onStart()
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            PACKAGE_ACTIONS.forEach { addAction(it) }
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(packageReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(packageReceiver, filter)
        }
        receiverRegistered = true
        inputManager.registerInputDeviceListener(inputListener, null)
        publishGamepads()
    }

    override fun onStop() {
        inputManager.unregisterInputDeviceListener(inputListener)
        if (receiverRegistered) {
            unregisterReceiver(packageReceiver)
            receiverRegistered = false
        }
        super.onStop()
    }

    override fun onResume() { super.onResume(); if (::webView.isInitialized) { webView.onResume(); publishGamepads(); webView.post { webView.evaluateJavascript("window.P54NativeResume && window.P54NativeResume()", null) }; AndroidBridge().refreshApps() } }
    override fun onPause() { if (::webView.isInitialized) webView.onPause(); super.onPause() }

    override fun onDestroy() {
        if (::webView.isInitialized) {
            webView.removeJavascriptInterface("AndroidLauncher")
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        }
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    private fun publishGamepads() {
        if (!::webView.isInitialized) return
        val devices = JSONArray()
        InputDevice.getDeviceIds().forEach { id ->
            val device = InputDevice.getDevice(id) ?: return@forEach
            if ((device.sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD || (device.sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK) {
                devices.put(JSONObject().put("id", device.id).put("name", device.name).put("vendorId", device.vendorId).put("productId", device.productId))
            }
        }
        val json = devices.toString()
        webView.post { webView.evaluateJavascript("window.onNativeGamepadState && window.onNativeGamepadState($json)", null) }
    }
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != IMAGE_REQUEST) return
        val target = pendingImageTarget ?: ""
        pendingImageTarget = null
        val uri = if (resultCode == RESULT_OK) data?.data else null
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
            } catch (_: IllegalArgumentException) {
            }
        }
        val js = "window.onNativeImagePicked && window.onNativeImagePicked(" +
            JSONObject.quote(target) + "," + JSONObject.quote(uri?.toString() ?: "") + ")"
        if (::webView.isInitialized) webView.post { webView.evaluateJavascript(js, null) }
    }

    private fun showExitDialog() { runOnUiThread { if (isFinishing || exitDialog?.isShowing == true) return@runOnUiThread; exitDialog = AlertDialog.Builder(this).setTitle("P54").setMessage("¿Querés salir o dejar la consola en modo reposo?").setNegativeButton("Cancelar", null).setNeutralButton("Modo reposo") { _, _ -> webView.evaluateJavascript("window.P54Navigation && window.P54Navigation.sleep()", null) }.setPositiveButton("Salir") { _, _ -> finish() }.create(); exitDialog?.show() } }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val source = (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        if (source && event.keyCode in GAMEPAD_KEYS && ::webView.isInitialized) {
            val js = "window.ConsolaHubInput && window.ConsolaHubInput.physical(" +
                JSONObject.quote(event.keyCode.toString()) + "," + (event.action == KeyEvent.ACTION_DOWN) + ")"
            webView.post { webView.evaluateJavascript(js, null) }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        val source = (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        if (source && ::webView.isInitialized && event.action == MotionEvent.ACTION_MOVE) {
            val x = event.getAxisValue(MotionEvent.AXIS_X).toDouble()
            val y = event.getAxisValue(MotionEvent.AXIS_Y).toDouble()
            val z = event.getAxisValue(MotionEvent.AXIS_Z).toDouble()
            val rz = event.getAxisValue(MotionEvent.AXIS_RZ).toDouble()
            val rx = event.getAxisValue(MotionEvent.AXIS_RX).toDouble()
            val ry = event.getAxisValue(MotionEvent.AXIS_RY).toDouble()
            val hx = event.getAxisValue(MotionEvent.AXIS_HAT_X).toDouble()
            val hy = event.getAxisValue(MotionEvent.AXIS_HAT_Y).toDouble()
            val lt = event.getAxisValue(MotionEvent.AXIS_LTRIGGER).toDouble()
            val rt = event.getAxisValue(MotionEvent.AXIS_RTRIGGER).toDouble()
            webView.post { webView.evaluateJavascript("window.ConsolaHubInput && window.ConsolaHubInput.axes($x,$y,$z,$rz,$rx,$ry,$hx,$hy,$lt,$rt)", null) }
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }

    inner class AndroidBridge {
        @JavascriptInterface fun refreshApps() {
            thread(name = "ConsolaHub-app-scan") {
                val data = try { queryApps().toString() } catch (e: Exception) {
                    Log.e("ConsolaHub", "No se pudo consultar la biblioteca", e); "[]"
                }
                if (::webView.isInitialized && !isDestroyed) webView.post { webView.evaluateJavascript("window.onNativeApps && window.onNativeApps($data)", null) }
            }
        }

        @JavascriptInterface fun openApp(packageId: String): Boolean {
            if (packageId.isBlank() || packageId.length > 255) return false
            return try {
                val launch = packageManager.getLaunchIntentForPackage(packageId) ?: return false
                runOnUiThread { launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(launch) }
                true
            } catch (e: Exception) { Log.w("ConsolaHub", "No se pudo abrir " + packageId, e); false }
        }

        @JavascriptInterface fun getProfiles(): String =
            prefs.getString(KEY_PROFILES, defaultProfiles()) ?: defaultProfiles()

        @JavascriptInterface fun getActiveProfile(): String =
            prefs.getString(KEY_ACTIVE_PROFILE, "default") ?: "default"

        @JavascriptInterface fun setActiveProfile(id: String): Boolean {
            if (id.isBlank() || id.length > 64) return false
            val profiles = try { JSONArray(getProfiles()) } catch (_: Exception) { JSONArray() }
            if ((0 until profiles.length()).none { profiles.optJSONObject(it)?.optString("id") == id }) return false
            prefs.edit().putString(KEY_ACTIVE_PROFILE, id).apply()
            return true
        }

        @JavascriptInterface fun saveProfiles(raw: String): Boolean {
            if (raw.length > 128_000) return false
            return try {
                val input = JSONArray(raw)
                val output = JSONArray()
                val ids = HashSet<String>()
                var hasDefault = false
                for (i in 0 until input.length()) {
                    val item = input.optJSONObject(i) ?: continue
                    val id = item.optString("id").take(64)
                    val name = item.optString("name").trim().take(32)
                    if (id.isBlank() || name.isBlank() || !id.matches(Regex("[A-Za-z0-9_-]+")) || !ids.add(id) || item.has("pin")) continue
                    val isDefault = id == "default"
                    if (isDefault) hasDefault = true
                    val salt = if (isDefault) "" else item.optString("pinSalt").take(128)
                    val hash = if (isDefault) "" else item.optString("pinHash").take(128)
                    if (salt.isEmpty() != hash.isEmpty()) continue
                    output.put(JSONObject()
                        .put("id", id)
                        .put("name", if (isDefault) "Jugador 1" else name)
                        .put("pinSalt", salt)
                        .put("pinHash", hash)
                        .put("avatar", safeImageUri(item.optString("avatar")))
                        .put("wallpaper", safeImageUri(item.optString("wallpaper"))))
                }
                if (!hasDefault || output.length() == 0) return false
                prefs.edit().putString(KEY_PROFILES, output.toString()).apply()
                val active = getActiveProfile()
                if ((0 until output.length()).none { output.optJSONObject(it)?.optString("id") == active }) {
                    prefs.edit().putString(KEY_ACTIVE_PROFILE, "default").apply()
                }
                true
            } catch (e: Exception) { Log.w("ConsolaHub", "Perfiles rechazados", e); false }
        }

        @JavascriptInterface fun newPinSalt(): String {
            val salt = ByteArray(16); SecureRandom().nextBytes(salt)
            return Base64.encodeToString(salt, Base64.NO_WRAP)
        }

        @JavascriptInterface fun hashPin(pin: String, salt: String): String {
            if (!pin.matches(Regex("[0-9]{1,4}")) || salt.length > 128) return ""
            return try {
                val mac = Mac.getInstance("HmacSHA256")
                mac.init(pinKey())
                mac.update(Base64.decode(salt, Base64.NO_WRAP))
                Base64.encodeToString(mac.doFinal(pin.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
            } catch (e: Exception) { Log.e("ConsolaHub", "No se pudo proteger el PIN", e); "" }
        }

        @JavascriptInterface fun verifyPin(pin: String, salt: String, expected: String): Boolean {
            if (!pin.matches(Regex("[0-9]{1,4}")) || expected.isBlank()) return false
            return try {
                MessageDigest.isEqual(
                    Base64.decode(hashPin(pin, salt), Base64.NO_WRAP),
                    Base64.decode(expected, Base64.NO_WRAP)
                )
            } catch (_: Exception) { false }
        }

        @JavascriptInterface fun pickImage(target: String): Boolean {
            if (target != "avatar") return false
            runOnUiThread {
                try {
                    pendingImageTarget = target
                    startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "image/*"
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                    }, IMAGE_REQUEST)
                } catch (e: Exception) {
                    pendingImageTarget = null
                    Log.w("ConsolaHub", "No se pudo abrir el selector de imágenes", e)
                }
            }
            return true
        }

        @JavascriptInterface fun enableMediaPlayback() {
            if (::webView.isInitialized && !isDestroyed) {
                webView.post { webView.settings.mediaPlaybackRequiresUserGesture = false }
            }
        }
        @JavascriptInterface fun getConnectivity(): String {
            val wifi = try {
                val manager = getSystemService(Context.WIFI_SERVICE) as WifiManager
                if (manager.isWifiEnabled) "activado" else "desactivado"
            } catch (_: Exception) { "desconocido" }
            val bluetooth = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "consultá los ajustes del sistema" else try {
                val adapter = BluetoothAdapter.getDefaultAdapter()
                when { adapter == null -> "no disponible"; adapter.isEnabled -> "activado"; else -> "desactivado" }
            } catch (_: Exception) { "desconocido" }
            return JSONObject().put("wifi", wifi).put("bluetooth", bluetooth).toString()
        }

        @JavascriptInterface fun openSystemSettings(section: String): Boolean {
            val action = when (section) {
                "wifi" -> Settings.ACTION_WIFI_SETTINGS
                "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
                else -> Settings.ACTION_SETTINGS
            }
            return try { runOnUiThread { startActivity(Intent(action)) }; true } catch (_: Exception) { false }
        }

        @JavascriptInterface fun getDeviceInfo(): String {
            val version = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "desconocida" } catch (_: Exception) { "desconocida" }
            return JSONObject()
                .put("app", "P54 " + version)
                .put("android", Build.VERSION.RELEASE ?: "desconocida")
                .put("sdk", Build.VERSION.SDK_INT)
                .put("device", (Build.MANUFACTURER + " " + Build.MODEL).trim())
                .toString()
        }

        @JavascriptInterface fun getBatteryInfo(): String {
            val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return "{}"
            val level = battery.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1)
            val scale = battery.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1)
            val percent = if (level >= 0 && scale > 0) level * 100 / scale else -1
            val status = battery.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1)
            return JSONObject().put("level", percent).put("charging", status == android.os.BatteryManager.BATTERY_STATUS_CHARGING || status == android.os.BatteryManager.BATTERY_STATUS_FULL).toString()
        }
        @JavascriptInterface fun openAppDetails(packageId: String): Boolean {
            if (packageId.isBlank() || packageId.length > 255) return false
            return try { runOnUiThread { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + packageId))) }; true } catch (_: Exception) { false }
        }
        @JavascriptInterface fun openStore(category: String): Boolean {
            val query = when (category) { "juegos" -> "juegos"; "musica" -> "música"; "entretenimiento" -> "entretenimiento"; else -> return false }
            return try { runOnUiThread { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=" + Uri.encode(query)))) }; true } catch (_: Exception) { false }
        }
        @JavascriptInterface fun requestExit() {
            runOnUiThread {
                if (isFinishing || exitDialog?.isShowing == true) return@runOnUiThread
                exitDialog = AlertDialog.Builder(this@MainActivity)
                    .setTitle("Salir de P54")
                    .setMessage("¿Querés cerrar la aplicación?")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Salir") { _, _ -> finish() }
                    .create()
                exitDialog?.show()
            }
        }
        @JavascriptInterface fun shareLocal(text: String): Boolean {
            if (text.isBlank() || text.length > 1000) return false
            return try {
                runOnUiThread {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                    startActivity(Intent.createChooser(send, "Compartir desde P54"))
                }
                true
            } catch (_: Exception) { false }
        }
    }

    private fun queryApps(): JSONArray {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val unique = LinkedHashMap<String, android.content.pm.ResolveInfo>()
        for (item in packageManager.queryIntentActivities(intent, 0)) {
            val activity = item.activityInfo ?: continue
            val appInfo = activity.applicationInfo ?: continue
            val id = activity.packageName
            val isSystemApp =
                (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                    (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            val allowlistedMedia = id in ALLOWLISTED_MEDIA_PACKAGES
            if (id == packageName || (!allowlistedMedia && (isSystemApp || EXCLUDED_PACKAGE_PREFIXES.any(id::startsWith)))) continue
            if (unique.containsKey(id)) continue
            val name = item.loadLabel(packageManager).toString().trim()
            if (name.isBlank()) continue
            if (category(appInfo, name) !in VISIBLE_CATEGORIES) continue
            unique[id] = item
        }
        val sorted = unique.values.map { item ->
            val name = item.loadLabel(packageManager).toString()
            Triple(item, name, category(item.activityInfo.applicationInfo, name))
        }.sortedBy { it.second.lowercase(java.util.Locale.ROOT) }
        val result = JSONArray()
        for ((item, name, type) in sorted) {
            val icon = try { iconData(item.loadIcon(packageManager)) } catch (_: Exception) { "" }
            result.put(JSONObject().put("id", item.activityInfo.packageName).put("nombre", name).put("icono", icon).put("categoria", type))
        }
        return result
    }

    private fun category(info: ApplicationInfo, name: String): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            when (info.category) {
                ApplicationInfo.CATEGORY_GAME -> return "juegos"
                ApplicationInfo.CATEGORY_AUDIO -> return "musica"
                ApplicationInfo.CATEGORY_VIDEO -> return "entretenimiento"
            }
        }
        val value = (info.packageName + " " + name).lowercase(java.util.Locale.ROOT)
        if (listOf("spotify", "youtube music", "youtubemusic", "deezer", "tidal", "soundcloud", "music").any(value::contains)) return "musica"
        if (listOf("netflix", "prime video", "primevideo", "disney", "max", "hbo", "hulu", "crunchyroll", "twitch", "youtube").any(value::contains)) return "entretenimiento"
        if (listOf("minecraft", "roblox", "genshin", "call of duty", "pubg", "brawl stars", "clash of", "fortnite", "asphalt").any(value::contains)) return "juegos"
        return "otras"
    }

    private fun iconData(drawable: android.graphics.drawable.Drawable): String {
        val size = 256
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val old = Rect(drawable.bounds)
        try {
            drawable.setBounds(0, 0, size, size)
            drawable.draw(Canvas(bitmap))
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
            return "data:image/png;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } finally { drawable.bounds = old; bitmap.recycle() }
    }

    private fun pinKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val alias = "ConsolaHub.ProfilePin.Hmac"
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
            .setDigests(KeyProperties.DIGEST_SHA256).build())
        return generator.generateKey()
    }

    private fun safeImageUri(uri: String): String = if (uri.length <= 2048 && uri.startsWith("content://")) uri else ""

    private fun defaultProfiles(): String = JSONArray().put(JSONObject()
        .put("id", "default").put("name", "Jugador 1").put("pinSalt", "").put("pinHash", "")
        .put("avatar", "").put("wallpaper", "")).toString()

    companion object {
        private val ALLOWLISTED_MEDIA_PACKAGES = setOf("com.google.android.youtube", "com.google.android.apps.youtube.music", "com.spotify.music", "com.netflix.mediaclient", "com.amazon.avod.thirdpartyclient", "com.disney.disneyplus", "com.wbd.stream", "com.hbo.hbonow")
        private const val IMAGE_REQUEST = 4052
        private const val KEY_PROFILES = "profiles_json"
        private const val KEY_ACTIVE_PROFILE = "active_profile"
        private val PACKAGE_ACTIONS = setOf(Intent.ACTION_PACKAGE_ADDED, Intent.ACTION_PACKAGE_REMOVED, Intent.ACTION_PACKAGE_CHANGED, Intent.ACTION_PACKAGE_REPLACED, Intent.ACTION_PACKAGE_FULLY_REMOVED)
        private val EXCLUDED_PACKAGE_PREFIXES = listOf(
            "com.google.android.",
            "com.android.",
            "com.motorola.",
            "com.tulauncher.consola"
        )
        private val VISIBLE_CATEGORIES = setOf("juegos", "musica", "entretenimiento")
        private val GAMEPAD_KEYS = setOf(
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y,
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2,
            KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_MODE,
            KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_BUTTON_THUMBR, KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER
        )
    }
}



