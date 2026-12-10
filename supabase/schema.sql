-- GigWake Supabase Schema + Strict RLS + RPC Functions
-- Run this entire script once in Supabase Dashboard -> SQL Editor.

-- 1. App Config Table (Managed from Admin Dashboard; no APK rebuild needed)
create table if not exists public.app_config (
    id int primary key default 1 check (id = 1),
    price_label text not null default 'Rs. 1,500',
    trial_alarms_limit int not null default 2,
    easypaisa_number text not null default '0300-0000000',
    jazzcash_number text not null default '0300-0000000',
    account_title text not null default 'Hamza',
    paywall_enabled boolean not null default true,
    updated_at timestamptz not null default now()
);

insert into public.app_config (id)
values (1)
on conflict (id) do nothing;

-- 2. Devices Table (Tracks trial, pending proof, approved, or rejected)
create table if not exists public.devices (
    device_code text primary key,
    status text not null default 'trial' check (status in ('trial', 'pending', 'approved', 'rejected')),
    trial_alarms_used int not null default 0,
    payment_method text,
    sender_number text,
    proof_url text,
    reject_reason text,
    submitted_at timestamptz,
    approved_at timestamptz,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- Enable RLS on both tables
alter table public.app_config enable row level security;
alter table public.devices enable row level security;

-- Lock direct table access for anon (all app writes/reads go through safe RPCs below)
drop policy if exists "Allow anon read config" on public.app_config;
create policy "Allow anon read config"
on public.app_config
for select
to anon, authenticated
using (true);

-- 3. RPC: Register or fetch current device state + app config
create or replace function public.get_or_register_device(p_device_code text)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
    v_device public.devices%rowtype;
    v_config public.app_config%rowtype;
begin
    insert into public.devices (device_code)
    values (upper(trim(p_device_code)))
    on conflict (device_code) do nothing;

    select * into v_device
    from public.devices
    where device_code = upper(trim(p_device_code));

    select * into v_config
    from public.app_config
    where id = 1;

    return jsonb_build_object(
        'device_code', v_device.device_code,
        'status', v_device.status,
        'trial_alarms_used', v_device.trial_alarms_used,
        'reject_reason', coalesce(v_device.reject_reason, ''),
        'price_label', v_config.price_label,
        'trial_alarms_limit', v_config.trial_alarms_limit,
        'easypaisa_number', v_config.easypaisa_number,
        'jazzcash_number', v_config.jazzcash_number,
        'account_title', v_config.account_title,
        'paywall_enabled', v_config.paywall_enabled
    );
end;
$$;

-- 4. RPC: Increment trial alarm count (cannot bypass approved/rejected states)
create or replace function public.consume_trial_alarm(p_device_code text)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
    v_device public.devices%rowtype;
begin
    update public.devices
    set trial_alarms_used = trial_alarms_used + 1,
        updated_at = now()
    where device_code = upper(trim(p_device_code))
      and status = 'trial'
    returning * into v_device;

    if not found then
        select * into v_device
        from public.devices
        where device_code = upper(trim(p_device_code));
    end if;

    return jsonb_build_object(
        'status', coalesce(v_device.status, 'trial'),
        'trial_alarms_used', coalesce(v_device.trial_alarms_used, 0)
    );
end;
$$;

-- 5. RPC: Submit payment proof (sets status to pending, never approved)
create or replace function public.submit_payment_proof(
    p_device_code text,
    p_payment_method text,
    p_sender_number text,
    p_proof_url text
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
    v_device public.devices%rowtype;
begin
    insert into public.devices (
        device_code,
        status,
        payment_method,
        sender_number,
        proof_url,
        reject_reason,
        submitted_at,
        updated_at
    )
    values (
        upper(trim(p_device_code)),
        'pending',
        trim(p_payment_method),
        trim(p_sender_number),
        trim(p_proof_url),
        null,
        now(),
        now()
    )
    on conflict (device_code) do update
    set status = case when public.devices.status = 'approved' then 'approved' else 'pending' end,
        payment_method = excluded.payment_method,
        sender_number = excluded.sender_number,
        proof_url = excluded.proof_url,
        reject_reason = null,
        submitted_at = now(),
        updated_at = now()
    returning * into v_device;

    return jsonb_build_object(
        'device_code', v_device.device_code,
        'status', v_device.status
    );
end;
$$;

grant execute on function public.get_or_register_device(text) to anon, authenticated;
grant execute on function public.consume_trial_alarm(text) to anon, authenticated;
grant execute on function public.submit_payment_proof(text, text, text, text) to anon, authenticated;

-- 6. Storage Bucket for Payment Screenshots
insert into storage.buckets (id, name, public)
values ('payment-proofs', 'payment-proofs', true)
on conflict (id) do nothing;

drop policy if exists "Allow anon upload payment proofs" on storage.objects;
create policy "Allow anon upload payment proofs"
on storage.objects
for insert
to anon, authenticated
with check (bucket_id = 'payment-proofs');

drop policy if exists "Allow public read payment proofs" on storage.objects;
create policy "Allow public read payment proofs"
on storage.objects
for select
to public
using (bucket_id = 'payment-proofs');
