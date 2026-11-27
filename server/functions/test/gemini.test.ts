import { describe, expect, it } from "vitest";
import { AiClient, generateWithFallback, parseJsonObject, readResearch, readTranscribe } from "../src/gemini";

describe("model fallback", () => {
  it("uses the next model when the first fails or answers empty", async () => {
    const calls: string[] = [];
    const client: AiClient = {
      async generate(model) {
        calls.push(model);
        if (model === "a") throw new Error("retired");
        if (model === "b") return { text: " ", sources: [], model };
        return { text: "{}", sources: [], model };
      },
    };
    const r = await generateWithFallback(client, ["a", "b", "c"], [{ text: "x" }], { search: false });
    expect(r.model).toBe("c");
    expect(calls).toEqual(["a", "b", "c"]);
  });
  it("throws when every model fails", async () => {
    const client: AiClient = { async generate() { throw new Error("down"); } };
    await expect(generateWithFallback(client, ["a", "b"], [], { search: false })).rejects.toThrow("down");
  });
});

describe("reading answers", () => {
  it("finds JSON inside fences and text", () => {
    expect(parseJsonObject('Here:\n```json\n{"a": 1}\n```')).toEqual({ a: 1 });
    expect(() => parseJsonObject("no json")).toThrow();
  });
  it("transcription: keeps known stages and valid dates only", () => {
    const r = readTranscribe({
      model: "m", sources: [],
      text: JSON.stringify({ transcript: "Met Jordan, wants a demo next week", summary: "Wants a demo.", tags: ["demo", "logistics", "x", "y"], stage: "Interested", followUpDate: "next week" }),
    });
    expect(r.stage).toBe("interested");
    expect(r.followUpDate).toBe("");
    expect(r.tags).toHaveLength(3);
  });
  it("transcription: empty transcript is an error (so nothing is charged)", () => {
    expect(() => readTranscribe({ model: "m", sources: [], text: '{"transcript": ""}' })).toThrow();
  });
  it("research: cleans fields, keeps https sources, builds a LinkedIn search link", () => {
    const r = readResearch({
      model: "m",
      sources: [{ title: "Site", url: "https://northwind.example" }],
      text: JSON.stringify({ person: { role: "Head of Ops" }, company: { news: ["a", "b", "c", "d"] }, tag: "HOT", confidence: "sure", talkingPoints: ["1", "2", "3", "4"] }),
    }, { name: "Jordan Rivers", company: "Northwind" });
    expect(r.tag).toBe("hot");
    expect(r.confidence).toBe("low");
    expect(r.company.news).toHaveLength(3);
    expect(r.talkingPoints).toHaveLength(3);
    expect(r.linkedinSearch).toBe("https://www.linkedin.com/search/results/all/?keywords=Jordan%20Rivers%20Northwind");
    expect(r.sources[0].url).toBe("https://northwind.example");
  });
});
