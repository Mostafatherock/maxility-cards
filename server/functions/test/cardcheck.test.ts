import { describe, expect, it } from "vitest";
import { checkCard, Net } from "../src/cardcheck";

const net: Net = {
  async mx(d) {
    if (d === "northwind.example") return ["mx.northwind.example"];
    const e = new Error("nf") as Error & { code: string }; e.code = "ENOTFOUND"; throw e;
  },
  async reachable(u) { return u.startsWith("https://northwind.example"); },
};

describe("card check", () => {
  it("passes a good email and website", async () => {
    const r = await checkCard({ email: "jordan@northwind.example", website: "northwind.example" }, net);
    expect(r.email).toMatchObject({ ok: true, reason: "accepts-mail" });
    expect(r.website).toMatchObject({ ok: true, reason: "loads" });
  });
  it("flags a misread domain (rn read as m)", async () => {
    const r = await checkCard({ email: "jordan@northwiud.example", website: "www.northwiud.example" }, net);
    expect(r.email).toMatchObject({ ok: false, reason: "no-mail-server" });
    expect(r.website).toMatchObject({ ok: false, reason: "does-not-load" });
  });
  it("flags text that isn't an email or website, and skips empty fields", async () => {
    const r = await checkCard({ email: "jordan at northwind", website: "localhost" }, net);
    expect(r.email?.reason).toBe("not-an-email");
    expect(r.website?.reason).toBe("not-a-website");
    expect(await checkCard({}, net)).toEqual({ email: null, website: null });
  });
});
