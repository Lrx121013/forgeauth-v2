# 澄清摘要 v1 · ForgeAuth v2.0 重建 · 2026-12-04

> 版本 v1。变更记录：C-01 原型门禁豁免、C-02 minSdk→32、C-03 版本号→2.0.0/100、
> C-04 允许 CI 修版、C-05 key 走 secrets、C-06 keystore 新生成（全文见 docs/acceptance.md）。
> 配套双文档：docs/spec.md（开发唯一输入）、docs/acceptance.md（S-09 填写即验收对照表）。

## §1 目标与范围

- 做什么：按《ForgeAuth 开发文档 v2.0》在**全新目录 + 全新 GitHub 公开仓**从零白盒重建 ForgeAuth，
  功能一致、CI 可出包；不读取旧仓 `/root/workspace/forgeauth` 任何源码。
- 不做什么：Wear OS、可分享主题包、热修复/推送 SDK、遥测埋点广告、supabase-kt、protobuf 库、
  复用旧仓代码、把密钥写进仓库或 CI 日志。
- 首版边界：源文档 §1.1 **全量交付，零裁剪**（D-16），分里程碑推 CI。

## §2 关键决策（用户确认）

- D-01 纯文档白盒重建，不复用旧仓源码（第 2 轮 Q1）
- D-02 新仓目录 `/root/workspace/forgeauth-v2`（第 2 轮 Q2）
- D-03 applicationId 保持 `com.lrxstudio.forgeauth`（第 2 轮 Q2）
- D-04 versionName = 2.0.0（第 2 轮 Q3 自定义）
- D-05 versionCode = 100（第 3 轮 Q2）
- D-06 远程仓 `Lrx121013/forgeauth-v2`，public（第 3 轮 Q1）
- D-07 keystore 由 AI 新生成，私钥+口令一次性交付并写入 GitHub Secrets（第 5 轮 Q1）
- D-08 构建矩阵严格照搬源文档 §2 钉版（第 1/3 轮）
- D-09 **minSdk = 32 / Android 12+**，compileSdk 37、targetSdk 36 不变（第 4 轮 Q2）
- D-10 CI 报错时允许 AI 选最近可用版修复，须留 C-xx（第 3 轮 Q4）
- D-11 三主题全保留（Material3 / HyperOS-Miuix / Lumen 默认）（第 4 轮 Q2）
- D-12 Supabase 沿用 ref `qlvulemjogplsipihuxz`，本次不改库（第 5 轮 Q1 + 实测核对）
- D-13 projectUrl 与 anonKey 均走 CI secrets，未配置则云模块惰性禁用（第 5 轮 Q2）
- D-14 反馈仅建表+客户端 POST，SMTP 用户自配（第 4 轮 Q4）
- D-15 真机验收：CI 出包 → 用户装 APK → AI 用 mcp__phone__* 逐项点验（第 4 轮 Q3）
- D-16 §1.1 功能零裁剪（第 5 轮 Q3）
- D-17 本机无 Android SDK，只跑 `:core:test --configure-on-demand`（第 1 轮 Q4）
- D-18 本地 git init + 提交，AI 经 REST API 建远程仓（第 2 轮 Q4）
- D-19 停止信号接受语义等价短语（第 1 轮 Q3）
- D-20 深度档 ≤15 轮预算，实际 5 轮收敛（第 1 轮 Q2）
- D-21 产物名 ForgeAuth-release；tag v2.0.0 发 Release 附 APK（第 3 轮）
- D-22 i18n 简中默认 + values-en 对齐，代码零硬编码文案（第 3 轮继承源文档）
- D-23 安全红线逐条继承源文档 §5（信封/双PIN/冷却/伪装库/FLAG_SECURE/剪贴板自毁）
- D-24 R8 关闭为最终方案（minify=false）
- D-25 里程碑顺序 core→数据层→UI→系统集成→云→双语→CI 回炉
- **D-26 UI 原型门禁由用户显式豁免**（第 4 轮 Q3），记录为 C-01

## §3 自决项（AI 决定，如不同意请指出）

A-01～A-12 全文见 docs/spec.md §3（模块拆分、ViewModel 快照流、DataStore 四实例命名、
BIP39 词表归属 core、Lumen 皮肤文件位置、FNV 种子写法、percent 编解码自实现、
建仓与 Secrets 的 API 调用方式、提交切分粒度、README/LICENSE 版式）。

## §4 假设与开放项

O-01 原型豁免后以 §7.1 数值表为视觉基准；若真机截图调性不符 → 回 S-03 问该主题 1–2 问。
O-02 新 keystore 签名 ≠ 旧版，覆盖安装需先卸载旧包。
O-03 GitHub token 具备 repo+workflow 域；403 则降级为你手动建仓。
O-04 key 走 secrets ⇒ 本地 clone 直接编译出的包云功能禁用（已确认符合预期）。
O-05 SMTP 由你在控制台配置，未配好前云注册返回错误不算缺陷。
O-06 本机无法 assembleRelease，「APK 可安装」判据只能由 CI + 真机证明。
O-07 Glance/Miuix/zxing API 面采取「严格按文档限制写 + CI 报错回炉」替代离线解 sources.jar；
     首轮 CI 报错偏多属正常（源文档 §13-13）。
O-08 「安卓12」解释为 API 32。

## §5 数据与规则

全文见 docs/spec.md §5：数据来源仅本机生成；`vault.json`(AES-GCM 密文) + `vault.key`(信封)，
tmp + ATOMIC_MOVE 原子写；领域模型照抄源文档 §3；算法与官方向量照 §4；备份格式与 detectFormat
八态照 §6；锁定/伪装/冷却规则照 §5.2；空状态与错误处理逐屏定义。

## §6 架构与集成

全文见 docs/spec.md §6：双模块 Gradle 工程（core 纯 JVM + app Compose）；依赖钉版清单；
**禁令：app 模块不得声明 org.jetbrains.kotlin.android**；Supabase 零 SDK 纯 REST；
Manifest 恰好 9 项权限 + allowBackup=false；`.github/workflows/build.yml` 七步流水线。

## §7 UI 确认状态

- 当前状态：**原型不适用（用户豁免，C-01）**；视觉基准 = 源文档 §7.1 尺寸表 + §7.2 三主题色板。
- 全部数值已在 docs/spec.md §7 逐条摘录（FAB 56、行高 64、码字 32px 等宽、圆角系数 8/14/20 …）。
- 8 屏 × 6 态矩阵必须全实现（锁屏/向导/主屏/添加/设置/回收站/统计/云服务）。

## §8 验收标准

- 判据：docs/acceptance.md 行组 1–6 共 **65 行**（A×12、B×12、C×12、D×16、E×9、F×12… 实填计数以文件为准），
  每行含来源编号与可核验取值；`❌` 不得静默改 `⚠️`（AP-23）。
- 验收人：用户逐项勾验；真机行为类（行组 4/5 部分）由 AI 用手机操控工具代验后回报截图。
- 回退路径：判据失败 → 回 S-08 修复；涉及决策变更 → 回 S-04 升摘要版本；
  视觉调性不符 → 回 S-03 补做该屏原型再确认。
