-- ForgeAuth v2.0 · Supabase schema（源文档 §9.1，幂等；spec D-12：线上已等价，本脚本供全新实例复用）
-- ⚠️ 端到端红线：vaults.v1 只存本机 AES-GCM 密文的 base64，服务器零明文。

create table if not exists public.vaults (
    uid        text primary key,
    v1         text not null,
    updated_at bigint not null default 0
);

alter table public.vaults enable row level security;

drop policy if exists "own vault" on public.vaults;
create policy "own vault" on public.vaults
    as permissive for all to authenticated
    using ((auth.uid()::text) = uid)
    with check ((auth.uid()::text) = uid);
-- 无 anon 策略：匿名对 vaults 完全不可见（§9.1）

-- 表级权限（GRANT）——2026-12-05 线上核查缺失（RLS 正确但 PostgREST 在策略前先拒），补齐：
grant usage on schema public to anon, authenticated;
grant select, insert, update, delete on public.vaults to authenticated;   -- RLS own vault 仍限本人
grant insert on public.feedbacks to anon, authenticated;                  -- 仅插入，与 policy 一致

create table if not exists public.feedbacks (
    id         uuid primary key default gen_random_uuid(),
    content    text,
    category   text,
    created_at timestamptz default now()
);

alter table public.feedbacks enable row level security;

drop policy if exists "insert feedback" on public.feedbacks;
create policy "insert feedback" on public.feedbacks
    as permissive for insert to anon, authenticated
    with check (true);
-- 故意不建 select 策略：反馈仅写入，开发者经 Dashboard 查看（§9.1）
