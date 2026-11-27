/**
 * Free card check (no AI, no account needed): catches scanning mistakes such as "rn" read as "m".
 * - email: does the domain accept mail (has MX records)?
 * - website: does it load?
 * Only the domain / address goes to the server; nothing is stored.
 */
import { promises as dns } from "dns";

export interface CardCheck {
  email: { value: string; ok: boolean | null; reason: string } | null;
  website: { value: string; ok: boolean | null; reason: string } | null;
}

export interface Net {
  mx(domain: string): Promise<string[]>;
  reachable(url: string): Promise<boolean>;
}

export const realNet: Net = {
  async mx(domain) {
    const r = await dns.resolveMx(domain);
    return r.map((x) => x.exchange);
  },
  async reachable(url) {
    const ctrl = new AbortController();
    const t = setTimeout(() => ctrl.abort(), 6000);
    try {
      let r = await fetch(url, { method: "HEAD", redirect: "follow", signal: ctrl.signal });
      if (r.status === 405 || r.status === 403) r = await fetch(url, { method: "GET", redirect: "follow", signal: ctrl.signal });
      return r.status < 500;
    } finally {
      clearTimeout(t);
    }
  },
};

const EMAIL = /^[^\s@]+@([a-z0-9-]+(\.[a-z0-9-]+)+)$/i;

export async function checkCard(input: { email?: string; website?: string }, net: Net = realNet): Promise<CardCheck> {
  const out: CardCheck = { email: null, website: null };
  const email = (input.email ?? "").trim().slice(0, 254);
  if (email) {
    const m = EMAIL.exec(email);
    if (!m) out.email = { value: email, ok: false, reason: "not-an-email" };
    else {
      try {
        const mx = await net.mx(m[1].toLowerCase());
        out.email = { value: email, ok: mx.length > 0, reason: mx.length ? "accepts-mail" : "no-mail-server" };
      } catch (e) {
        const code = (e as { code?: string }).code;
        out.email = code === "ENOTFOUND" || code === "ENODATA"
          ? { value: email, ok: false, reason: "no-mail-server" }
          : { value: email, ok: null, reason: "could-not-check" };
      }
    }
  }
  const site = (input.website ?? "").trim().slice(0, 300);
  if (site) {
    const url = /^https?:\/\//i.test(site) ? site : `https://${site}`;
    let host = "";
    try { host = new URL(url).hostname; } catch { /* invalid */ }
    if (!host || !host.includes(".")) out.website = { value: site, ok: false, reason: "not-a-website" };
    else {
      try {
        const ok = await net.reachable(url);
        out.website = { value: site, ok, reason: ok ? "loads" : "does-not-load" };
      } catch {
        out.website = { value: site, ok: false, reason: "does-not-load" };
      }
    }
  }
  return out;
}
