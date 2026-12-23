-- Expense tracker: Partner mode (specs 19.1 to 19.3, D-90, D-91). Run once in Supabase's SQL editor, before installing v1.9.
--
-- These two tables live only in the cloud (CloudTables.CLOUD_ONLY_TABLES). They never come down to the phone's own tables.
-- * partners: one row per invite. A link is a row with partner_id filled in and ended_at empty.
--   Changed only through the three functions below, so nobody can link themselves to someone else.
-- * partner_snapshots: the shared copy each person's phone writes after a sync (spec 19.2), one row per person.
--   Only you can write yours; only your linked partner (and you) can read it.
-- Nothing here makes any other table readable by anyone else.

create table public.partners (
  id uuid primary key default gen_random_uuid(),
  owner_id uuid not null default auth.uid(),
  owner_name text not null,
  code text not null,
  code_expires_at bigint not null,
  partner_id uuid,
  partner_name text,
  linked_at bigint,
  ended_at bigint
);
create index partners_owner on public.partners (owner_id);
create index partners_partner on public.partners (partner_id);
create index partners_code on public.partners (code);
alter table public.partners enable row level security;
create policy partners_mine on public.partners for select to authenticated
  using (owner_id = (select auth.uid()) or partner_id = (select auth.uid()));

create table public.partner_snapshots (
  owner_id uuid primary key default auth.uid(),
  body text not null,
  updated_at bigint not null
);
alter table public.partner_snapshots enable row level security;
create policy partner_snapshots_write_own on public.partner_snapshots for all to authenticated
  using (owner_id = (select auth.uid())) with check (owner_id = (select auth.uid()));
create policy partner_snapshots_partner_reads on public.partner_snapshots for select to authenticated
  using (exists (
    select 1 from public.partners p
    where p.partner_id is not null and p.ended_at is null
      and ((p.owner_id = partner_snapshots.owner_id and p.partner_id = (select auth.uid()))
        or (p.partner_id = partner_snapshots.owner_id and p.owner_id = (select auth.uid())))
  ));

create or replace function public.partner_now() returns bigint
language sql stable as $$ select (extract(epoch from clock_timestamp()) * 1000)::bigint $$;

-- Whether this account is linked right now, either way round.
create or replace function public.partner_is_linked(who uuid) returns boolean
language sql stable security definer set search_path = public as $$
  select exists (select 1 from public.partners p
    where p.partner_id is not null and p.ended_at is null and (p.owner_id = who or p.partner_id = who))
$$;

-- A new 6-letter invite code, good for 24 hours. An unused earlier code of yours is replaced.
create or replace function public.create_partner_code(my_name text) returns text
language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  letters text := 'ABCDEFGHJKMNPQRSTUVWXYZ23456789';
  new_code text;
begin
  if me is null then raise exception 'signed out'; end if;
  if public.partner_is_linked(me) then raise exception 'already linked'; end if;
  delete from public.partners where owner_id = me and partner_id is null;
  loop
    new_code := '';
    for i in 1..6 loop
      new_code := new_code || substr(letters, 1 + floor(random() * length(letters))::int, 1);
    end loop;
    exit when not exists (select 1 from public.partners where code = new_code and partner_id is null);
  end loop;
  insert into public.partners (owner_id, owner_name, code, code_expires_at)
    values (me, left(coalesce(nullif(trim(my_name), ''), 'Your partner'), 40), new_code, public.partner_now() + 86400000);
  return new_code;
end;
$$;

-- Links you with the person who made the code. Returns their name. The errors are the ones the app explains.
create or replace function public.link_partner(the_code text, my_name text) returns text
language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  invite public.partners%rowtype;
begin
  if me is null then raise exception 'signed out'; end if;
  select * into invite from public.partners
    where code = upper(trim(the_code)) and partner_id is null and code_expires_at > public.partner_now()
    order by code_expires_at desc limit 1;
  if not found then raise exception 'bad code'; end if;
  if invite.owner_id = me then raise exception 'own code'; end if;
  if public.partner_is_linked(me) or public.partner_is_linked(invite.owner_id) then raise exception 'already linked'; end if;
  update public.partners
    set partner_id = me, partner_name = left(coalesce(nullif(trim(my_name), ''), 'Your partner'), 40), linked_at = public.partner_now()
    where id = invite.id;
  delete from public.partners where owner_id = me and partner_id is null;
  return invite.owner_name;
end;
$$;

-- Stop sharing (either person): the link ends for both and both shared copies are deleted.
create or replace function public.end_partner() returns void
language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  link public.partners%rowtype;
begin
  if me is null then raise exception 'signed out'; end if;
  for link in select * from public.partners
    where partner_id is not null and ended_at is null and (owner_id = me or partner_id = me) loop
    update public.partners set ended_at = public.partner_now() where id = link.id;
    delete from public.partner_snapshots where owner_id in (link.owner_id, link.partner_id);
  end loop;
end;
$$;

revoke all on function public.create_partner_code(text) from public;
revoke all on function public.link_partner(text, text) from public;
revoke all on function public.end_partner() from public;
grant execute on function public.create_partner_code(text) to authenticated;
grant execute on function public.link_partner(text, text) to authenticated;
grant execute on function public.end_partner() to authenticated;
grant select on public.partners to authenticated;
grant select, insert, update, delete on public.partner_snapshots to authenticated;
