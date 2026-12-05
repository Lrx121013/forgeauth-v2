# 目标文档 v1 · ForgeAuth v2.0 重建 · 2026-12-04

> 依据：澄清摘要 v1（待用户强确认）+ 源规格《ForgeAuth · 开发文档（完整版 v2.0）》。
> 本文件是 S-08 开发的唯一输入。
> **施工模式：纯文档白盒重建** —— 不读取、不复制 `/root/workspace/forgeauth` 的任何源码，
> 旧仓降为只读参照（仅用于事后差异比对，不作为编码输入）。

## 1 目标与范围

- 做什么：按 v2.0 文档从零重建功能一致的 ForgeAuth Android 验证器，落在全新目录
  `/root/workspace/forgeauth-v2` + 全新 GitHub 公开仓 `Lrx121013/forgeauth-v2`；
  开发者署名 Lrxstudio · Lrx，MIT 许可。
- 不做什么：
  ① Wear OS、可分享主题包（文档 §1.2 排除）
  ② 热修复 SDK / 推送 SDK / 任何遥测埋点广告（文档 §1.2 排除）
  ③ supabase-kt SDK（文档 §9 要求零 SDK、纯 HttpURLConnection REST）
  ④ protobuf 库（文档 §4.7 要求手写 varint 解析）
  ⑤ 复用旧仓代码（本次 D-01 明确禁止）
  ⑥ 把任何密钥写进仓库或 CI 日志（§13-10）
- 首版边界：文档 §1.1 全量交付，**不切 MVP**（D-16），分里程碑推 CI 但不减功能。

## 2 开发决策清单（代码依据，D-01…D-25）

- D-01 全新目录重建，不参考旧仓源码（第 2 轮 Q1 选「纯文档白盒重建」）
- D-02 新仓路径 `/root/workspace/forgeauth-v2`（第 2 轮 Q2）
- D-03 applicationId / 包名保持 `com.lrxstudio.forgeauth`（第 2 轮 Q2 选项内含）
- D-04 versionName = **2.0.0**（第 2 轮 Q3 自定义值，取代文档 §14 的 1.0.0）
- D-05 versionCode = **100**（第 3 轮 Q2）
- D-06 GitHub 仓 `Lrx121013/forgeauth-v2`，**public**（第 3 轮 Q1）
- D-07 keystore 由 AI 用 keytool 新生成，PKCS#12，随机强口令；私钥+口令一次性交付用户备份，
  并写入 GitHub Secrets（第 5 轮 Q1）
- D-08 构建矩阵严格照搬文档 §2，AI 不得凭记忆改（AGP 9.5.3 / Gradle 9.6.0 / JDK 17 temurin /
  compileSdk 37 / targetSdk 36 / Kotlin 2.4.20 / Compose 1.12.0 JB 总线 / Miuix 0.9.4 /
  Glance 1.1.1 / zxing 4.3.0 / biometric 1.1.0 / datastore 1.1.1 / serialization 1.8.1 /
  coroutines 1.10.2 / junit-jupiter 5.10.2 / minify=false / shrinkResources=false）
- D-09 **minSdk = 32（Android 12+）**，取代文档 §2 的 29（第 4 轮 Q2 自定义「最低系统版本安卓12」）
- D-10 CI 报错时允许 AI 自行选最近可用版本修复依赖/插件冲突，但必须记 C-xx 并告知用户
  （第 3 轮 Q4「按现实情况来」）；compileSdk 37 属库硬约束，不得下调
- D-11 三主题全保留：Material3 / HyperOS(Miuix) / 自研 Lumen（默认），各含亮暗双模式
  （第 4 轮 Q2 选「保留 Miuix」）
- D-12 Supabase 实例沿用 ref `qlvulemjogplsipihuxz`；数据库现状已核：`vaults` + `feedbacks`
  两表存在、RLS 已开且策略符合 §9.1，**本次不改库**（第 5 轮 Q1 + 实测）
- D-13 projectUrl 与 anonKey **均走 CI secrets**，BuildConfig 默认空串；未配置时云模块整体
  惰性禁用（入口可进、按钮置灰、指向教程）（第 5 轮 Q2）
- D-14 反馈功能保留：建表已完成，App 端 POST feedbacks；SMTP 由用户在 Supabase 控制台自行配置，
  本次不做发信代码（第 4 轮 Q4）
- D-15 真机验收方式：CI 出包 → 用户安装 APK → AI 用 mcp__phone__* 操控手机逐项点验（第 4 轮 Q3）
- D-16 §1.1 功能零裁剪，全量交付（第 5 轮 Q3）
- D-17 本机环境约束：无 Android SDK，只跑 `:core:test --configure-on-demand`；APK 由 Actions 产出
  （第 1 轮 Q4）
- D-18 git 本地 init + 提交，远程建仓由 AI 经 GitHub REST API 完成（token 仅进程内使用）（第 2 轮 Q4）
- D-19 停止信号接受语义等价短语（第 1 轮 Q3）
- D-20 提问预算：深度档 ≤15 轮，实际用 5 轮即收敛（第 1 轮 Q2）
- D-21 交付产物命名与旧区隔：artifact `ForgeAuth-release`；tag 触发 `v2.0.0` 时挂 APK 发 Release
- D-22 i18n：values/ 简体中文为默认、values-en/ 英文，key 数对齐，代码零硬编码文案（文档 §7.4）
- D-23 安全红线逐条继承文档 §5：密钥信封（DEK/wKs/wMn）、双 PIN PBKDF2 600k、失败计数同步落盘、
  伪装库零露馅差异、SettingsFilter 单列过滤逻辑、FLAG_SECURE、剪贴板自毁 specialUse 前台服务
- D-24 R8 关闭（minify=false）为最终方案，keep 规则仅作防线（文档 §13-3）
- D-25 里程碑顺序：core(+测试全绿) → 数据层 → UI 三主题 → 系统集成 → 云 → 双语补齐 → CI 回炉

## 3 自决项（AI 决定，如不同意请指出）

- A-01 模块结构：`core/`（纯 Kotlin JVM）+ `app/`（Android Compose），包结构与源码布局照文档 §2.2
  逐文件命名（VaultFileStore.kt / PinLock.kt / CodeEngine.kt 等）。理由：文档已指定，非视觉技术细节。
- A-02 core 内部拆分为 Otp / Base32 / OtpUri / MigrationProto / Backup / Crypto / Mnemonic / Model /
  Contracts 九个文件。理由：§12 测试映射清晰。
- A-03 ViewModel 采用单个 ForgeViewModel + StateFlow 快照流（规避 §13-8 combine 五参上限）。
- A-04 DataStore 分三个实例：`forge_settings` / `forge_pin` / `forge_cloud_prefs`，另加 `forge_lock`
  共四个，命名互不相同以避 §13-6 同名崩溃。
- A-05 BIP39 词表作为 core 资源文件（2048 行英文 wordlist.txt），不进 app 模块。
- A-06 Lumen 皮肤手绘实现放在 `ui/theme/LumenSkin.kt`，倒计时环呼吸用 rememberInfiniteTransition。
- A-07 图标 emoji 缺省按 label 首字符 FNV-1a 哈希取值，种子写成 `2166136261L.toInt()`（§13-7）。
- A-08 percent 编解码自实现于 core/OtpUri.kt，不引 android.net.Uri，保证 core 可在 JVM 单测。
- A-09 GitHub 建仓用 REST `POST /user/repos` + Basic auth（token 只在 curl 进程参数存活期内）。
- A-10 Secrets 写入用 `PUT /repos/{o}/{r}/actions/secrets/{name}`，明文先经该仓 public_key 的
  RSA-OAEP + base64 加密后再上传。
- A-11 提交历史按里程碑分次提交（core / data / ui / integration / cloud / docs），便于回炉定位。
- A-12 README 用中文为主 + 英文摘要一段；LICENSE 为标准 MIT 全文，版权行 `Copyright (c) 2026 Lrxstudio · Lrx`。

## 4 假设与开放项（证伪即重确认）

- O-01 **UI 原型门禁已由用户豁免**（见 C-01）。假设：文档 §7.1 的尺寸数值即为视觉基准，无需 HTML 原型。
  证伪触发条件：首台真机截图后你认为某主题调性不对 → 回 S-03 只问该主题 1–2 问，出原型补丁再确认。
- O-02 签名一致性假设：新建 keystore 与旧版 1.0.3 签名不同，覆盖安装须先卸载旧包。
  证伪影响：若你要求覆盖升级，需改用旧 keystore，D-07 作废回 S-03。
- O-03 GitHub token 权限假设：推送用 token 具备 `repo` + `workflow` 域，可建仓、推码、写 secrets。
  证伪影响：403 时改为交给你手动建仓命令，D-18 降级。
- O-04 publishable key 有效性已实测（`sb_publishable_MASG…` 未禁用），但它走 secrets 后，
  **本地 clone 直接编译出的包云功能是禁用的**。假设这符合你的预期。
- O-05 Supabase Auth 邮件通道状态未知（你负责在控制台配 SMTP）。假设：未完成前云注册返回错误，
  App 侧只需给出可读错误提示，不视为缺陷。
- O-06 本机 proot 环境无法 assembleRelease，故 §15 中「APK 可安装」一项只能由 CI 结果证明。
- O-07 Glance/Miuix/zxing 的实际 API 面按 §13-5「先解 sources.jar 再写」执行；本机无 SDK，
  假设采取「严格按文档限制写 + CI 报错回炉」替代离线解包。风险：首轮 CI 报错行数偏多（§13-13 属正常）。
- O-08 「Android 12+」解释为 API 32；targetSdk 仍取文档 §2 的 36。若你要的是别的口径（如 API 33）请指出。
- O-09 **源文档 §4.3 自相矛盾**：字母表原文串逐字复制后实测为 **26 字符**，文中却称「20 字符 / `%20` 取模」。
  （Valve 官方令牌实际使用 26 字符表 + `%26`；文档的「20」是笔误。）
  本实现按 `字母表实际长度` 取模，恒 5 位输出不变。
  证伪触发条件：真机与 Steam 官方令牌对照不一致 → 回 S-03 裁决取模数（当前判定：不会发生）。

## 4.1 里程碑①实证记录（2026-12-05）

- `:core:test` **44 tests / 0 failed**，含全部 §4 官方向量、BIP39 双向量、迁移码 XOR 两态往返。
- `:app:assembleDebug` 本机 BUILD SUCCESSFUL（发现本机实有 Android SDK：`/opt/android-sdk`，
  platform android-37 在位——**spec D-17「本机只跑 core:test」的假设已被证伪并升级为可全量构建**）。
- C-07 依赖现实修正：`org.jetbrains.compose.material3:material3:1.12.0` 在 Maven Central 与全部国内镜像
  均不存在（JB 该版未发布 m3 包装层，仅到 1.12.0-alpha03），改直依 `androidx.compose.material3:material3:1.5.0`。
  runtime/foundation/ui/components-resources 四项 JB 1.12.0 坐标在阿里云 central 镜像命中，保留原钉版。
- C-08 全链路国内镜像落地（用户指令）：Gradle 分发走腾讯 gradle 镜像；依赖仓库顺序 = 阿里云 google →
  阿里云 central → 腾讯云 nexus → 官方兜底。CI 侧无需改动——GitHub Actions  runner 在海外，
  走官方仓库更快且 settings.gradle.kts 已含官方兜底（镜像前置只影响本机速度）。

## 5 数据与规则

- 数据来源：本机生成（扫码 / 手输 / 备份导入 / URI 批量 / Google 迁移码）；无任何自动网络拉取。
- 存储位置与格式：应用私有目录 `filesDir/vault.json`（AES-256-GCM 密文，iv(12)||ct||tag）
  + `filesDir/vault.key`（明文 JSON 信封 `{v, wKs, wMn?}`）；tmp 文件 + ATOMIC_MOVE 原子写。
  设置走 DataStore Preferences（键表见文档 §5.3，全部类型安全 Flow + setter）。
- 领域模型：完全按文档 §3（OtpType/OtpAlgorithm/TemplateKind/TemplateConfig/OtpAccount/VaultGroup/
  VaultData，全部 @Serializable，字段必填/默认值照抄）。
- 算法与向量：§4.1 TOTP 六组官方向量 × SHA1/SHA256/SHA512；§4.2 HOTP counter 0..9 十组；
  §4.3 Steam 字母表 20 字符 + 恒 5 位；§4.4 模板码 {code}{otp}{time}{label}{counter} 替换 + MD5 截断；
  §4.5 Base32 宽松解码（`decode("")==空数组` 对称性保留，空值校验在 OtpUri 层）；
  §4.7 迁移码 XOR "migration" 两态兼容。
- 备份格式：§6 自有加密格式 + detectFormat 八种嗅探（unknown 兜底）；导入合并按 id 或
  label 忽略大小写判重，重复保留本地、新条目 sortOrder 续排，只返回合并结果由调用方落盘。
- 权限：设备本地无账号体系；云侧 uid = auth.uid()::text，RLS 已限本人读写；服务器永不见明文/DEK。
- 锁定与伪装：真/假 PIN 各自 PBKDF2(600k, 16B salt)；verifyPin 必须 withContext(Dispatchers.Default)；
  失败计数同步落盘，5 次起冷却 30s×2ⁿ，10 次后仅重置入口；同锁屏双路由，两视图零露馅差异；
  伪装库内设置页隐藏「双PIN/回收站/助记词/重置」条目（统一走 SettingsFilter）。
- 空状态：主屏无账目 → 引导插画位 96×96 + 添加按钮；搜索无结果 → 「没有匹配的账目」；
  回收站空 → 「没有已删除的账目」；统计全零 → 「还没有使用记录」。
- 错误处理：非法 Base32 → 添加页行内红字（含字符与位置）且不提交；URI 缺 secret → 行内提示；
  导入格式 unknown → 对话框列出支持格式；云未配置 → 按钮置灰 + 指向教程；401 → refresh 一次重试。

## 6 架构与集成

- 形态：Android 双模块工程（core 纯 JVM + app Compose），CI 云端出 release APK。
- 依赖清单（钉版，见 D-08）：AGP 9.5.3、Gradle 9.6.0、JDK 17、Kotlin 2.4.20、
  org.jetbrains.compose 1.12.0、compose plugin 2.4.20、miuix-ui/preference 0.9.4、
  glance-appwidget 1.1.1、zxing-android-embedded 4.3.0、biometric 1.1.0、datastore-preferences 1.1.1、
  kotlinx-serialization-json 1.8.1、coroutines-core 1.10.2、junit-jupiter 5.10.2；仓库 google()+mavenCentral()。
- 禁令：**不声明 `org.jetbrains.kotlin.android` 插件**（AGP 9 内置，显式声明直接构建失败，§13-2）；
  core 模块可显式用 `org.jetbrains.kotlin.jvm`。
- 外部服务：Supabase（GoTrue + PostgREST，纯 REST，零 SDK）。付费与否由用户账号决定，本次不新增
  任何付费服务；不使用 Edge Functions。
- Manifest 权限恰好 9 项（文档 §10）：CAMERA / USE_BIOMETRIC / POST_NOTIFICATIONS / VIBRATE /
  FOREGROUND_SERVICE / FOREGROUND_SERVICE_SPECIAL_USE / REQUEST_INSTALL_PACKAGES / INTERNET；
  allowBackup=false + dataExtractionRules 排除全部数据；不申请存储/精确闹钟/位置。
- CI：`.github/workflows/build.yml`（workflow_dispatch + push main + tags v*）→ checkout → setup-java
  temurin17 → setup-gradle 9.6.0 → `:core:test` 全绿 → keystore 还原（缺失则 debug 兜底）→
  `:app:assembleRelease` → upload-artifact → tag 构建发 Release 附 APK。
- 本机限制：仅 `:core:test --configure-on-demand`（D-17）。

## 7 UI 锁定状态

- 状态：**原型不适用（用户豁免，C-01）**；视觉基准 = 文档 §7.1 尺寸表 + §7.2 三主题色板。
- 标注数值清单（全部落数，实现时逐条对照）：FAB 56×56；触控目标 ≥44；主屏行高 64；组头 48；
  搜索栏 48；码字 32px 等宽（ui-monospace）；issuer 14px；间距 4px 基数（内边距 12/16）；
  卡片圆角 = 令牌 8px × 皮肤系数（Material 8 / Lumen 14 / Miuix 20）；对话框圆角 16；
  字阶 12/14/16/20/24/32；倒计时环直径 20 / 线宽 2；生物按钮 44；顶栏 56；数字键 72×72；
  空状态插画位 96×96；段控件高 36（外层热区 ≥44）；Widget 单码卡 160×80dp；磁贴标题「锁定保险库」。
- 三主题色板：Material primary #6750A4 亮 / #D0BCFF 暗；HyperOS keyColor #3482FF，亮底 #FFFFFF /
  暗底 #1C1C1E，squircle 大圆角分组列表；Lumen 深炭蓝 #0C1116 底 / 卡片 #161D26，薄荷光 #34E0C8
  主强调，靛蓝辉光 #6C8CFF 次强调，呼吸动画强 1.6s / 开 3.2s / 弱 6.4s / 关。
- Miuix 接线：0.9.4 稳定构造仅 `MiuixTheme(colors = lightColorScheme()/darkColorScheme())`；
  强调色覆盖由组件层语义 token 绘制承担。
- 屏幕 × 状态矩阵：锁屏 / 向导6步 / 主屏 / 添加 / 设置 / 回收站 / 统计 / 云服务，
  每屏 6 态（默认/空/loading/错误/锁定/伪装）全实现。

## 8 验收判据 + 开发顺序

判据（每行 1 条，可勾验；详细 6 组行组见 acceptance.md）：

- [ ] `:core:test` 全绿，含 §4.1/§4.2 官方向量逐位、Steam 字母表+5 位、Base32 往返与残组矩阵、
      BIP39（12×abandon↔全零熵 + 篡改→null）、otpauth 21 参数往返、迁移码 XOR 开/关往返、
      Aegis/andOTP/2FAS fixture、AES-GCM/PBKDF2 往返、备份口令正误两路
- [ ] CI run 全绿并产出可安装 release APK（Android 12+ 真机可打开）
- [ ] 三主题 × 亮暗即时切换不重建数据层；Lumen 呼吸动效生效；§7.1 尺寸抽查 ≥10 项一致
- [ ] 双 PIN 伪装路由正确，伪装库设置页精简（缺 4 类条目）且两视图零露馅差异
- [ ] 助记词导出 → 清数据 → 恢复全链路成功；重置抹除需双确认
- [ ] TOTP 与 Aegis / Google Authenticator 同秒逐位一致（实机对照）
- [ ] Google 迁移码、Aegis、andOTP、2FAS 各成功导入 1 个真实备份
- [ ] 防截屏生效；剪贴板按时限清零；Widget 锁定态无条件打码；磁贴点击即锁
- [ ] Supabase：注册 OTP → 登录 → 上传 → 另一设备助记词恢复 → 拉取 → Dashboard 里 v1 为 base64 密文
- [ ] zh/en 全量 key 对齐、无缺失、代码零硬编码文案
- [ ] LICENSE=MIT 且 About 页/README/仓库简介三处署名 Lrxstudio · Lrx
- [ ] 隐私承诺原文出现在关于页（§1.3 三句）

开发顺序（自决，如不同意请指出）：
① 工程骨架与构建矩阵（settings/build.gradle.kts、wrapper、Manifest 骨架）→
② core 全量算法 + 测试（本机 `:core:test` 必须先绿）→
③ 数据层（AndroidKeystoreProvider / VaultFileStore / SettingsStore / PinLock / SafBackupGateway / VaultDI）→
④ UI 语义令牌与三主题 → ⑤ 八屏 + 六态 → ⑥ 系统集成（Widget/磁贴/捷径/剪贴板/CrashReporter/DLP）→
⑦ 云模块（SupabaseConfig/Http/GoTrue/SyncProvider/CloudDI + schema.sql 幂等脚本）→
⑧ 双语资源收口 → ⑨ 推 CI 按 `e:` 行号清单逐轮回炉（§13-13）。单任务 ≤1/3 天。
