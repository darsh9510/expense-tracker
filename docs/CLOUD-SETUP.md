# Cloud setup (v0.7)

The steps only Darsh can do, in a web browser, to switch on cloud sync and Google sign-in (spec 7.1). About 20 minutes, all free. Nothing here is typed into the code: the three values at the end go into GitHub secrets.

Keep these values private. Never paste them into a chat or a file in the repository.

---

## 1. Create the Supabase project

1. Go to [supabase.com](https://supabase.com) and sign in with GitHub.
2. **New project.** Name: `expense-tracker`. Region: **South Asia (Mumbai)**. Choose a strong database password and keep it in your password manager (the app never needs it).
3. Wait about two minutes for the project to start.

## 2. Create the cloud tables

1. In the project, open **SQL Editor** and click **New query**.
2. Open [`supabase/migrations/0001_cloud_tables.sql`](../supabase/migrations/0001_cloud_tables.sql) on GitHub, click **Copy raw file**, and paste it into the editor.
3. Click **Run**. It should say "Success. No rows returned".
4. Click **New query** again, paste [`supabase/migrations/0002_grant_access.sql`](../supabase/migrations/0002_grant_access.sql) the same way, and click **Run**. It lets the signed-in app reach the tables (newer Supabase projects don't allow it by default).
5. Paste [`supabase/migrations/0003_budget_alert_points.sql`](../supabase/migrations/0003_budget_alert_points.sql) the same way and click **Run**. It adds each budget's alert points (v1.0). If you set the cloud up before v1.0, run just this one.
6. Paste [`supabase/migrations/0004_budget_carry_over.sql`](../supabase/migrations/0004_budget_carry_over.sql) the same way and click **Run**. It adds each budget's carry-over switch (v1.4). If you set the cloud up before v1.4, run just this one.
7. Paste [`supabase/migrations/0005_partner.sql`](../supabase/migrations/0005_partner.sql) the same way and click **Run**. It adds Partner mode (v1.9): two tables, `partners` and `partner_snapshots`, and the functions that link and unlink. If you set the cloud up before v1.9, run just this one.
8. Open **Table Editor**: you should see 32 tables, each marked as protected by Row Level Security.

## 3. Create the Google sign-in IDs

1. Go to [console.cloud.google.com](https://console.cloud.google.com) and sign in with the Google account you will use in the app.
2. Create a project called `expense-tracker`.
3. Open **Google Auth Platform** (search for it at the top). Click **Get started** and fill in:
   - App name `Expense Tracker`, your email as support email.
   - Audience: **External**.
   - Contact email: yours. Accept the policy and click **Create**.
4. In **Audience**, under **Test users**, add your own Gmail address. (The app stays in "Testing", which is fine for one person.)
5. In **Clients**, click **Create client**:
   - Type **Web application**, name `Supabase`. Click **Create**.
   - Copy the **Client ID** (it ends in `.apps.googleusercontent.com`) and the **Client secret**.
6. Click **Create client** again:
   - Type **Android**, name `Expense Tracker app`.
   - Package name: `com.darsh.expensetracker`
   - SHA-1 certificate fingerprint: open the newest run in the repository's **Actions** tab. Its summary shows "Signing key SHA-1 (for Google sign-in)". Copy that value. It is public, not a secret.
   - Click **Create**. Nothing to copy from this one.

## 4. Turn on Google sign-in in Supabase

1. Back in Supabase, open **Authentication > Sign In / Providers > Google**.
2. Switch it **on**.
3. **Client IDs**: paste the Web client ID from step 3.5.
4. **Client Secret**: paste the Web client secret from step 3.5.
5. Leave **Skip nonce check** off. Click **Save**.

## 5. Add the GitHub secrets

1. In Supabase, click **Connect** (top of the project page), or open **Settings > API Keys**. Copy the **Project URL** (`https://….supabase.co`) and the **publishable key** (starts with `sb_publishable_`).
2. In GitHub, open the repository's **Settings > Secrets and variables > Actions** and add three **repository secrets**:

| Name | Value |
|---|---|
| `SUPABASE_URL` | The Project URL |
| `SUPABASE_PUBLISHABLE_KEY` | The publishable key |
| `GOOGLE_WEB_CLIENT_ID` | The Web client **ID** from step 3.5 (ends in `.apps.googleusercontent.com`). Not the secret that starts with `GOCSPX-`: that one goes only into Supabase. |

Then tell Claude it's done. The next build has cloud sync switched on.

---

## Good to know

- **Free plan pausing.** Supabase pauses a free project after 7 days with no use. The app syncs at least every 6 hours while your phone is on, which counts as use. If it ever pauses, open the project and click **Resume project**: nothing is lost.
- **The publishable key** is meant to be inside apps. Row Level Security is what keeps your rows private: only your Google account can read them.
- **Never share** the database password, the Web client secret, or any key starting with `sb_secret_`. The app doesn't need them.
