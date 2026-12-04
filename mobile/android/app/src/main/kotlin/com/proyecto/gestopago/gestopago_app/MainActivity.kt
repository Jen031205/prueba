package com.proyecto.gestopago.gestopago_app

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.view.WindowInsets
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import io.flutter.embedding.android.FlutterActivity
import java.io.File

class MainActivity : FlutterActivity() {
    private var webView: WebView? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val wv = WebView(this)
        webView = wv

        val settings = wv.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.allowFileAccess = true
        settings.allowContentAccess = true
        @Suppress("DEPRECATION")
        settings.allowFileAccessFromFileURLs = true
        @Suppress("DEPRECATION")
        settings.allowUniversalAccessFromFileURLs = true
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.setSupportMultipleWindows(false)

        wv.addJavascriptInterface(AndroidJsBridge(), "AndroidBridge")
        wv.webChromeClient = WebChromeClient()

        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return false
                return handleCustomUrl(url)
            }

            @Deprecated("Deprecated in Java")
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                if (url == null) return false
                return handleCustomUrl(url)
            }
        }

        // Ajustar el área visible del WebView cuando aparece el teclado virtual (Android 10-15+)
        @Suppress("DEPRECATION")
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        wv.fitsSystemWindows = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            wv.setOnApplyWindowInsetsListener { view, insets ->
                val sysBars = insets.getInsets(WindowInsets.Type.systemBars())
                val ime = insets.getInsets(WindowInsets.Type.ime())
                val bottom = maxOf(sysBars.bottom, ime.bottom)
                view.setPadding(sysBars.left, sysBars.top, sysBars.right, bottom)
                WindowInsets.CONSUMED
            }
        }

        // Cargar la App Original completa empaquetada dentro del APK (con diseño morado/rosa original)
        wv.loadUrl("file:///android_asset/webapp/index.html")
        setContentView(wv)
    }

    private fun handleCustomUrl(url: String): Boolean {
        if (url.startsWith("file://")) return false
        val lower = url.lowercase()

        // Enlaces de WhatsApp, mailto:, Gmail compose, Outlook compose -> abrir en la app o navegador externo
        if (lower.startsWith("mailto:") ||
            lower.startsWith("whatsapp:") ||
            lower.contains("wa.me/") ||
            lower.contains("api.whatsapp.com") ||
            lower.contains("mail.google.com") ||
            lower.contains("outlook.live.com")
        ) {
            try {
                if (lower.contains("wa.me/")) {
                    val uri = Uri.parse(url)
                    val text = uri.getQueryParameter("text") ?: ""
                    openWhatsApp(text)
                    return true
                }
                if (lower.startsWith("mailto:") || lower.contains("mail.google.com") || lower.contains("outlook.live.com")) {
                    val uri = Uri.parse(url)
                    val subject = uri.getQueryParameter("su") ?: uri.getQueryParameter("subject") ?: "Comprobante GestoPago"
                    val body = uri.getQueryParameter("body") ?: ""
                    if (body.isNotEmpty() || lower.startsWith("mailto:")) {
                        openEmailChooser(subject, body)
                        return true
                    }
                }
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                startActivity(intent)
            } catch (_: Exception) {
            }
            return true
        }
        return false
    }

    private fun openWhatsApp(text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            setPackage("com.whatsapp")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=" + Uri.encode(text))))
            } catch (_: Exception) {
                sharePlainText(text, "Comprobante GestoPago")
            }
        }
    }

    private fun openEmailChooser(subject: String, text: String) {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        try {
            startActivity(Intent.createChooser(intent, "Enviar comprobante por correo"))
        } catch (_: Exception) {
            sharePlainText(text, subject)
        }
    }

    private fun sharePlainText(text: String, subject: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, "Compartir comprobante"))
    }

    private fun savePdfBytes(bytes: ByteArray, fileName: String): Uri? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
                contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                uri
            } else {
                val dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir
                val file = File(dir, fileName)
                file.writeBytes(bytes)
                Uri.fromFile(file)
            }
        } catch (_: Exception) {
            null
        }
    }

    inner class AndroidJsBridge {
        @JavascriptInterface
        fun savePdfBase64(base64: String, fileName: String) {
            runOnUiThread {
                try {
                    val bytes = Base64.decode(base64, Base64.DEFAULT)
                    val uri = savePdfBytes(bytes, fileName)
                    Toast.makeText(this@MainActivity, "PDF guardado en Descargas: $fileName", Toast.LENGTH_LONG).show()
                    if (uri != null && uri.scheme == "content") {
                        try {
                            val openIntent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, "application/pdf")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            startActivity(openIntent)
                        } catch (_: Exception) {
                        }
                    }
                } catch (e: Exception) {
                    Toast.makeText(this@MainActivity, "Error al guardar PDF: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }

        @JavascriptInterface
        fun shareText(text: String, subject: String) {
            runOnUiThread {
                sharePlainText(text, subject)
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val wv = webView
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            super.onBackPressed()
        }
    }
}
