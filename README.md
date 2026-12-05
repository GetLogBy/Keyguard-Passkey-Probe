# Keyguard 通行密钥诊断工具

用于调查 Android 系统凭据提供方（Credential Provider）发现情况，以及 AndroidX Credential Manager 的通行密钥请求路径。

## 检查内容

- Android 版本、API 级别和系统指纹。
- Android 原生 CredentialManager 框架类及系统服务是否存在。
- Keyguard、Google Play 服务、Bitwarden 的安装版本。
- 声明了 `android.service.credentials.CredentialProviderService` 的服务及其启用状态、绑定权限。
- AndroidX 通行密钥请求的结果和异常类型。

## 重要说明

- PackageManager 能查到服务声明，只能证明服务已声明且对探针可见，**不能证明 Android 系统会把它列为可选 Passkey Provider**。
- Android 14（API 34）引入系统原生 Credential Manager / Credential Provider 框架。Android 12 上的 AndroidX 请求走旧系统兼容路径，不等于原生第三方 Provider 调度。
- Keyguard 的系统级 Passkey Provider 功能要求 Android 14+，参见：[Keyguard 官方文档](https://keyguard.dev/docs/passkey-provider/)。
- 原生应用请求 `webauthn.io` 等 RP ID 时，需要满足该 RP 的 Digital Asset Links 关联。本探针没有与该网站关联，因此请求可能在 Provider 选择或凭据操作阶段失败。
- 本工具不会创建、删除或修改任何通行密钥，也不会读取保险库数据或私钥。

## 构建

GitHub Actions 会在推送到 main 分支后自动构建 Debug APK，并将 APK 作为构建产物上传。

## 测试

1. 安装 APK。
2. 点击「刷新设备信息」，复制完整诊断输出。
3. 只有需要验证 AndroidX 兼容请求路径时，才点击「测试 AndroidX 通行密钥请求」。
4. 如果出现选择界面，记录实际显示的提供方；取消界面也会记录为取消异常。

在 Android 12 上，不要把 AndroidX 选择界面出现与否当作 Keyguard 原生 Passkey Provider 是否受支持的判断依据。
