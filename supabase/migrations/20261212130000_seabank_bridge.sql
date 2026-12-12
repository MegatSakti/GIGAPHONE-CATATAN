create table if not exists public.bridge_devices (
  id uuid primary key,
  user_id uuid not null references auth.users (id) on delete cascade,
  token_hash text not null unique,
  created_at timestamptz not null default now(),
  last_used_at timestamptz,
  revoked_at timestamptz
);

create table if not exists public.bridge_mutations (
  id uuid primary key,
  user_id uuid not null references auth.users (id) on delete cascade,
  device_id uuid not null references public.bridge_devices (id) on delete cascade,
  account_id text not null check (account_id = 'seabank'),
  amount bigint not null check (amount > 0),
  direction text not null check (direction in ('incoming', 'outgoing')),
  transaction_at timestamptz not null,
  description text not null default '' check (char_length(description) <= 160),
  needs_review boolean not null default false,
  idempotency_key text not null,
  status text not null default 'pending_input' check (status in ('pending_input', 'processed')),
  created_at timestamptz not null default now(),
  processed_at timestamptz,
  unique (user_id, idempotency_key),
  check (
    (status = 'pending_input' and processed_at is null)
    or (status = 'processed' and processed_at is not null)
  )
);

create index if not exists bridge_mutations_user_pending_idx
  on public.bridge_mutations (user_id, status, created_at desc);

alter table public.bridge_devices enable row level security;
alter table public.bridge_mutations enable row level security;

revoke all on public.bridge_devices from anon, authenticated;
revoke all on public.bridge_mutations from anon, authenticated;
grant select on public.bridge_mutations to authenticated;
grant update (status, processed_at) on public.bridge_mutations to authenticated;
grant all on public.bridge_devices, public.bridge_mutations to service_role;

do $$
begin
  if not exists (
    select 1 from pg_policies
    where schemaname = 'public'
      and tablename = 'bridge_mutations'
      and policyname = 'Users can read their own bridge mutations'
  ) then
    create policy "Users can read their own bridge mutations"
      on public.bridge_mutations
      for select to authenticated
      using ((select auth.uid()) = user_id);
  end if;

  if not exists (
    select 1 from pg_policies
    where schemaname = 'public'
      and tablename = 'bridge_mutations'
      and policyname = 'Users can process their own bridge mutations'
  ) then
    create policy "Users can process their own bridge mutations"
      on public.bridge_mutations
      for update to authenticated
      using ((select auth.uid()) = user_id and status = 'pending_input')
      with check ((select auth.uid()) = user_id and status = 'processed');
  end if;
end
$$;
