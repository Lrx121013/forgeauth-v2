# 推送清单 · forgeauth-v2 → GitHub（用户自行执行）

本地仓已就绪：`/root/workspace/forgeauth-v2`（分支 master，11 个里程碑提交）。

## 1. 建仓 + 推送
GitHub 网页新建 **public** 空仓 `Lrx121013/forgeauth-v2`（不要勾选自动 README/license），然后：
```bash
cd /root/workspace/forgeauth-v2
git branch -M main
git remote add origin https://github.com/Lrx121013/forgeauth-v2.git
git push -u origin main
git tag v2.0.0 && git push origin v2.0.0     # tag 触发 Release 附 APK
```

## 2. Secrets（Settings → Secrets and variables → Actions，8 项）
| 名称 | 值来源 |
|---|---|
| KEYSTORE_BASE64 | keystore 文件 base64（本机 `/root/.forgeauth-keys/forgeauth-release.keystore`，口令同目录 `keystore.pass`；私钥未入任何仓库/日志） |
| KEY_ALIAS | `forgeauth` |
| KEYSTORE_PASSWORD | `keystore.pass` 内容 |
| SUPABASE_URL | `https://qlvulemjogplsipihuxz.supabase.co` |
| SUPABASE_ANON_KEY | `sb_publishable_MASGVfYyyGMa0rEBi1G1pg_Zy5BeJjM` |
⚠️ 不要创建 KEY_PASSWORD（PKCS12 强制 store=key 同口令，workflow 已用 KEYSTORE_PASSWORD 兜底）。
⚠️ service_role 级密钥与账号 PAT 一律不进 CI（§13-10）。

## 3. SQL Editor 跑一次 GRANT（本会话唯一无法代跑的修复，MCP 只读事务限制）
把 `supabase/schema.sql` 末尾 3 行 grant + 1 行 revoke 粘进 Dashboard → SQL Editor 执行；
或用有写权限的 PAT 走 Management API `/database/query`。
验证：`curl -X POST .../rest/v1/feedbacks -H "apikey: <publishable>" -H "Content-Type: application/json" \
  -d '[{"content":"probe","category":"other"}]'` 返回 201 即通。

## 4. 推送后
Actions run 全绿 → artifact `ForgeAuth-release`；tag v2.0.0 → Release 附签名 APK。
装到手机后告诉我，我按 acceptance.md 行组 4/5 用手机操控逐项点验。
