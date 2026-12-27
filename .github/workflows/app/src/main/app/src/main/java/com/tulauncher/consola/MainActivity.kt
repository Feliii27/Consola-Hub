package com.tulauncher.consola

import android.app.Activity
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.JavascriptInterface
import android.content.Intent
import android.content.pm.PackageManager
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {

    private lateinit var webView: WebView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.decorView.systemUiVisibility = (
            4 or 1024 or 4096 or 512
        )

        webView = WebView(this)

        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.webViewClient = WebViewClient()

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

            val intent = Intent(Intent.ACTION_MAIN, null)
            intent.addCategory(Intent.CATEGORY_LAUNCHER)

            val aplicaciones = packageManager.queryIntentActivities(
                intent,
                PackageManager.MATCH_ALL
            )

            for (app in aplicaciones) {
                val info = app.activityInfo
                if (info.packageName == packageName) continue

                val objeto = JSONObject()
                objeto.put("id", info.packageName)
                objeto.put("nombre", app.loadLabel(packageManager).toString())
                objeto.put("icono", "")

                lista.put(objeto)
            }

            return lista.toString()
        }

        @JavascriptInterface
        fun abrirJuego(id: String) {
            val intent = packageManager.getLaunchIntentForPackage(id)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
            }
        }
    }
}
