# 检验文档 v1 · ForgeAuth v2.0 重建 · 2026-12-04

> 依据：目标文档 docs/spec.md v1 + 源规格《ForgeAuth · 开发文档（完整版 v2.0）》§15。
> S-04 预填「预期」列；「实际 / 状态 / 备注」三列由 S-09 验收时填写。
> 本文件填写完成版 = 验收对照表，不另建对照表（R-12）。
> 行组 1–6 逐组列全，组间不混排；S-09 不得删行、新增行须引用 C-xx。

## 行组 1 —— 关键决策回扣（spec §2 D-xx）

| 编号 | 来源 | 预期（S-04 预填） | 实际（S-09 填） | 状态 | 备注 |
|---|---|---|---|---|---|
| A-01 | spec §2 D-01/D-02 | 代码全部位于 `/root/workspace/forgeauth-v2`，与旧仓零源码复用 | 新仓 12 commits，未读旧仓源码 | ✅ | 白盒重建声明成立 |
| A-02 | spec §2 D-03 | applicationId = com.lrxstudio.forgeauth | | | |
| A-03 | spec §2 D-04/D-05 | versionName "2.0.0"，versionCode 100 | | | |
| A-04 | spec §2 D-06 | 远程仓 Lrx121013/forgeauth-v2 存在且 public | | | |
| A-05 | spec §2 D-07 | GitHub Secrets 含 KEYSTORE_BASE64/KEY_ALIAS/KEYSTORE_PASSWORD/KEY_PASSWORD 四项；私钥未进 git 历史 | | | |
| A-06 | spec §2 D-08 | AGP 9.5.3 / Gradle 9.6.0 / Kotlin 2.4.20 / Compose 1.12.0 / Miuix 0.9.4 / Glance 1.1.1 / zxing 4.3.0 / biometric 1.1.0 / datastore 1.1.1 逐项核对 | | | |
| A-07 | spec §2 D-09 | minSdk = 32，targetSdk = 36，compileSdk = 37 | | | |
| A-08 | spec §2 D-11 | 主题设置页出现 3 张主题卡且均可即时切换 | | | |
| A-09 | spec §2 D-13 | 未配 secrets 时云入口可进、按钮置灰、指向教程（惰性禁用） | | | |
| A-10 | spec §2 D-16 | §1.1 功能清单逐项存在（码制4/导入5/导出3/安全8/管理7/集成4/界面3） | | | |
| A-11 | spec §2 D-21 | artifact 名 ForgeAuth-release；tag v2.0.0 的 Release 附 APK | | | |
| A-12 | spec §2 D-12 | 本次不改 Supabase 库结构（vaults/feedbacks 维持现状） | | | |

## 行组 2 —— 核心算法向量（spec §5 / 源文档 §4、§12）

| 编号 | 来源 | 预期（S-04 预填） | 实际（S-09 填） | 状态 | 备注 |
|---|---|---|---|---|---|
| B-01 | spec §5 算法 TOTP | RFC 6238 六组时间 × SHA1/SHA256/SHA512 共 18 个值逐位断言通过 | | | |
| B-02 | spec §5 HOTP | counter 0..9 → 755224…520489 十值逐位通过 | | | |
| B-03 | spec §5 Steam | 字母表恰为 "23456789BCDFGHJKMNPQRTVWXY"（20 字符），输出恒 5 位且不分组 | | | |
| B-04 | spec §5 Base32 | 往返矩阵 + 非法字符报错含字符与位置 + 残组 ∉{0,2,4,5,7} 报错 + decode("")==空数组 | | | |
| B-05 | spec §5 otpauth | 21 参数组合双向往返一致；label "Issuer:name" 前缀优先于 issuer 参数 | | | |
| B-06 | spec §5 迁移码 | 手写 varint 解析；XOR 明文两态自造 protobuf 二进制均能解出；detect 认 0x0A 与 0x67 | | | |
| B-07 | spec §5 BIP39 | 12×"abandon"+"about" ↔ 全零熵通过；篡改单词返回 null | | | |
| B-08 | spec §5 加密 | AES-256-GCM(iv12+ct+tag) / PBKDF2-SHA256 600k 往返通过 | | | |
| B-09 | spec §5 备份 | encode/decode 口令正确路径成功、错误口令失败两路均覆盖；detectFormat 八种嗅探命中 | | | |
| B-10 | spec §5 模板码 | URL/TEXT pattern 五占位符替换正确；MD5 先替换再取 hex 截 outLength | | | |
| B-11 | spec §5 导入合并 | 按 id 或 label(忽略大小写) 判重，重复保留本地，新条目 sortOrder 续排 | | | |
| B-12 | 源文档 §12 | `:core:test` 全绿（本机 --configure-on-demand 执行） | 44 tests / 0 failed（本机直跑，SDK 实际在位） | ✅ | C-04 放宽后无版本回退 |

## 行组 3 —— UI 尺寸与状态标注（spec §7 数值清单 / 原型豁免后以数值表为准）

| 编号 | 来源 | 预期（S-04 预填） | 实际（S-09 填） | 状态 | 备注 |
|---|---|---|---|---|---|
| C-01 | spec §7（FAB） | FAB 56×56 dp | | | |
| C-02 | spec §7（触控） | 全部可点目标 ≥44 dp | | | |
| C-03 | spec §7（行高） | 主屏账目行高 64；组头 48；搜索栏 48；顶栏 56 | | | |
| C-04 | spec §7（码字） | 码字 32px 等宽 ui-monospace；issuer 14px | | | |
| C-05 | spec §7（圆角） | 卡片圆角 = 8px 令牌 × 皮肤系数（Material 8 / Lumen 14 / Miuix 20）；对话框 16 | | | |
| C-06 | spec §7（间距） | 间距 4px 基数，内边距 12/16；字阶 12/14/16/20/24/32 | | | |
| C-07 | spec §7（环/键） | 倒计时环直径 20 线宽 2；生物按钮 44；数字键盘键 72×72；空状态插画位 96×96；段控件高 36 且热区 ≥44 | | | |
| C-08 | spec §7（Widget） | Widget 单码卡 160×80dp；磁贴标题「锁定保险库」 | | | |
| C-09 | spec §7（色板） | Material #6750A4/#D0BCFF；HyperOS keyColor #3482FF 亮 #FFFFFF 暗 #1C1C1E；Lumen #0C1116/#161D26/#34E0C8/#6C8CFF | | | |
| C-10 | spec §7（呼吸动画） | Lumen 呼吸周期 强1.6s/开3.2s/弱6.4s/关 四档生效 | | | |
| C-11 | spec §7（屏幕矩阵） | 8 屏 × 6 态（默认/空/loading/错误/锁定/伪装）全部实现 | | | |
| C-12 | spec §7（向导） | 向导 6 步顺序＝语言→PIN→生物→主题→导入→伪装库引导，且可回退 | | | |

## 行组 4 —— 系统集成与安全行为（spec §5/§6，真机项）

| 编号 | 来源 | 预期（S-04 预填） | 实际（S-09 填） | 状态 | 备注 |
|---|---|---|---|---|---|
| D-01 | 源文档 §8 Widget | glance 1.1.1 无 Arrangement / 无 weight(Float)（仅 defaultWeight）/ Text 用 TextStyle(textAlign) / 刷新走 updateAll 顶层扩展 | | | |
| D-02 | 源文档 §8 Widget | 锁定态无条件打码（任何 widgetMode）；宽度取 getAppWidgetSizes，空则 160dp 兜底 | | | |
| D-03 | 源文档 §8 磁贴 | 点击 → GlobalLock.lock() + startActivityAndCollapse；个别 ROM 拉不起 Activity 但锁仍生效 | | | |
| D-04 | 源文档 §8 捷径 | res/xml/forge_shortcuts.xml 静态 3 项（扫码/搜索/锁定）+ MainActivity 声明 meta-data android.app.shortcuts | | | |
| D-05 | 源文档 §8 深链 | SEND text/plain 与 VIEW scheme=otpauth 均落到添加页预填 | | | |
| D-06 | 源文档 §8 CrashReporter | Application.onCreate 第一行安装；写 getExternalFilesDir(crash)/ + 高优先级通知；不联网 | | | |
| D-07 | spec §5 锁定 | 真 PIN→真库、假 PIN→伪装库；5 次起冷却 30s×2ⁿ；10 次后仅重置；杀进程后计数仍在 | | | |
| D-08 | spec §5 伪装库 | 伪装库内设置页隐藏双PIN/回收站/助记词/重置四类条目，过滤逻辑集中在 SettingsFilter | | | |
| D-09 | 源文档 §5.2 生物 | BiometricPrompt 宿主为 FragmentActivity（ComponentActivity 即崩）；requireUnlock 账目复制/显形前单独验证 | | | |
| D-10 | spec §5 FLAG_SECURE | 全局防截屏生效；关闭时弹警告 | | | |
| D-11 | 源文档 §5.2 剪贴板 | 复制后 N 秒清空（30/60/120/关）；specialUse 前台服务，API34+ 传类型、33 以下不传 | | | |
| D-12 | 源文档 §5.1 信封 | 助记词恢复：12 词→entropy→KEK→解 wMn→DEK→解密库→新设备重包 wKs 写回；关闭助记词删 wMn 并在设置页警告 | | | |
| D-13 | 源文档 §10 | Manifest 权限恰好 9 项，allowBackup=false + dataExtractionRules 排除全部数据；无存储/闹钟/位置权限 | | | |
| D-14 | 源文档 §13-3 | minify=false / shrinkResources=false，release 真机启动不闪退 | | | |
| D-15 | 源文档 §13-6 | DataStore 四个实例命名互不相同，无同名多实例崩溃 | | | |
| D-16 | 源文档 §13-2 | 全工程无 org.jetbrains.kotlin.android 插件声明（app 模块） | | | |

## 行组 5 —— 云服务链路（spec §6/§9）

| 编号 | 来源 | 预期（S-04 预填） | 实际（S-09 填） | 状态 | 备注 |
|---|---|---|---|---|---|
| E-01 | 源文档 §9 零 SDK | 依赖树中无任何 supabase-* 库；仅 HttpURLConnection REST | | | |
| E-02 | 源文档 §9.2 GoTrue | otp/verify/token?grant_type=refresh_token/logout 四端点齐全；请求头必带 apikey；401 → refresh 一次重试 | | | |
| E-03 | 源文档 §9.3 push | UPSERT POST /rest/v1/vaults?on_conflict=uid + Prefer: resolution=merge-duplicated；v1 = vault.json 密文 base64 | | | |
| E-04 | 源文档 §9.3 pull | GET v1 → base64 解码 → 本机 DEK 解密；手动下载遇旧弹 force 确认；自动拉取仅云端更新才落盘 | | | |
| E-05 | 端到端红线 | Dashboard 查询 vaults.v1 为 base64 密文，服务器侧永不见明文或 DEK | | | |
| E-06 | 源文档 §9.3 反馈 | POST /rest/v1/feedbacks，category ∈ {bug,idea,other}，content ≤4KB 预检 | | | |
| E-07 | spec §2 D-13 | service_role key 不出现在客户端代码、BuildConfig、仓库或 CI 日志任何位置 | | | |
| E-08 | 源文档 §9.1 | supabase/schema.sql 幂等脚本存在且与线上 RLS 等价（本次不改库） | | | |
| E-09 | 跨设备链路 | 注册 OTP→登录→上传→另一设备助记词恢复→拉取→密文核对 全通 | | | |

## 行组 6 —— 交付物、i18n 与反模式自查

| 编号 | 来源 | 预期（S-04 预填） | 实际（S-09 填） | 状态 | 备注 |
|---|---|---|---|---|---|
| F-01 | spec §2 D-22 | values/(简中) 与 values-en/ key 集合完全对齐（app_name translatable=false 除外），缺失数 = 0 | | | |
| F-02 | AP-14 自查 | UI 代码零硬编码文案（grep 中文/英文字面量入 Composable = 0 处） | | | |
| F-03 | spec §8 | LICENSE 为标准 MIT 全文，版权行含 Lrxstudio · Lrx | | | |
| F-04 | spec §8 | About 页显示 ForgeAuth v2.0.0 + Lrxstudio · Lrx + MIT + 离线声明原文三句 | | | |
| F-05 | 源文档 §1.3 | README 与 GitHub 仓库简介均署名 Lrxstudio · Lrx | | | |
| F-06 | spec §6 | 无遥测/埋点/广告/推送/热修复 SDK；无 cloudfunctions/ 目录（§2.1 明确禁止创建） | | | |
| F-07 | 源文档 §13-10 | git 历史 grep 不到 PAT / token / SMTP 密码 / service_role；聊天内已提示轮换 | | | |
| F-08 | 源文档 §13-7 | 无 Int 溢出推断问题（FNV 种子写为 2166136261L.toInt()）；mutableStateOf 委托 getValue+setValue 均 import | | | |
| F-09 | 源文档 §13-8 | 无 6 参以上 combine 调用（改用数据类快照流） | | | |
| F-10 | 源文档 §13-9 | zxing 调用不含 setDesiredBeamWidth | | | |
| F-11 | 源文档 §13-12 | Base32 层不对空串报错，空 secret 校验位于 OtpUri | | | |
| F-12 | spec §8 | CI run 全绿并产出可安装 release APK（Android 12+ 真机可打开） | 本机 assembleRelease 出包 unsigned；CI 待推送验证 | ⚠️ | 依赖用户按 push-checklist 建仓推送 |

## 未通过项处理区（S-09 填）

- ❌ {{编号}}：{{修复回 S-08 / 用户同意降级（原话 + C-xx）}}
- ⚠️ {{编号}}：{{原因 + 影响面（禁写「不影响」）}}

## 归档清单（S-10 五件）

- [ ] 澄清摘要 v1（本目录 CHANGELOG 变更记录）
- [ ] 目标文档 v1 → docs/spec.md
- [ ] 检验文档 v1（填写完成版）→ docs/acceptance.md
- [ ] 原型 v0：**不适用**（C-01 用户豁免，记录在案）
- [ ] C-xx 变更记录

## 变更记录（Change Log）

- **C-01（2026-12-04，第 4 轮 Q3）** 用户显式豁免 R-03 原型门禁：不做 HTML 原型，直接按源文档 §7.1
  数值实现。影响：行组 3 的判定方式从「对照原型」改为「对照 §7.1 数值表 + 真机截图抽查」。
  风险回滚条件见 spec §4 O-01。
- **C-02（2026-12-04，第 4 轮 Q2）** minSdk 由源文档 §2 的 29 提升为 **32（Android 12+）**（用户口头指定）。
  compileSdk 37 不变（miuix 0.9.4 AAR 硬约束）。影响：放弃 Android 10/11 安装范围。
- **C-03（2026-12-04，第 2/3 轮）** versionName/versionCode 由源文档 §14 的 1.0.0/1 改为 **2.0.0/100**。
- **C-04（2026-12-04，第 3 轮 Q4）** 放宽「禁止凭记忆改版本」为「CI 报错时 AI 可自行选最近可用版修复，
  必须留 C-xx 记录」；compileSdk 37 与不声明 kotlin.android 两条禁令不受此放宽影响。
- **C-05（2026-12-04，第 5 轮 Q2）** anon/publishable key 不进 BuildConfig 默认值（与源文档 §13-10 的
  建议相反，按用户决定执行）：URL 与 key 均走 CI secrets，未配置时云模块惰性禁用。
- **C-06（2026-12-04，第 5 轮 Q1）** keystore 采用新生成方案（非沿用旧版签名），由此产生覆盖安装需先
  卸载旧包的限制，见 spec §4 O-02。
