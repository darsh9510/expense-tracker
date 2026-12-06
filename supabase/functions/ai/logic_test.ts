// Tests for the AI cloud function's rules (spec 8.1 checks), with fake AIs. Run by CI: deno test supabase/functions/ai
import { assertEquals } from "jsr:@std/assert@1";
import { answer, buildMessages, type Deps, handle, MAX_HISTORY, MAX_SUMMARY_CHARS, parseRequest, providers } from "./logic.ts";

type Call = { url: string; body: any };

function deps(opts: { env?: Record<string, string>; signedIn?: boolean; groq?: number | "timeout"; gemini?: number | "timeout" } = {}) {
  const env: Record<string, string> = { GROQ_API_KEY: "g", GEMINI_API_KEY: "m", ...(opts.env ?? {}) };
  const calls: Call[] = [];
  const fake = (async (input: string | URL | Request, init?: RequestInit) => {
    const url = String(input);
    calls.push({ url, body: JSON.parse(String(init?.body ?? "{}")) });
    const which = url.includes("groq.com") ? opts.groq ?? 200 : opts.gemini ?? 200;
    if (which === "timeout") throw new DOMException("aborted", "AbortError");
    if (which !== 200) return new Response("{}", { status: which });
    const body = url.includes("groq.com")
      ? { choices: [{ message: { content: "from groq" } }] }
      : { candidates: [{ content: { parts: [{ text: "from gemini" }] } }] };
    return new Response(JSON.stringify(body), { status: 200 });
  }) as typeof fetch;
  const d: Deps = { env: (n) => env[n], fetch: fake, isSignedIn: async () => opts.signedIn ?? true };
  return { d, calls };
}

const chat = { job: "chat", summary: "Spent Nov 2026: ₹10,000.00", question: "How much did I spend?", history: [] };

function request(body: unknown, auth = "Bearer token") {
  return new Request("https://x.supabase.co/functions/v1/ai", {
    method: "POST",
    headers: { Authorization: auth, apikey: "sb_publishable_x", "Content-Type": "application/json" },
    body: JSON.stringify(body),
  });
}

Deno.test("a call without a sign-in is refused and no AI is called", async () => {
  const { d, calls } = deps({ signedIn: false });
  const res = await handle(request(chat), d);
  assertEquals(res.status, 401);
  assertEquals((await res.json()).error, "not_signed_in");
  assertEquals(calls.length, 0);
});

Deno.test("a call with no Authorization header is refused", async () => {
  const { d, calls } = deps();
  const res = await handle(request(chat, ""), d);
  assertEquals(res.status, 401);
  assertEquals(calls.length, 0);
});

Deno.test("Groq answers first by default and the answer names it", async () => {
  const { d, calls } = deps();
  const res = await handle(request(chat), d);
  assertEquals(res.status, 200);
  const body = await res.json();
  assertEquals(body.text, "from groq");
  assertEquals(body.model, "Groq (openai/gpt-oss-120b)");
  assertEquals(calls.length, 1);
});

Deno.test("when Groq is over its limit, Gemini answers", async () => {
  const { d, calls } = deps({ groq: 429 });
  const body = await (await handle(request(chat), d)).json();
  assertEquals(body.text, "from gemini");
  assertEquals(body.model, "Gemini (gemini-3.8-flash)");
  assertEquals(calls.length, 2);
});

Deno.test("when Groq fails or is too slow, Gemini answers", async () => {
  for (const groq of [500, "timeout"] as const) {
    const { d } = deps({ groq });
    assertEquals((await (await handle(request(chat), d)).json()).text, "from gemini");
  }
});

Deno.test("without a Groq key, Gemini answers", async () => {
  const { d, calls } = deps({ env: { GROQ_API_KEY: "" } });
  assertEquals((await (await handle(request(chat), d)).json()).text, "from gemini");
  assertEquals(calls.length, 1);
});

Deno.test("AI_ORDER swaps the order", async () => {
  const { d } = deps({ env: { AI_ORDER: "gemini,groq" } });
  assertEquals((await (await handle(request(chat), d)).json()).text, "from gemini");
});

Deno.test("model names come from settings", async () => {
  const { d, calls } = deps({ env: { GROQ_MODEL: "other-model" } });
  assertEquals((await (await handle(request(chat), d)).json()).model, "Groq (other-model)");
  assertEquals(calls[0].body.model, "other-model");
});

Deno.test("when both fail, a clear reason and no text", async () => {
  const { d } = deps({ groq: 500, gemini: 429 });
  const res = await handle(request(chat), d);
  assertEquals(res.status, 502);
  assertEquals(await res.json(), { error: "failed" });
});

Deno.test("when both are over their limit, the reason is the limit", async () => {
  const { d } = deps({ groq: 429, gemini: 429 });
  const res = await handle(request(chat), d);
  assertEquals(res.status, 429);
  assertEquals((await res.json()).error, "limit");
});

Deno.test("with no keys at all, AI isn't set up", async () => {
  const { d, calls } = deps({ env: { GROQ_API_KEY: "", GEMINI_API_KEY: "" } });
  const res = await handle(request(chat), d);
  assertEquals((await res.json()).error, "not_set_up");
  assertEquals(calls.length, 0);
});

Deno.test("a summary over the cap is refused before any AI is called", async () => {
  const { d, calls } = deps();
  const res = await handle(request({ ...chat, summary: "x".repeat(MAX_SUMMARY_CHARS + 1) }), d);
  assertEquals(res.status, 413);
  assertEquals(calls.length, 0);
});

Deno.test("bad requests are refused", () => {
  assertEquals(parseRequest(null), "bad_request");
  assertEquals(parseRequest({ job: "report", kind: "WEEKLY", summary: "s" }), "bad_request");
  assertEquals(parseRequest({ job: "chat", summary: "s", question: "" }), "bad_request");
  assertEquals(parseRequest({ job: "chat", summary: "s", question: "q".repeat(501) }), "too_big");
  assertEquals(parseRequest({ job: "other", summary: "s" }), "bad_request");
});

Deno.test("only the last 6 messages go with a question", () => {
  const history = Array.from({ length: 10 }, (_, i) => ({ role: i % 2 ? "AI" : "USER", content: `m${i}` }));
  const req = parseRequest({ ...chat, history });
  if (typeof req === "string" || req.job !== "chat") throw new Error("expected chat");
  assertEquals(req.history.length, MAX_HISTORY);
  assertEquals(req.history[0].content, "m4");
  const messages = buildMessages(req);
  assertEquals(messages[0].role, "system");
  assertEquals(messages.at(-1), { role: "user", content: chat.question });
  assertEquals(messages.length, 1 + MAX_HISTORY + 1);
});

Deno.test("Gemini gets the instructions as its system instruction and the chat as user/model turns", async () => {
  const { d, calls } = deps({ env: { AI_ORDER: "gemini" } });
  const req = parseRequest({ ...chat, history: [{ role: "USER", content: "hi" }, { role: "AI", content: "hello" }] });
  if (typeof req === "string") throw new Error("expected request");
  await answer(req, d);
  assertEquals(calls[0].body.contents.map((c: any) => c.role), ["user", "model", "user"]);
  assertEquals(String(calls[0].body.systemInstruction.parts[0].text).includes("Summary:"), true);
});

Deno.test("a report carries the summary and says which kind it is", () => {
  const req = parseRequest({ job: "report", kind: "MONTHLY", summary: "Spent: ₹5" });
  if (typeof req === "string") throw new Error("expected report");
  const messages = buildMessages(req);
  assertEquals(messages[1].content.includes("automatic review of last month"), true);
  assertEquals(messages[1].content.includes("Spent: ₹5"), true);
});

Deno.test("unknown names in AI_ORDER are ignored", () => {
  const { d } = deps({ env: { AI_ORDER: "openai, groq" } });
  assertEquals(providers(d).map((p) => p.label), ["Groq (openai/gpt-oss-120b)"]);
});
