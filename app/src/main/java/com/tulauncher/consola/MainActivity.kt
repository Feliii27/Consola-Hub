
package com.tulauncher.consola

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.Base64
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

class MainActivity : Activity() {

    private lateinit var webView: WebView

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        )

        webView = WebView(this)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.allowFileAccess = true
        webView.settings.allowContentAccess = true

        webView.webViewClient = WebViewClient()
        webView.webChromeClient = WebChromeClient()

        webView.addJavascriptInterface(
            AndroidBridge(),
            "AndroidLauncher"
        )

        setContentView(webView)
        webView.loadUrl("file:///android_asset/index.html")
    }

    inner class AndroidBridge {

        @JavascriptInterface
        fun listarJuegos(): String {
            val lista = JSONArray()

            val intent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }

            val aplicaciones = packageManager
                .queryIntentActivities(intent, 0)
                .sortedBy {
                    it.loadLabel(packageManager)
                        .toString()
                        .lowercase()
                }

            for (app in aplicaciones) {
                val info = app.activityInfo ?: continue

                if (info.packageName == packageName) continue

                val objeto = JSONObject()
                objeto.put("id", info.packageName)
                objeto.put(
                    "nombre",
                    app.loadLabel(packageManager).toString()
                )
                objeto.put(
                    "icono",
                    drawableToDataUrl(app.loadIcon(packageManager))
                )

                lista.put(objeto)
            }

            return lista.toString()
        }

        @JavascriptInterface
        fun abrirJuego(id: String) {
            runOnUiThread {
                val launchIntent =
                    packageManager.getLaunchIntentForPackage(id)

                if (launchIntent != null) {
                    launchIntent.addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK
                    )
                    startActivity(launchIntent)
                }
            }
        }
    }

    private fun drawableToDataUrl(drawable: Drawable): String {
        val width = drawable.intrinsicWidth.coerceIn(1, 256)
        val height = drawable.intrinsicHeight.coerceIn(1, 256)

        val bitmap = Bitmap.createBitmap(
            width,
            height,
            Bitmap.Config.ARGB_8888
        )

        val canvas = Canvas(bitmap)

        drawable.setBounds(0, 0, width, height)
        drawable.draw(canvas)

        val output = ByteArrayOutputStream()

        bitmap.compress(
            Bitmap.CompressFormat.PNG,
            100,
            output
        )

        bitmap.recycle()

        val encoded = Base64.encodeToString(
            output.toByteArray(),
            Base64.NO_WRAP
        )

        return "data:image/png;base64,$encoded"
    }
}
