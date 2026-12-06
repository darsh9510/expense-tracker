// Supabase Edge Function `ai` (spec 8.1). The rules are in logic.ts; this file connects them to Supabase.
// The AI keys (GROQ_API_KEY, GEMINI_API_KEY) are Supabase secrets, copied from GitHub secrets by the build.
import { handle } from "./logic.ts";

const supabaseUrl = (Deno.env.get("SUPABASE_URL") ?? "").replace(/\/$/, "");

/** Asks Supabase Auth who owns this access token. Only a real, unexpired sign-in gets an answer. */
async function isSignedIn(authorization: string, apikey: string): Promise<boolean> {
  try {
    const res = await fetch(`${supabaseUrl}/auth/v1/user`, {
      headers: { Authorization: authorization, apikey: apikey || (Deno.env.get("SUPABASE_ANON_KEY") ?? "") },
    });
    if (!res.ok) return false;
    const user = await res.json().catch(() => null);
    return typeof user?.id === "string" && user.id !== "";
  } catch {
    return false;
  }
}

Deno.serve((req) => handle(req, { env: (n) => Deno.env.get(n), fetch, isSignedIn }));
