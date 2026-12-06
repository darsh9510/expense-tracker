# AI setup (v0.8)

The steps only Darsh can do, in a web browser, to switch on the AI review and chat (spec 8.1). About 10 minutes, all free. Nothing here is typed into the code: the three values go into GitHub secrets, and GitHub copies the AI keys into Supabase by itself.

Cloud setup (`docs/CLOUD-SETUP.md`) must be done first: the AI only answers when you're signed in with Google.

Keep these values private. Never paste them into a chat or a file in the repository.

---

## 1. Groq key (the first AI)

1. Go to [console.groq.com](https://console.groq.com) and sign in (Google is fine).
2. Open **API Keys** and click **Create API Key**. Name it `expense-tracker`.
3. Copy the key (it starts with `gsk_`). It is shown only once.

## 2. Gemini key (the backup AI)

1. Go to [aistudio.google.com](https://aistudio.google.com) and sign in with your Google account.
2. Click **Get API key**, then **Create API key**. Pick any project (or let it make one).
3. Copy the key.

## 3. Supabase access token (lets GitHub put the AI function into Supabase)

1. In [supabase.com](https://supabase.com), open your account menu (top right) and choose **Access Tokens**.
2. Click **Generate new token**, name it `github-deploy`.
3. Expiry: **Never** is fine.
4. Permissions: **Edge Functions** and **Edge function secrets** set to full access (read and write); everything else **No access**. If you can choose projects, pick only `expense-tracker`.
5. Copy the token (it starts with `sbp_`).

## 4. Add the GitHub secrets

In GitHub, open the repository's **Settings > Secrets and variables > Actions** and add three **repository secrets**:

| Name | Value |
|---|---|
| `GROQ_API_KEY` | The Groq key from step 1 |
| `GEMINI_API_KEY` | The Gemini key from step 2 |
| `SUPABASE_ACCESS_TOKEN` | The token from step 3 |

Then tell Claude it's done. The next build puts the AI function into Supabase.

---

## Good to know

- **Which AI answers.** Groq answers first; Gemini only when Groq fails or is over its free limit (D-26). Each answer in the app says which one wrote it.
- **Privacy.** The AI gets only totals, never notes or single entries, and people appear as "Person 1", "Person 2" (spec 8.2). Groq keeps nothing by default. On Gemini's free plan, Google may use what is sent to improve its products and people at Google may read it, which is why it is only the backup.
- **Changing the order or the models** needs no new app. In Supabase open **Edge Functions > Secrets** and add `AI_ORDER` (for example `gemini,groq`), `GROQ_MODEL` or `GEMINI_MODEL`.
- **Free limits.** Groq allows about 1,000 requests a day; Gemini's are shown in Google AI Studio under **Rate limits**. One person uses far less.
- **Two copies of the function.** The daily app uses `ai`, which GitHub updates when a change is merged. Test APKs use `ai-test`, updated by every pull request, so a change can be tried before it reaches your daily app.
- **To stop the AI** at any time, delete a key in Supabase's **Edge Functions > Secrets**, or the GitHub secret, or revoke the key on Groq's or Google's site.
