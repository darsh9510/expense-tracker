-- Lets signed-in users reach the sync tables through Supabase's Data API.
-- Newer Supabase projects no longer grant this by default, so without it every upload
-- fails with "permission denied for table" (code 42501).
-- Row Level Security (0001) still limits each person to their own rows.
grant usage on schema public to authenticated;
grant select, insert, update, delete on all tables in schema public to authenticated;
alter default privileges in schema public grant select, insert, update, delete on tables to authenticated;
