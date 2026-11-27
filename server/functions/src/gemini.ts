/**
 * Calls to Google's Gemini. Each call tries the configured models in order, so a retired or overloaded
 * model falls back to the next one without an app update. Kept behind an interface for tests.
 */
import { GoogleGenAI } from "@google/genai";

export interface AiReply {
  text: string;
  sources: { title: string; url: string }[];
  model: string;
}

export interface AiPart {
  text?: string;
  audio?: { mimeType: string; base64: string };
}

export interface AiClient {
  generate(model: string, parts: AiPart[], opts: { search: boolean }): Promise<AiReply>;
}

export class GeminiClient implements AiClient {
  private ai: GoogleGenAI;
  constructor(apiKey: string) {
    this.ai = new GoogleGenAI({ apiKey });
  }

  async generate(model: string, parts: AiPart[], opts: { search: boolean }): Promise<AiReply> {
    const res = await this.ai.models.generateContent({
      model,
      contents: [{
        role: "user",
        parts: parts.map((p) => (p.audio ? { inlineData: { mimeType: p.audio.mimeType, data: p.audio.base64 } } : { text: p.text ?? "" })),
      }],
      config: {
        temperature: 0.2,
        ...(opts.search ? { tools: [{ googleSearch: {} }] } : { responseMimeType: "application/json" }),
      },
    });
    const chunks = res.candidates?.[0]?.groundingMetadata?.groundingChunks ?? [];
    const sources = chunks
      .map((c) => ({ title: c.web?.title ?? "", url: c.web?.uri ?? "" }))
      .filter((s) => s.url.startsWith("https://"));
    return { text: res.text ?? "", sources, model };
  }
}

/** Tries each model in turn; throws the last error if all fail. */
export async function generateWithFallback(client: AiClient, models: string[], parts: AiPart[], opts: { search: boolean }): Promise<AiReply> {
  let last: unknown = new Error("No model configured");
  for (const m of models) {
    try {
      const r = await client.generate(m, parts, opts);
      if (r.text.trim()) return r;
      last = new Error(`Empty answer from ${m}`);
    } catch (e) {
      last = e;
    }
  }
  throw last;
}

/** Finds the JSON object in a model answer (which may be wrapped in ``` fences or text). */
export function parseJsonObject(text: string): Record<string, unknown> {
  const start = text.indexOf("{");
  const end = text.lastIndexOf("}");
  if (start < 0 || end <= start) throw new Error("No JSON object in the answer");
  return JSON.parse(text.slice(start, end + 1));
}

const str = (v: unknown, max = 4000) => (typeof v === "string" ? v.trim().slice(0, max) : "");
const strList = (v: unknown, n: number) => (Array.isArray(v) ? v.map((x) => str(x, 300)).filter(Boolean).slice(0, n) : []);

// ---------- voice notes ----------

export interface TranscribeInput {
  audioBase64: string;
  mimeType: string;
  /** The card's name, company and services, so names and products are spelled correctly. */
  name?: string;
  company?: string;
  services?: string;
  /** Language hint ("en", "de"…); the note may also mix languages. */
  language?: string;
}

export interface TranscribeResult {
  transcript: string;
  summary: string;
  tags: string[];
  stage: string;
  followUpDate: string;
  model: string;
}

export function transcribePrompt(i: TranscribeInput): string {
  return [
    "You transcribe a short voice note recorded at a trade show right after meeting a business contact.",
    `Contact on the card: name "${i.name ?? ""}", company "${i.company ?? ""}", services "${i.services ?? ""}". Use these spellings.`,
    i.language ? `The speaker's main language is probably "${i.language}". Keep every language as spoken (do not translate).` : "Keep every language as spoken (do not translate).",
    "Return only JSON with these fields:",
    '{"transcript": "exact words, with punctuation", "summary": "1-3 short sentences in the language of the note",',
    '"tags": ["up to 3 short interest tags"], "stage": "one of: new, contacted, interested, proposal, customer, lost, or empty",',
    '"followUpDate": "YYYY-MM-DD if a date or delay is mentioned, otherwise empty"}',
    `Today is ${new Date().toISOString().slice(0, 10)}.`,
  ].join("\n");
}

export function readTranscribe(reply: AiReply): TranscribeResult {
  const o = parseJsonObject(reply.text);
  const transcript = str(o.transcript, 20000);
  if (!transcript) throw new Error("Empty transcript");
  const stage = str(o.stage, 20).toLowerCase();
  const date = str(o.followUpDate, 10);
  return {
    transcript,
    summary: str(o.summary, 1000),
    tags: strList(o.tags, 3),
    stage: ["new", "contacted", "interested", "proposal", "customer", "lost"].includes(stage) ? stage : "",
    followUpDate: /^\d{4}-\d{2}-\d{2}$/.test(date) ? date : "",
    model: reply.model,
  };
}

// ---------- lead research ----------

export interface ResearchInput {
  name: string;
  title?: string;
  company?: string;
  website?: string;
  /** What the app's user sells (from Settings), to explain why the lead matters. */
  userBusiness?: string;
  /** App language, for the answer. */
  language?: string;
}

export interface ResearchResult {
  person: { role: string; seniority: string; location: string; bio: string };
  company: { about: string; industry: string; size: string; headquarters: string; founded: string; website: string; funding: string; news: string[] };
  whyTheyMatter: string;
  talkingPoints: string[];
  followUpMessage: string;
  tag: string;
  tagReason: string;
  confidence: "high" | "medium" | "low";
  uncertainNote: string;
  sources: { title: string; url: string }[];
  linkedinSearch: string;
  model: string;
}

export function researchPrompt(i: ResearchInput): string {
  return [
    "Research this business contact using Google Search. Use only public information; do not guess personal details.",
    "Do not use LinkedIn profile pages as sources (they need a login); company sites, news and public bios are fine.",
    `Contact: name "${i.name}", title "${i.title ?? ""}", company "${i.company ?? ""}", website "${i.website ?? ""}".`,
    i.userBusiness ? `The person asking sells: "${i.userBusiness}". Explain how this contact fits that.` : "The person asking did not say what they sell; keep 'whyTheyMatter' general.",
    `Answer in the language with code "${i.language ?? "en"}".`,
    "Return only JSON:",
    '{"person": {"role": "", "seniority": "", "location": "", "bio": "2-3 lines"},',
    '"company": {"about": "", "industry": "", "size": "e.g. 50-200 employees (estimate)", "headquarters": "", "founded": "", "website": "", "funding": "only if public, mark estimates", "news": ["up to 3 items from the last 12 months, each with month and year"]},',
    '"whyTheyMatter": "", "talkingPoints": ["3 short points"], "followUpMessage": "short, friendly, editable",',
    '"tag": "hot|warm|cold", "tagReason": "one line",',
    '"confidence": "high|medium|low (how sure you are this is the right person)", "uncertainNote": "say what is unsure, or empty"}',
  ].join("\n");
}

export function readResearch(reply: AiReply, i: ResearchInput): ResearchResult {
  const o = parseJsonObject(reply.text);
  const p = (o.person ?? {}) as Record<string, unknown>;
  const c = (o.company ?? {}) as Record<string, unknown>;
  const tag = str(o.tag, 10).toLowerCase();
  const conf = str(o.confidence, 10).toLowerCase();
  const q = encodeURIComponent([i.name, i.company].filter(Boolean).join(" "));
  return {
    person: { role: str(p.role, 200), seniority: str(p.seniority, 100), location: str(p.location, 200), bio: str(p.bio, 800) },
    company: {
      about: str(c.about, 800), industry: str(c.industry, 200), size: str(c.size, 100), headquarters: str(c.headquarters, 200),
      founded: str(c.founded, 50), website: str(c.website, 300), funding: str(c.funding, 300), news: strList(c.news, 3),
    },
    whyTheyMatter: str(o.whyTheyMatter, 800),
    talkingPoints: strList(o.talkingPoints, 3),
    followUpMessage: str(o.followUpMessage, 1500),
    tag: ["hot", "warm", "cold"].includes(tag) ? tag : "",
    tagReason: str(o.tagReason, 300),
    confidence: (["high", "medium", "low"].includes(conf) ? conf : "low") as ResearchResult["confidence"],
    uncertainNote: str(o.uncertainNote, 400),
    sources: reply.sources.slice(0, 8),
    linkedinSearch: `https://www.linkedin.com/search/results/all/?keywords=${q}`,
    model: reply.model,
  };
}
