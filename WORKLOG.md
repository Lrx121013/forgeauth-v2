# WORKLOG — ForgeAuth v2.0 重建过程记录（Ralph workers）

> spec 未覆盖的业务行为决策记入「假设清单」，按假设继续推进；被证伪再回改。

## 假设清单（spec/acceptance 未逐条规定的自决点）

- W-01 第 9 项权限：spec §6 文字列 8 个权限名但要求「恰好 9 项」。补
  `ACCESS_NETWORK_STATE`（云链路上传前自检网络，避免无网时长时间挂起）。不申请受系统级保护的
  CONTROL_TILE（第三方不可得），Quick Settings 磁贴本身无需额外权限。
- W-02 Keystore 主密钥算法：源文档只说「Keystore 包裹 DEK（wKs）」。选 **AES-256-GCM 不可导出对称键**
  （StrongBox 支持、GCM iv 前置 12B 与 Crypto 格式一致），不用 RSA（用户态 GCM padding 组合不可用）。
- W-03 vault.key 信封字段：`{v:1, wKs:<b64>, wMn:<b64?>}`；wMn = Crypto AES-GCM(KEK, DEK)，
  KEK = PBKDF2(entropy-hex, "forgeauth-mnemonic-v1", 600k)（core/Mnemonic 已定）。
- W-04 无库首启：VaultFileStore.load() 返回 null（文件不存在≠错误），UI 空状态处理；首次 save 才生成
  vault.json + vault.key。DEK 在 obtainDek 缺失时新生成（旧密文场景由 UI 先走重置路径）。
- W-05 verifyPin 时序均等化：无论真假 PIN 命中与否，都各算一次 PBKDF2 再做常量时间比较，
  避免「配了假 PIN 后错误耗时变化」泄露伪装存在（§5.2 零露馅差异延伸到计时侧）。
- W-06 Aegis 加密态导入：口令 KDF 是 scrypt/AES-GCM-siv 家族，超本次范围 → 抛可读错误
  `aegis_encrypted_unsupported`，对话框提示「请先在 Aegis 里导出明文备份」。明文 entries 正常导入。
- W-07 andOTP 加密导出同样不支持（其 envelope 用 scrypt）→ 报 `andotp_encrypted_unsupported`；
  仅接受明文数组。（detectFormat 命中的是结构嗅探，与解密能力无关。）
- W-08 冷却公式 30s×2ⁿ 的 n：取 n = failCount − 5（第 5 次失败即 30s，第 6 次 60s…），封顶 2^16。
- W-09 forge_lock 的 `locked` 键：进程被杀后重启默认锁屏（安全默认）；解锁成功写 false。
- W-10 SettingsStore 读取一次性值用 first()，UI 侧一律走 Flow（类型安全 Flow + setter，spec §5）。

## 里程碑进度

- ①工程骨架 ✅（commit f2cd490）
- ②core 44/0 ✅（同 commit）
- ③数据层 —— 进行中
