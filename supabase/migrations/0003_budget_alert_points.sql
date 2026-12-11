-- v1.0 spec 10.6: each budget chooses its own alert points, such as '50,75,100'. Empty text means no alerts.
-- Run once in Supabase's SQL Editor, like 0002. Existing budgets keep 80% and 100%.
alter table public.budgets add column alert_points text not null default '80,100';
