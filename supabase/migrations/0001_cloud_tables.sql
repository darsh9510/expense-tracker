-- Expense tracker: the cloud copy of the phone's tables (spec 7.1, docs/DATABASE.md section 12, D-24).
-- Made from the phone's database version 3. Run once in Supabase's SQL editor.
-- A test (CloudSchemaTest) fails the build if a phone table or column is missing here.
--
-- Rules:
-- * Same columns and values as the phone: ids and dates are text, moments are milliseconds, true/false is 0/1.
-- * user_id is the Supabase account id. The key is (user_id, id), because starter rows like cat_salary have fixed ids.
-- * server_updated_at is stamped by Supabase's clock on every write. Sync downloads by it.
-- * keep_newest(): an upload older than the cloud row (by updated_at) is ignored. Last edit wins (D-03).
-- * Row Level Security: you can only read and write rows whose user_id is your own.
-- * No foreign keys, so rows can arrive in any order. The phone checks links.

create or replace function public.keep_newest() returns trigger
language plpgsql as $$
begin
  if tg_op = 'UPDATE' and new.updated_at < old.updated_at then
    return null; -- an older edit: keep the cloud row as it is
  end if;
  new.server_updated_at := (extract(epoch from clock_timestamp()) * 1000)::bigint;
  return new;
end;
$$;

create table public.accounts (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  name text not null,
  type text not null,
  icon text not null,
  color text not null,
  opening_balance_paise bigint not null,
  opening_date text not null,
  include_in_net_worth bigint not null,
  is_archived bigint not null,
  sort_order bigint not null,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index accounts_changes on public.accounts (user_id, server_updated_at);
create trigger accounts_keep_newest before insert or update on public.accounts for each row execute function public.keep_newest();
alter table public.accounts enable row level security;
create policy accounts_own_rows on public.accounts for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.credit_cards (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  account_id text not null,
  statement_day bigint not null,
  due_day bigint not null,
  credit_limit_paise bigint,
  reminder_days_before bigint not null,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index credit_cards_changes on public.credit_cards (user_id, server_updated_at);
create trigger credit_cards_keep_newest before insert or update on public.credit_cards for each row execute function public.keep_newest();
alter table public.credit_cards enable row level security;
create policy credit_cards_own_rows on public.credit_cards for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.categories (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  name text not null,
  kind text not null,
  parent_id text,
  icon text not null,
  color text not null,
  is_archived bigint not null,
  sort_order bigint not null,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index categories_changes on public.categories (user_id, server_updated_at);
create trigger categories_keep_newest before insert or update on public.categories for each row execute function public.keep_newest();
alter table public.categories enable row level security;
create policy categories_own_rows on public.categories for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.tags (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  name text not null,
  color text,
  tax_section text,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index tags_changes on public.tags (user_id, server_updated_at);
create trigger tags_keep_newest before insert or update on public.tags for each row execute function public.keep_newest();
alter table public.tags enable row level security;
create policy tags_own_rows on public.tags for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.transactions (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  type text not null,
  amount_paise bigint not null,
  my_share_paise bigint not null,
  date text not null,
  time text,
  account_id text,
  to_account_id text,
  category_id text,
  subcategory_id text,
  note text,
  direction text,
  person_id text,
  paid_by_person_id text,
  refund_of_id text,
  recurring_rule_id text,
  subscription_id text,
  income_source_id text,
  sip_id text,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index transactions_changes on public.transactions (user_id, server_updated_at);
create trigger transactions_keep_newest before insert or update on public.transactions for each row execute function public.keep_newest();
alter table public.transactions enable row level security;
create policy transactions_own_rows on public.transactions for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.transaction_tags (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  transaction_id text not null,
  tag_id text not null,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index transaction_tags_changes on public.transaction_tags (user_id, server_updated_at);
create trigger transaction_tags_keep_newest before insert or update on public.transaction_tags for each row execute function public.keep_newest();
alter table public.transaction_tags enable row level security;
create policy transaction_tags_own_rows on public.transaction_tags for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.transaction_history (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  transaction_id text not null,
  version bigint not null,
  action text not null,
  snapshot text not null,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index transaction_history_changes on public.transaction_history (user_id, server_updated_at);
create trigger transaction_history_keep_newest before insert or update on public.transaction_history for each row execute function public.keep_newest();
alter table public.transaction_history enable row level security;
create policy transaction_history_own_rows on public.transaction_history for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.recurring_rules (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  name text not null,
  entry text not null,
  frequency text not null,
  interval bigint not null,
  day_of_month bigint,
  day_of_week bigint,
  start_date text not null,
  end_date text,
  next_date text not null,
  mode text not null,
  is_paused bigint not null,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index recurring_rules_changes on public.recurring_rules (user_id, server_updated_at);
create trigger recurring_rules_keep_newest before insert or update on public.recurring_rules for each row execute function public.keep_newest();
alter table public.recurring_rules enable row level security;
create policy recurring_rules_own_rows on public.recurring_rules for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.templates (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  name text not null,
  entry text not null,
  use_count bigint not null,
  sort_order bigint not null,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index templates_changes on public.templates (user_id, server_updated_at);
create trigger templates_keep_newest before insert or update on public.templates for each row execute function public.keep_newest();
alter table public.templates enable row level security;
create policy templates_own_rows on public.templates for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.people (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  name text not null,
  phone text,
  note text,
  is_archived bigint not null,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index people_changes on public.people (user_id, server_updated_at);
create trigger people_keep_newest before insert or update on public.people for each row execute function public.keep_newest();
alter table public.people enable row level security;
create policy people_own_rows on public.people for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.events (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  name text not null,
  start_date text,
  end_date text,
  note text,
  is_archived bigint not null,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index events_changes on public.events (user_id, server_updated_at);
create trigger events_keep_newest before insert or update on public.events for each row execute function public.keep_newest();
alter table public.events enable row level security;
create policy events_own_rows on public.events for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.splits (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  transaction_id text not null,
  method text not null,
  event_id text,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index splits_changes on public.splits (user_id, server_updated_at);
create trigger splits_keep_newest before insert or update on public.splits for each row execute function public.keep_newest();
alter table public.splits enable row level security;
create policy splits_own_rows on public.splits for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.split_shares (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  split_id text not null,
  person_id text,
  input_value bigint not null,
  share_paise bigint not null,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index split_shares_changes on public.split_shares (user_id, server_updated_at);
create trigger split_shares_keep_newest before insert or update on public.split_shares for each row execute function public.keep_newest();
alter table public.split_shares enable row level security;
create policy split_shares_own_rows on public.split_shares for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.ledger_entries (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  person_id text not null,
  amount_paise bigint not null,
  kind text not null,
  date text not null,
  transaction_id text,
  split_id text,
  event_id text,
  note text,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index ledger_entries_changes on public.ledger_entries (user_id, server_updated_at);
create trigger ledger_entries_keep_newest before insert or update on public.ledger_entries for each row execute function public.keep_newest();
alter table public.ledger_entries enable row level security;
create policy ledger_entries_own_rows on public.ledger_entries for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.subscriptions (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  name text not null,
  amount_paise bigint not null,
  billing_cycle text not null,
  next_due_date text not null,
  account_id text not null,
  category_id text,
  subcategory_id text,
  auto_create bigint not null,
  reminder_days_before bigint not null,
  is_active bigint not null,
  note text,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index subscriptions_changes on public.subscriptions (user_id, server_updated_at);
create trigger subscriptions_keep_newest before insert or update on public.subscriptions for each row execute function public.keep_newest();
alter table public.subscriptions enable row level security;
create policy subscriptions_own_rows on public.subscriptions for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.income_sources (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  name text not null,
  kind text not null,
  expected_amount_paise bigint,
  account_id text,
  category_id text not null,
  recurring_rule_id text,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index income_sources_changes on public.income_sources (user_id, server_updated_at);
create trigger income_sources_keep_newest before insert or update on public.income_sources for each row execute function public.keep_newest();
alter table public.income_sources enable row level security;
create policy income_sources_own_rows on public.income_sources for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.funds (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  amfi_code text not null,
  name text not null,
  fund_house text,
  is_elss bigint not null,
  account_id text,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index funds_changes on public.funds (user_id, server_updated_at);
create trigger funds_keep_newest before insert or update on public.funds for each row execute function public.keep_newest();
alter table public.funds enable row level security;
create policy funds_own_rows on public.funds for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.sips (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  name text not null,
  day_of_month bigint not null,
  account_id text not null,
  investment_account_id text,
  mode text not null,
  start_date text not null,
  end_date text,
  next_date text not null,
  status text not null,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index sips_changes on public.sips (user_id, server_updated_at);
create trigger sips_keep_newest before insert or update on public.sips for each row execute function public.keep_newest();
alter table public.sips enable row level security;
create policy sips_own_rows on public.sips for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.sip_versions (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  sip_id text not null,
  effective_from text not null,
  total_amount_paise bigint not null,
  note text,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index sip_versions_changes on public.sip_versions (user_id, server_updated_at);
create trigger sip_versions_keep_newest before insert or update on public.sip_versions for each row execute function public.keep_newest();
alter table public.sip_versions enable row level security;
create policy sip_versions_own_rows on public.sip_versions for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.sip_version_funds (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  sip_version_id text not null,
  fund_id text not null,
  amount_paise bigint not null,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index sip_version_funds_changes on public.sip_version_funds (user_id, server_updated_at);
create trigger sip_version_funds_keep_newest before insert or update on public.sip_version_funds for each row execute function public.keep_newest();
alter table public.sip_version_funds enable row level security;
create policy sip_version_funds_own_rows on public.sip_version_funds for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.fund_transactions (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  fund_id text not null,
  transaction_id text,
  sip_id text,
  kind text not null,
  date text not null,
  amount_paise bigint not null,
  units_x10000 bigint not null,
  nav_x10000 bigint not null,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index fund_transactions_changes on public.fund_transactions (user_id, server_updated_at);
create trigger fund_transactions_keep_newest before insert or update on public.fund_transactions for each row execute function public.keep_newest();
alter table public.fund_transactions enable row level security;
create policy fund_transactions_own_rows on public.fund_transactions for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.budgets (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  category_id text,
  amount_paise bigint not null,
  effective_from text not null,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index budgets_changes on public.budgets (user_id, server_updated_at);
create trigger budgets_keep_newest before insert or update on public.budgets for each row execute function public.keep_newest();
alter table public.budgets enable row level security;
create policy budgets_own_rows on public.budgets for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.budget_alerts (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  budget_id text not null,
  month text not null,
  level bigint not null,
  sent_at bigint not null,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index budget_alerts_changes on public.budget_alerts (user_id, server_updated_at);
create trigger budget_alerts_keep_newest before insert or update on public.budget_alerts for each row execute function public.keep_newest();
alter table public.budget_alerts enable row level security;
create policy budget_alerts_own_rows on public.budget_alerts for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.savings_goals (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  name text not null,
  target_paise bigint not null,
  target_date text,
  monthly_plan_paise bigint,
  icon text not null,
  color text not null,
  status text not null,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index savings_goals_changes on public.savings_goals (user_id, server_updated_at);
create trigger savings_goals_keep_newest before insert or update on public.savings_goals for each row execute function public.keep_newest();
alter table public.savings_goals enable row level security;
create policy savings_goals_own_rows on public.savings_goals for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.goal_contributions (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  goal_id text not null,
  amount_paise bigint not null,
  date text not null,
  note text,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index goal_contributions_changes on public.goal_contributions (user_id, server_updated_at);
create trigger goal_contributions_keep_newest before insert or update on public.goal_contributions for each row execute function public.keep_newest();
alter table public.goal_contributions enable row level security;
create policy goal_contributions_own_rows on public.goal_contributions for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.net_worth_snapshots (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  month text not null,
  cash_and_bank_paise bigint not null,
  investments_paise bigint not null,
  card_dues_paise bigint not null,
  owed_to_you_paise bigint not null,
  you_owe_paise bigint not null,
  net_worth_paise bigint not null,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index net_worth_snapshots_changes on public.net_worth_snapshots (user_id, server_updated_at);
create trigger net_worth_snapshots_keep_newest before insert or update on public.net_worth_snapshots for each row execute function public.keep_newest();
alter table public.net_worth_snapshots enable row level security;
create policy net_worth_snapshots_own_rows on public.net_worth_snapshots for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.ai_reports (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  kind text not null,
  period_start text not null,
  period_end text not null,
  content text not null,
  model text not null,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index ai_reports_changes on public.ai_reports (user_id, server_updated_at);
create trigger ai_reports_keep_newest before insert or update on public.ai_reports for each row execute function public.keep_newest();
alter table public.ai_reports enable row level security;
create policy ai_reports_own_rows on public.ai_reports for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.ai_chat_messages (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  conversation_id text not null,
  role text not null,
  content text not null,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index ai_chat_messages_changes on public.ai_chat_messages (user_id, server_updated_at);
create trigger ai_chat_messages_keep_newest before insert or update on public.ai_chat_messages for each row execute function public.keep_newest();
alter table public.ai_chat_messages enable row level security;
create policy ai_chat_messages_own_rows on public.ai_chat_messages for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.settings (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  key text not null,
  value text not null,
  scope text not null,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index settings_changes on public.settings (user_id, server_updated_at);
create trigger settings_keep_newest before insert or update on public.settings for each row execute function public.keep_newest();
alter table public.settings enable row level security;
create policy settings_own_rows on public.settings for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create table public.reminders (
  id text not null,
  user_id uuid not null default auth.uid(),
  created_at bigint not null,
  updated_at bigint not null,
  is_deleted bigint not null,
  deleted_at bigint,
  kind text not null,
  ref_id text,
  next_fire_at bigint not null,
  last_fired_at bigint,
  is_enabled bigint not null,
  server_updated_at bigint not null default 0,
  primary key (user_id, id)
);
create index reminders_changes on public.reminders (user_id, server_updated_at);
create trigger reminders_keep_newest before insert or update on public.reminders for each row execute function public.keep_newest();
alter table public.reminders enable row level security;
create policy reminders_own_rows on public.reminders for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));
