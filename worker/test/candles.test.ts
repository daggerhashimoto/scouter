import { describe, expect, it } from "vitest";
import {
  ANALYST_HISTORY_START_SEC,
  DAY_SEC,
  aggregateCandles,
  availableTimeframes,
  historyStart,
  mergePages,
  monthStart,
  periodChangePct,
  planHistoryPages,
  weekStart,
} from "../src/candles";

const sec = (iso: string) => Date.parse(iso) / 1000;
/** A daily candle at 00:00 UTC of `date`. */
const d = (date: string, o: number, h: number, l: number, c: number, v: number) => [sec(`${date}T00:00:00Z`), o, h, l, c, v];
/** n consecutive flat days from `from`, close = day index. */
function days(from: string, n: number): number[][] {
  return Array.from({ length: n }, (_, i) => {
    const t = sec(`${from}T00:00:00Z`) + i * DAY_SEC;
    return [t, i, i + 1, i - 1, i, 10];
  });
}

const NOW = sec("2026-12-11T15:30:00Z"); // a Friday
const TODAY = sec("2026-12-11T00:00:00Z");

describe("bucket starts", () => {
  it("ISO weeks start Monday 00:00 UTC", () => {
    expect(weekStart(sec("2026-12-06T23:59:59Z"))).toBe(sec("2026-11-30T00:00:00Z")); // Sunday
    expect(weekStart(sec("2026-12-07T00:00:00Z"))).toBe(sec("2026-12-07T00:00:00Z")); // Monday
    expect(weekStart(sec("2026-01-01T12:00:00Z"))).toBe(sec("2025-12-29T00:00:00Z")); // across the year
    expect(weekStart(sec("1970-01-01T00:00:00Z"))).toBe(sec("1969-12-29T00:00:00Z"));
  });
  it("calendar months UTC", () => {
    expect(monthStart(sec("2026-02-28T23:00:00Z"))).toBe(sec("2026-02-01T00:00:00Z"));
    expect(monthStart(sec("2026-01-01T00:00:00Z"))).toBe(sec("2026-01-01T00:00:00Z"));
  });
});

describe("aggregateCandles", () => {
  it("weekly: Sunday → Monday rollover starts a new candle", () => {
    const out = aggregateCandles(
      [d("2026-11-30", 10, 12, 9, 11, 1), d("2026-12-05", 11, 15, 10, 14, 2), d("2026-12-06", 14, 14, 8, 9, 3), d("2026-12-07", 9, 10, 7, 8, 4)],
      "1w",
      sec("2026-11-30T00:00:00Z"),
    );
    expect(out).toEqual([
      [sec("2026-11-30T00:00:00Z"), 10, 15, 8, 9, 6],
      [sec("2026-12-07T00:00:00Z"), 9, 10, 7, 8, 4],
    ]);
  });

  it("weekly: a week spanning the year boundary is one candle", () => {
    const out = aggregateCandles(
      [d("2025-12-29", 1, 2, 1, 2, 1), d("2025-12-31", 2, 3, 1, 3, 1), d("2026-01-01", 3, 5, 3, 4, 1), d("2026-01-04", 4, 4, 2, 2, 1), d("2026-01-05", 2, 3, 2, 3, 1)],
      "1w",
      null,
    );
    expect(out.map((r) => r[0])).toEqual([sec("2025-12-29T00:00:00Z"), sec("2026-01-05T00:00:00Z")]);
    expect(out[0]).toEqual([sec("2025-12-29T00:00:00Z"), 1, 5, 1, 2, 4]);
  });

  it("monthly: month and year boundaries", () => {
    const out = aggregateCandles(
      [d("2025-12-01", 1, 2, 1, 2, 1), d("2025-12-31", 2, 3, 2, 3, 1), d("2026-01-01", 3, 4, 3, 4, 1), d("2026-01-31", 4, 6, 4, 5, 1), d("2026-02-01", 5, 5, 1, 1, 7), d("2026-02-28", 1, 2, 1, 2, 1), d("2026-03-01", 2, 2, 2, 2, 1)],
      "1mo",
      null,
    );
    expect(out).toEqual([
      [sec("2025-12-01T00:00:00Z"), 1, 3, 1, 3, 2],
      [sec("2026-01-01T00:00:00Z"), 3, 6, 3, 5, 2],
      [sec("2026-02-01T00:00:00Z"), 5, 5, 1, 2, 8],
      [sec("2026-03-01T00:00:00Z"), 2, 2, 2, 2, 1],
    ]);
  });

  it("the newest bucket is partial: it closes on the last day seen", () => {
    const out = aggregateCandles([...days("2026-11-30", 7), d("2026-12-07", 50, 60, 40, 55, 1), d("2026-12-09", 55, 70, 50, 65, 2)], "1w", sec("2026-01-01T00:00:00Z"));
    expect(out.at(-1)).toEqual([sec("2026-12-07T00:00:00Z"), 50, 70, 40, 65, 3]);
  });

  it("skipped days are fine and a gap leaves no fabricated candle", () => {
    const out = aggregateCandles([d("2026-11-03", 1, 2, 1, 2, 1), d("2026-11-06", 2, 9, 2, 3, 1), d("2026-11-24", 3, 4, 3, 4, 1)], "1w", sec("2026-11-02T00:00:00Z"));
    expect(out.map((r) => r[0])).toEqual([sec("2026-11-02T00:00:00Z"), sec("2026-11-23T00:00:00Z")]);
    expect(out[0]).toEqual([sec("2026-11-02T00:00:00Z"), 1, 9, 1, 3, 2]);
  });

  it("sorts its input", () => {
    const rows = days("2026-11-02", 14);
    expect(aggregateCandles([...rows].reverse(), "1w", null)).toEqual(aggregateCandles(rows, "1w", null));
  });

  it("keeps the 60 most recent buckets", () => {
    const out = aggregateCandles(days("2025-06-02", 70 * 7), "1w", sec("2025-06-02T00:00:00Z"));
    expect(out).toHaveLength(60);
    expect(out.at(-1)![0]).toBe(weekStart(sec("2025-06-02T00:00:00Z") + (70 * 7 - 1) * DAY_SEC));
  });

  it("drops a leading bucket cut by the page window, keeps a pool's own first bucket", () => {
    const rows = days("2026-11-05", 10); // Thursday → next Saturday
    // pool older than the window: Nov 2-4 exist upstream but weren't fetched
    expect(aggregateCandles(rows, "1w", sec("2024-01-01T00:00:00Z")).map((r) => r[0])).toEqual([sec("2026-11-09T00:00:00Z")]);
    expect(aggregateCandles(rows, "1w", null).map((r) => r[0])).toEqual([sec("2026-11-09T00:00:00Z")]);
    // pool created inside the first week: its first candle is real
    expect(aggregateCandles(rows, "1w", sec("2026-11-04T18:00:00Z"))).toHaveLength(2);
    // a single bucket is never dropped
    expect(aggregateCandles(days("2026-11-05", 3), "1w", null)).toHaveLength(1);
  });
});

describe("mergePages", () => {
  it("dedupes overlapping days (the newer page wins) and sorts ascending", () => {
    const page0 = [d("2026-06-14", 5, 5, 5, 5, 99), d("2026-06-15", 6, 6, 6, 6, 1)];
    const page1 = [d("2026-06-12", 3, 3, 3, 3, 1), d("2026-06-13", 4, 4, 4, 4, 1), d("2026-06-14", 5, 5, 5, 5, 1)];
    const out = mergePages([page0, page1]);
    expect(out.map((r) => r[0])).toEqual(["2026-06-12", "2026-06-13", "2026-06-14", "2026-06-15"].map((x) => sec(`${x}T00:00:00Z`)));
    expect(out[2][5]).toBe(99);
  });

  it("truncates at the first failed page: never spans a hole", () => {
    const p0 = days("2026-06-01", 3);
    const p1 = days("2026-01-01", 3);
    const p2 = days("2025-06-01", 3);
    expect(mergePages([p0, p1, null, p2])).toEqual([...p1, ...p0]);
    expect(mergePages([null, p1])).toEqual([]);
    expect(mergePages([p0, []])).toEqual(p0); // an empty page (before the pool existed) is not a hole
  });
});

describe("planHistoryPages", () => {
  const old = sec("2020-01-01T00:00:00Z");

  it("analyst weekly on an old pool: 2 older pages, day-aligned, newest first", () => {
    const b = planHistoryPages("1w", "analyst", old, NOW);
    expect(b).toEqual([TODAY - 180 * DAY_SEC, TODAY - 360 * DAY_SEC]);
    for (const x of b) expect(x % DAY_SEC).toBe(0);
  });

  it("analyst monthly on an old pool: 60 months back, capped at 10 pages", () => {
    const b = planHistoryPages("1mo", "analyst", old, NOW);
    expect(b).toHaveLength(10);
    expect(b.at(-1)).toBe(TODAY - 1800 * DAY_SEC);
  });

  it("skips pages that end before the pool existed", () => {
    // JUP's top pool started 2024-03-19: ~997 days → 5 older pages
    expect(planHistoryPages("1mo", "analyst", sec("2024-03-19T09:00:00Z"), NOW)).toHaveLength(5);
    // a 132-day-old pool fits in page 0
    expect(planHistoryPages("1w", "analyst", sec("2026-08-01T00:00:00Z"), NOW)).toEqual([]);
    expect(planHistoryPages("1mo", "analyst", sec("2026-02-11T11:43:11Z"), NOW)).toEqual([TODAY - 180 * DAY_SEC]);
  });

  it("unknown pool age: bounded by the buckets needed and the Analyst floor", () => {
    expect(planHistoryPages("1w", "analyst", null, NOW)).toHaveLength(2);
    expect(planHistoryPages("1mo", "analyst", null, NOW)).toHaveLength(10);
  });

  it("public mode never pages", () => {
    expect(planHistoryPages("1w", "public", old, NOW)).toEqual([]);
    expect(planHistoryPages("1mo", "public", old, NOW)).toEqual([]);
  });
});

describe("availableTimeframes", () => {
  const ago = (daysAgo: number) => NOW - daysAgo * DAY_SEC;

  it("analyst: 1w from 10 weeks of history, 1mo from 9 months", () => {
    expect(availableTimeframes("analyst", ago(69), NOW)).toEqual(["15m", "1h", "4h", "1d"]);
    expect(availableTimeframes("analyst", ago(70), NOW)).toEqual(["15m", "1h", "4h", "1d", "1w"]);
    expect(availableTimeframes("analyst", ago(273), NOW)).toEqual(["15m", "1h", "4h", "1d", "1w"]);
    expect(availableTimeframes("analyst", ago(274), NOW)).toEqual(["15m", "1h", "4h", "1d", "1w", "1mo"]);
    expect(availableTimeframes("analyst", sec("2019-01-01T00:00:00Z"), NOW)).toEqual(["15m", "1h", "4h", "1d", "1w", "1mo"]);
  });

  it("public: clamped to 180 days, so weekly at most and never monthly", () => {
    expect(availableTimeframes("public", sec("2019-01-01T00:00:00Z"), NOW)).toEqual(["15m", "1h", "4h", "1d", "1w"]);
    expect(availableTimeframes("public", ago(60), NOW)).toEqual(["15m", "1h", "4h", "1d"]);
  });

  it("no pool age: neither long timeframe, in both modes", () => {
    expect(availableTimeframes("analyst", null, NOW)).toEqual(["15m", "1h", "4h", "1d"]);
    expect(availableTimeframes("public", null, NOW)).toEqual(["15m", "1h", "4h", "1d"]);
  });

  it("history floors per mode", () => {
    expect(historyStart("analyst", sec("2019-01-01T00:00:00Z"), NOW)).toBe(ANALYST_HISTORY_START_SEC);
    expect(ANALYST_HISTORY_START_SEC).toBe(sec("2021-09-01T00:00:00Z"));
    expect(historyStart("public", sec("2019-01-01T00:00:00Z"), NOW)).toBe(TODAY - 180 * DAY_SEC);
  });
});

describe("periodChangePct", () => {
  it("computes 1w (7d) and 1mo (30d) percentage change from daily closes", () => {
    const daily = [
      d("2026-11-11", 100, 105, 95, 100, 10), // 30 days before 2026-12-11
      d("2026-12-04", 120, 125, 118, 125, 10), // 7 days before 2026-12-11
      d("2026-12-11", 148, 152, 145, 150, 10),
    ];
    expect(periodChangePct(daily, 150, 7, NOW, sec("2026-01-01T00:00:00Z"))).toBe(20);
    expect(periodChangePct(daily, 150, 30, NOW, sec("2026-01-01T00:00:00Z"))).toBe(50);
    expect(periodChangePct(daily, 100, 7, NOW, sec("2026-01-01T00:00:00Z"))).toBe(-20);
  });

  it("tolerates up to a 3-day gap on quiet pools and rejects wider gaps or young pools", () => {
    // 2 days older than the 7d target (Dec 2 vs Dec 4) is within tolerance
    const quiet = [d("2026-12-02", 80, 82, 79, 80, 1), d("2026-12-11", 95, 100, 94, 100, 1)];
    expect(periodChangePct(quiet, 100, 7, NOW, sec("2026-01-01T00:00:00Z"))).toBe(25);
    // 4 days older (Nov 30 vs Dec 4) exceeds tolerance → null
    const staleGap = [d("2026-11-30", 80, 82, 79, 80, 1), d("2026-12-11", 95, 100, 94, 100, 1)];
    expect(periodChangePct(staleGap, 100, 7, NOW, sec("2026-01-01T00:00:00Z"))).toBeNull();
    // Pool younger than window → null even if candles exist
    expect(periodChangePct(quiet, 100, 7, NOW, sec("2026-12-08T00:00:00Z"))).toBeNull();
    // Missing/invalid current price → null
    expect(periodChangePct(quiet, null, 7, NOW)).toBeNull();
    expect(periodChangePct(quiet, 0, 7, NOW)).toBeNull();
  });
});
