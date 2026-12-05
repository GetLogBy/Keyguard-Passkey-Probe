package dev.getlogby.keyguardprobe

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Base64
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

        root.addView(TextView(this).apply {
            text = "Keyguard 通行密钥诊断"
            textSize = 22f
        })

        root.addView(TextView(this).apply {
            text = "只读检查系统凭据提供方声明，并测试 AndroidX 凭据请求路径。不会创建、删除或修改任何通行密钥。"
            textSize = 14f
            setPadding(0, 12, 0, 16)
        })

        root.addView(Button(this).apply {
            text = "刷新设备信息"
            setOnClickListener { refreshInventory() }
        })

        root.addView(Button(this).apply {
            text = "测试 AndroidX 通行密钥请求"
            setOnClickListener { requestPasskey() }
        })

        output = TextView(this).apply {
            textSize = 12f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextIsSelectable(true)
            setPadding(0, 16, 0, 24)
        }
        root.addView(ScrollView(this).apply {
            addView(output)
        }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            0,
            1f
        ))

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
        append("=== 设备信息 ===")
        append("制造商：${Build.MANUFACTURER}")
        append("型号：${Build.MODEL}")
        append("Android：${Build.VERSION.RELEASE}（API ${Build.VERSION.SDK_INT}）")
        append("系统指纹：${Build.FINGERPRINT}")
        append("检查时间：${SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())}")
        append("")

        append("=== 原生凭据提供方框架 ===")
        val frameworkAvailable = Build.VERSION.SDK_INT >= 34
        append("Android 原生 CredentialManager：${if (frameworkAvailable) "系统版本提供（API 34+）" else "系统版本不提供（需要 API 34+）"}")
        try {
            val frameworkClass = Class.forName("android.credentials.CredentialManager")
            append("框架类：存在（${frameworkClass.name}）")
        } catch (_: ClassNotFoundException) {
            append("框架类：不存在")
        } catch (e: Exception) {
            append("框架类检查异常：${e.javaClass.name}: ${e.message}")
        }
        try {
            val service = getSystemService("credential")
            append("credential 系统服务：${service?.javaClass?.name ?: "未提供"}")
        } catch (e: Exception) {
            append("系统服务检查异常：${e.javaClass.name}: ${e.message}")
        }
        append("说明：AndroidX 在旧版 Android 上可通过兼容实现发起请求；这不等于系统原生 Provider 调度框架。")
        append("")

        append("=== 已安装应用 ===")
        listOf("com.artemchep.keyguard", "com.google.android.gms", "com.x8bit.bitwarden").forEach { packageName ->
            try {
                val info = packageManager.getPackageInfo(packageName, 0)
                append("$packageName：已安装，版本=${info.versionName}，versionCode=${info.longVersionCode}")
            } catch (e: Exception) {
                append("$packageName：不可见或未安装（${e.javaClass.simpleName}）")
            }
        }
        append("")

        append("=== CredentialProviderService 服务声明 ===")
        try {
            @Suppress("DEPRECATION")
            val services = packageManager.queryIntentServices(
                Intent(credentialProviderAction),
                PackageManager.GET_META_DATA
            )
            if (services.isEmpty()) {
                append("PackageManager 未返回匹配服务。")
            } else {
                services.forEach { resolveInfo ->
                    val service = resolveInfo.serviceInfo
                    append("组件：${service.packageName}/${service.name}")
                    append("  已启用：${service.enabled}")
                    append("  exported：${service.exported}")
                    append("  绑定权限：${service.permission}")
                }
            }
        } catch (e: Exception) {
            append("服务查询失败：${e.javaClass.name}: ${e.message}")
        }

        append("")
        append("=== 初步判断 ===")
        if (Build.VERSION.SDK_INT < 34) {
            append("当前系统低于 Android 14。上面的服务声明不代表这些应用能被系统选为原生 Passkey Provider。")
            append("下面的 AndroidX 测试主要反映旧系统兼容请求路径，不能单独用于验证 Keyguard Provider。")
        } else {
            append("当前系统具备 Android 14+ 原生凭据提供方框架；仍需结合系统设置和实际选择器确认 Provider 是否可用。")
        }
    }

    private fun requestPasskey() {
        append("")
        append("=== AndroidX 通行密钥请求 ===")
        append("正在请求 RP ID：webauthn.io")
        append("注意：本测试应用未通过 Digital Asset Links 与 webauthn.io 关联。")
        append("在 Android 12 上，此测试走的是 AndroidX 兼容路径，不等同于原生第三方 Provider 调度。")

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
            append("请求构造失败：${e.javaClass.name}: ${e.message}")
            return
        }

        mainScope.launch {
            try {
                val manager = CredentialManager.create(this@MainActivity)
                val response = manager.getCredential(this@MainActivity, request)
                append("请求成功")
                append("凭据类型：${response.credential.type}")
                append("凭据类：${response.credential.javaClass.name}")
                append("凭据内容未输出。")
            } catch (e: Exception) {
                append("请求未完成")
                append("异常类型：${e.javaClass.name}")
                append("异常信息：${e.message ?: "（无信息）"}")
                append("原因：${e.cause?.javaClass?.name}: ${e.cause?.message}")
                if (e is androidx.credentials.exceptions.GetCredentialCancellationException) {
                    append("结果解释：选择界面被取消；这不代表 Provider 服务启动失败。")
                }
            }
        }
    }
}
