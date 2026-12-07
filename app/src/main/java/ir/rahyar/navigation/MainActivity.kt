package ir.rahyar.navigation

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import org.json.JSONObject

class MainActivity : AppCompatActivity() {
    private lateinit var web: WebView

    private val locationPermission = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            granted[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            sendCurrentLocation()
        } else {
            showLocationError()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(7, 19, 33)
        window.navigationBarColor = android.graphics.Color.rgb(7, 19, 33)

        web = WebView(this)
        web.setBackgroundColor(android.graphics.Color.rgb(8, 21, 36))
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.setGeolocationEnabled(true)
        web.addJavascriptInterface(object {
            @JavascriptInterface
            fun requestLocation() {
                runOnUiThread { askLocation() }
            }
        }, "AndroidBridge")

        web.webChromeClient = object : WebChromeClient() {
            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: android.webkit.GeolocationPermissions.Callback?
            ) {
                callback?.invoke(origin ?: "", hasLocationPermission(), false)
            }
        }
        web.webViewClient = WebViewClient()
        setContentView(web)
        web.loadUrl("file:///android_asset/index.html")
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
    }

    private fun askLocation() {
        if (hasLocationPermission()) {
            sendCurrentLocation()
        } else {
            locationPermission.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun sendCurrentLocation() {
        if (!hasLocationPermission()) return
        try {
            LocationServices.getFusedLocationProviderClient(this)
                .getCurrentLocation(
                    Priority.PRIORITY_HIGH_ACCURACY,
                    CancellationTokenSource().token
                )
                .addOnSuccessListener { location ->
                    if (location != null && ::web.isInitialized) {
                        val payload = JSONObject()
                            .put("lat", location.latitude)
                            .put("lng", location.longitude)
                        web.evaluateJavascript(
                            "window.rahyarSetLocation(" +
                                JSONObject.quote(payload.toString()) + ")",
                            null
                        )
                    } else {
                        showLocationError()
                    }
                }
                .addOnFailureListener {
                    showLocationError()
                }
        } catch (_: SecurityException) {
            showLocationError()
        }
    }

    private fun showLocationError() {
        if (::web.isInitialized) {
            web.post {
                web.evaluateJavascript(
                    "window.rahyarLocationError && window.rahyarLocationError()",
                    null
                )
            }
        }
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        if (::web.isInitialized && web.canGoBack()) {
            web.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        if (::web.isInitialized) web.destroy()
        super.onDestroy()
    }
}
