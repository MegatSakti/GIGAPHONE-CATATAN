create table if not exists public.app_state (
  user_id uuid primary key references auth.users (id),
  state jsonb not null default '{
    "accounts": [
      {"id": "cash", "name": "Cash", "openingBalance": 0},
      {"id": "seabank", "name": "SeaBank", "openingBalance": 0},
      {"id": "bri", "name": "BRI", "openingBalance": 0},
      {"id": "mandiri", "name": "Bank Mandiri", "openingBalance": 0},
      {"id": "bca", "name": "BCA", "openingBalance": 0}
    ],
    "transactions": [],
    "dailyBalances": {},
    "dashboardNote": ""
  }'::jsonb,
  updated_at timestamptz not null default now()
);

alter table public.app_state enable row level security;

revoke all on public.app_state from anon;
grant select, insert, update on public.app_state to authenticated;

do $$
begin
  if not exists (
    select 1
    from pg_policies
    where schemaname = 'public'
      and tablename = 'app_state'
      and (
        policyname = 'Users can read their own app state'
        or (
          permissive = 'PERMISSIVE'
          and cmd in ('SELECT', 'ALL')
          and (
            roles @> array['authenticated']::name[]
            or roles @> array['public']::name[]
          )
          and (
            coalesce(qual, '') ~* 'auth[.]uid[(][)].*=[^=]*user_id'
            or coalesce(qual, '') ~* 'user_id.*=[^=]*auth[.]uid[(][)]'
          )
        )
      )
  ) then
    create policy "Users can read their own app state"
    on public.app_state
    for select to authenticated
    using ((select auth.uid()) = user_id);
  end if;

  if not exists (
    select 1
    from pg_policies
    where schemaname = 'public'
      and tablename = 'app_state'
      and (
        policyname = 'Users can create their own app state'
        or (
          permissive = 'PERMISSIVE'
          and cmd in ('INSERT', 'ALL')
          and (
            roles @> array['authenticated']::name[]
            or roles @> array['public']::name[]
          )
          and (
            coalesce(with_check, '') ~* 'auth[.]uid[(][)].*=[^=]*user_id'
            or coalesce(with_check, '') ~* 'user_id.*=[^=]*auth[.]uid[(][)]'
          )
        )
      )
  ) then
    create policy "Users can create their own app state"
    on public.app_state
    for insert to authenticated
    with check ((select auth.uid()) = user_id);
  end if;

  if not exists (
    select 1
    from pg_policies
    where schemaname = 'public'
      and tablename = 'app_state'
      and (
        policyname = 'Users can update their own app state'
        or (
          permissive = 'PERMISSIVE'
          and cmd in ('UPDATE', 'ALL')
          and (
            roles @> array['authenticated']::name[]
            or roles @> array['public']::name[]
          )
          and (
            (
              coalesce(qual, '') ~* 'auth[.]uid[(][)].*=[^=]*user_id'
              or coalesce(qual, '') ~* 'user_id.*=[^=]*auth[.]uid[(][)]'
            )
            and (
              coalesce(with_check, '') ~* 'auth[.]uid[(][)].*=[^=]*user_id'
              or coalesce(with_check, '') ~* 'user_id.*=[^=]*auth[.]uid[(][)]'
            )
          )
        )
      )
  ) then
    create policy "Users can update their own app state"
    on public.app_state
    for update to authenticated
    using ((select auth.uid()) = user_id)
    with check ((select auth.uid()) = user_id);
  end if;
end
$$;
