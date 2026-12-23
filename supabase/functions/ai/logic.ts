// The AI cloud function's rules (spec 8.1, D-26), kept apart from Deno so they can be tested with fakes.
// The app sends a summary (spec 8.2) and, for chat, a question. This file checks the sign-in,
// checks the request, asks the first AI and, if it fails, the second one.

export const MAX_SUMMARY_CHARS = 24_000;
export const MAX_QUESTION_CHARS = 500;
export const MAX_HISTORY = 6;
export const MAX_HISTORY_CHARS = 4_000;
export const AI_TIMEOUT_MS = 25_000;

export type Env = (name: string) => string | undefined;

export interface Deps {
  env: Env;
  fetch: typeof fetch;
  /** Asks Supabase Auth whether this access token belongs to a signed-in user. */
  isSignedIn: (authorization: string, apikey: string) => Promise<boolean>;
}

export type Turn = { role: "USER" | "AI"; content: string };

export type AiRequest =
  | { job: "report"; kind: "MONTHLY" | "ON_DEMAND"; summary: string }
  | { job: "chat"; summary: string; question: string; history: Turn[] };

/** Why no answer came back. The app shows a friendly message for each (spec 8.6). */
export type Failure = "not_signed_in" | "bad_request" | "too_big" | "not_set_up" | "limit" | "failed";

type Message = { role: "system" | "user" | "assistant"; content: string };

type Attempt = { ok: true; text: string } | { ok: false; reason: "limit" | "failed" };

export const REPORT_PROMPT = `You are a friendly personal finance coach for one person in India.
You get a summary of their money for one period: tables of totals in Indian rupees, already worked out.
Write a review in plain English, about one phone screen long, in Markdown, with these parts:
## The month in short
Three lines: spent, earned and saved, each compared with the period before.
## Where the money went
The biggest categories and what changed most.
## Budgets and goals
Budgets that went over and goals that fell behind. Leave this part out if there are none.
## Ideas to save
Exactly three concrete suggestions, each with a rupee figure taken from the summary.
Rules:
- Use only numbers that are in the summary. Never add up numbers yourself when a total is given.
- Write amounts like ₹1,23,456.50 (Indian grouping).
- People appear as "Person 1", "Person 2". Keep those labels exactly as written.
- If something isn't in the summary, don't guess.
- Say what happened plainly and kindly, for example "₹1,200 more on Food than last month". Never scold, and don't use exclamation marks.`;

export const CHAT_PROMPT = `You answer questions about one person's money, in India, using only the summary below.
The summary has tables of totals in Indian rupees, already worked out, for recent months.
Rules:
- Answer in a few short sentences. Give the rupee figure first.
- Use only numbers that are in the summary. Use the totals given instead of adding numbers up yourself.
- Write amounts like ₹1,23,456.50 (Indian grouping).
- If the answer isn't in the summary, say "I don't have that in your summary." and nothing else made up.
- You only see totals, never single entries or notes. If asked about one entry, say so and suggest the app's Search.
- People appear as "Person 1", "Person 2". Keep those labels exactly as written.
- Say what happened plainly and kindly. Never scold, and don't use exclamation marks.`;

/** Turns the app's request body into a checked request, or says why it can't be used. */
export function parseRequest(body: unknown): AiRequest | Failure {
  if (typeof body !== "object" || body === null) return "bad_request";
  const b = body as Record<string, unknown>;
  if (typeof b.summary !== "string" || b.summary.trim() === "") return "bad_request";
  if (b.summary.length > MAX_SUMMARY_CHARS) return "too_big";
  if (b.job === "report") {
    if (b.kind !== "MONTHLY" && b.kind !== "ON_DEMAND") return "bad_request";
    return { job: "report", kind: b.kind, summary: b.summary };
  }
  if (b.job === "chat") {
    if (typeof b.question !== "string" || b.question.trim() === "") return "bad_request";
    if (b.question.length > MAX_QUESTION_CHARS) return "too_big";
    const raw = b.history === undefined ? [] : b.history;
    if (!Array.isArray(raw)) return "bad_request";
    const history: Turn[] = [];
    for (const t of raw) {
      if (typeof t !== "object" || t === null) return "bad_request";
      const turn = t as Record<string, unknown>;
      if ((turn.role !== "USER" && turn.role !== "AI") || typeof turn.content !== "string") return "bad_request";
      if (turn.content.length > MAX_HISTORY_CHARS) return "too_big";
      history.push({ role: turn.role, content: turn.content });
    }
    // Only the last few messages go with a question, so a long chat never gets bigger (spec 8.5).
    return { job: "chat", summary: b.summary, question: b.question, history: history.slice(-MAX_HISTORY) };
  }
  return "bad_request";
}

/** The conversation sent to the AI: the instructions, the summary, then the chat so far. */
export function buildMessages(req: AiRequest): Message[] {
  if (req.job === "report") {
    const what = req.kind === "MONTHLY" ? "This is the automatic review of last month." : "This review was asked for by the user.";
    return [
      { role: "system", content: REPORT_PROMPT },
      { role: "user", content: `${what}\n\nSummary:\n${req.summary}` },
    ];
  }
  return [
    { role: "system", content: `${CHAT_PROMPT}\n\nSummary:\n${req.summary}` },
    ...req.history.map((t): Message => ({ role: t.role === "USER" ? "user" : "assistant", content: t.content })),
    { role: "user", content: req.question },
  ];
}

interface Provider {
  name: string;
  label: string;
  ask: (messages: Message[], deps: Deps) => Promise<Attempt>;
}

async function post(deps: Deps, url: string, headers: Record<string, string>, body: unknown): Promise<Response | "timeout" | "offline"> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), AI_TIMEOUT_MS);
  try {
    return await deps.fetch(url, {
      method: "POST",
      headers: { "Content-Type": "application/json", ...headers },
      body: JSON.stringify(body),
      signal: controller.signal,
    });
  } catch (e) {
    return controller.signal.aborted ? "timeout" : "offline";
  } finally {
    clearTimeout(timer);
  }
}

function refused(status: number): Attempt {
  return { ok: false, reason: status === 429 ? "limit" : "failed" };
}

const groq = (deps: Deps): Provider => {
  const model = deps.env("GROQ_MODEL") || "openai/gpt-oss-120b";
  return {
    name: "groq",
    label: `Groq (${model})`,
    ask: async (messages) => {
      const res = await post(deps, "https://api.groq.com/openai/v1/chat/completions",
        { Authorization: `Bearer ${deps.env("GROQ_API_KEY")}` },
        { model, messages, temperature: 0.2, reasoning_effort: "medium", include_reasoning: false });
      if (typeof res === "string") return { ok: false, reason: "failed" };
      if (!res.ok) return refused(res.status);
      const json = await res.json().catch(() => null);
      const text = json?.choices?.[0]?.message?.content;
      return typeof text === "string" && text.trim() !== "" ? { ok: true, text: text.trim() } : { ok: false, reason: "failed" };
    },
  };
};

const gemini = (deps: Deps): Provider => {
  const model = deps.env("GEMINI_MODEL") || "gemini-3.8-flash";
  return {
    name: "gemini",
    label: `Gemini (${model})`,
    ask: async (messages) => {
      const system = messages.filter((m) => m.role === "system").map((m) => m.content).join("\n\n");
      const contents = messages.filter((m) => m.role !== "system")
        .map((m) => ({ role: m.role === "assistant" ? "model" : "user", parts: [{ text: m.content }] }));
      const res = await post(deps, `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:generateContent`,
        { "x-goog-api-key": deps.env("GEMINI_API_KEY") ?? "" },
        { systemInstruction: { parts: [{ text: system }] }, contents, generationConfig: { temperature: 0.2 } });
      if (typeof res === "string") return { ok: false, reason: "failed" };
      if (!res.ok) return refused(res.status);
      const json = await res.json().catch(() => null);
      const parts = json?.candidates?.[0]?.content?.parts;
      const text = Array.isArray(parts) ? parts.map((p: { text?: string }) => p?.text ?? "").join("").trim() : "";
      return text !== "" ? { ok: true, text } : { ok: false, reason: "failed" };
    },
  };
};

/** The AIs to try, in the order set by AI_ORDER (default Groq then Gemini, D-26). Ones without a key are skipped. */
export function providers(deps: Deps): Provider[] {
  const all: Record<string, { make: (d: Deps) => Provider; key: string }> = {
    groq: { make: groq, key: "GROQ_API_KEY" },
    gemini: { make: gemini, key: "GEMINI_API_KEY" },
  };
  const order = (deps.env("AI_ORDER") || "groq,gemini").split(",").map((s) => s.trim().toLowerCase()).filter((s) => s in all);
  return [...new Set(order)].filter((n) => (deps.env(all[n].key) ?? "") !== "").map((n) => all[n].make(deps));
}

/** Asks each AI in turn until one answers. */
export async function answer(req: AiRequest, deps: Deps): Promise<{ text: string; model: string } | Failure> {
  const list = providers(deps);
  if (list.length === 0) return "not_set_up";
  const messages = buildMessages(req);
  const reasons: string[] = [];
  for (const p of list) {
    const attempt = await p.ask(messages, deps);
    if (attempt.ok) return { text: attempt.text, model: p.label };
    reasons.push(attempt.reason);
  }
  return reasons.every((r) => r === "limit") ? "limit" : "failed";
}

const STATUS: Record<Failure, number> = {
  not_signed_in: 401, bad_request: 400, too_big: 413, not_set_up: 503, limit: 429, failed: 502,
};

function json(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
}

/** One call from the app. Nothing is stored or logged. */
export async function handle(req: Request, deps: Deps): Promise<Response> {
  if (req.method !== "POST") return json(405, { error: "bad_request" });
  const authorization = req.headers.get("Authorization") ?? "";
  const apikey = req.headers.get("apikey") ?? "";
  if (!authorization.startsWith("Bearer ") || !(await deps.isSignedIn(authorization, apikey))) {
    return json(STATUS.not_signed_in, { error: "not_signed_in" });
  }
  const body = await req.json().catch(() => null);
  const parsed = parseRequest(body);
  if (typeof parsed === "string") return json(STATUS[parsed], { error: parsed });
  const result = await answer(parsed, deps);
  if (typeof result === "string") return json(STATUS[result], { error: result });
  return json(200, result);
}
