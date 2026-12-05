# ForgeAuth v2.0

功能拉满的 Android 动态验证码器：**账目生成完全离线、数据端到端自持、可选 Supabase 云服务**。
署名 **Lrxstudio · Lrx** ｜ MIT License ｜ `com.lrxstudio.forgeauth` ｜ v2.0.0 (100) ｜ minSdk 32（Android 12+）

## 能力一览
- 码制：TOTP / HOTP / Steam Guard / 自定义模板（URL·文本·MD5）
- 导入：otpauth 扫码与手输、Google 迁移码（XOR 两态）、Aegis / andOTP / 2FAS / FreeOTP、URI 批量
- 导出：加密备份、明文 JSON（带警告）、otpauth URI 批量
- 安全：PIN + 生物识别、双 PIN 伪装库、逐账目锁、失败冷却、防截屏、剪贴板自毁、BIP39 助记词恢复、重置抹除
- 集成：Glance Widget、QS 磁贴「锁定保险库」、桌面捷径、otpauth VIEW + SEND 接收
- 界面：Material3 / HyperOS(Miuix) / Lumen 三主题 × 亮暗 × 6 强调色，简体中文 + English
- 云：可选 Supabase（零 SDK 纯 REST），上传内容为本机 AES-GCM 密文，服务器零明文

## 隐私承诺
核心验证完全离线；云同步/反馈为可选 Supabase 服务（默认关，见设置→云服务）。
账本上云内容为本机加密后的密文，服务器零明文。无遥测、无广告、无推送 SDK。

## 构建
```
gradle :core:test          # RFC 官方向量/BIP39/迁移码 全绿
gradle :app:assembleRelease
```
CI：GitHub Actions（`.github/workflows/build.yml`）。发布签名与 Supabase 配置经仓库 Secrets 注入：
`KEYSTORE_BASE64 / KEY_ALIAS / KEYSTORE_PASSWORD / SUPABASE_URL / SUPABASE_ANON_KEY`。
未配置云 secrets 时云模块惰性禁用。

## ForgeAuth v2.0 — EN summary
Fully offline TOTP/HOTP/Steam/template authenticator with dual-PIN decoy vault, mnemonic
recovery, three swappable themes and optional end-to-end-encrypted Supabase sync
(ciphertext only). By Lrxstudio · Lrx, MIT.
