package dev.getlogby.keyguardprobe

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Base64
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPublicKeyCredentialOption
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val mainScope = MainScope()
    private lateinit var output: TextView
    private val credentialProviderAction =
        "android.service.credentials.CredentialProviderService"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 20, 20, 20)
        }

        val heading = TextView(this).apply {
            text = "Keyguard Passkey Probe"
            textSize = 22f
        }
        root.addView(heading)

        val explanation = TextView(this).apply {
            text = "只读检查 Provider 服务声明，并测试 AndroidX Credential Manager 的 Passkey 获取请求。不会创建或删除 Passkey。"
            textSize = 14f
            setPadding(0, 12, 0, 16)
        }
        root.addView(explanation)

        val inventoryButton = Button(this).apply {
            text = "Refresh inventory"
            setOnClickListener { refreshInventory() }
        }
        root.addView(inventoryButton)

        val requestButton = Button(this).apply {
            text = "Request passkey (AndroidX)"
            setOnClickListener { requestPasskey() }
        }
        root.addView(requestButton)

        output = TextView(this).apply {
            textSize = 12f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextIsSelectable(true)
            setPadding(0, 16, 0, 24)
        }
        val scroll = ScrollView(this).apply {
            addView(output)
        }
        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        setContentView(root)
        refreshInventory()
    }

    override fun onDestroy() {
        mainScope.cancel()
        super.onDestroy()
    }

    private fun append(message: String) {
        output.append(message + "\n")
    }

    private fun refreshInventory() {
        output.text = ""
        append("=== Device ===")
        append("Manufacturer: ${Build.MANUFACTURER}")
        append("Model: ${Build.MODEL}")
        append("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        append("Build fingerprint: ${Build.FINGERPRINT}")
        append("Time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())}")
        append("")

        append("=== Known packages ===")
        listOf("com.artemchep.keyguard", "com.google.android.gms").forEach { packageName ->
            try {
                val info = packageManager.getPackageInfo(packageName, 0)
                append("$packageName: installed, versionName=${info.versionName}, versionCode=${info.longVersionCode}")
            } catch (e: Exception) {
                append("$packageName: not visible / not installed (${e.javaClass.simpleName})")
            }
        }
        append("")

        append("=== CredentialProviderService declarations ===")
        try {
            @Suppress("DEPRECATION")
            val services = packageManager.queryIntentServices(
                Intent(credentialProviderAction),
                PackageManager.GET_META_DATA
            )
            if (services.isEmpty()) {
                append("No matching services returned by PackageManager.")
            } else {
                services.forEach { resolveInfo ->
                    val service = resolveInfo.serviceInfo
                    append("Component: ${service.packageName}/${service.name}")
                    append("  exported=${service.exported}")
                    append("  permission=${service.permission}")
                    append("  enabled=${service.enabled}")
                }
            }
        } catch (e: Exception) {
            append("Service query failed: ${e.javaClass.name}: ${e.message}")
        }

        append("")
        append("Note: service declaration != selectable Passkey Provider.")
    }

    private fun requestPasskey() {
        append("")
        append("=== AndroidX Credential Manager request ===")
        append("Starting getCredential() for RP ID webauthn.io ...")
        append("This native app is not associated with webauthn.io via Digital Asset Links.")

        val challenge = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val challengeB64 = Base64.encodeToString(
            challenge,
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        )
        val requestJson = """
            {
              "challenge": "$challengeB64",
              "rpId": "webauthn.io",
              "allowCredentials": [],
              "userVerification": "preferred",
              "timeout": 60000
            }
        """.trimIndent()

        val request = try {
            GetCredentialRequest.Builder()
                .addCredentialOption(GetPublicKeyCredentialOption(requestJson))
                .build()
        } catch (e: Exception) {
            append("Request construction failed: ${e.javaClass.name}: ${e.message}")
            return
        }

        mainScope.launch {
            try {
                val manager = CredentialManager.create(this@MainActivity)
                val response = manager.getCredential(this@MainActivity, request)
                append("SUCCESS")
                append("Credential type: ${response.credential.type}")
                append("Credential class: ${response.credential.javaClass.name}")
                append("Credential payload intentionally not displayed.")
            } catch (e: Exception) {
                append("REQUEST FAILED")
                append("Exception: ${e.javaClass.name}")
                append("Message: ${e.message ?: "(no message)"}")
                append("Cause: ${e.cause?.javaClass?.name}: ${e.cause?.message}")
            }
        }
    }
}
