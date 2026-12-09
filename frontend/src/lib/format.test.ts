import { describe, expect, it } from "vitest";
import { formatDay, formatDuration, formatRupees, formatTime } from "./format";

describe("formatRupees", () => {
  it("formats whole rupees with Indian digit grouping and drops .00", () => {
    expect(formatRupees(125000)).toBe("₹1,250");
    expect(formatRupees(12345600)).toBe("₹1,23,456");
    expect(formatRupees(0)).toBe("₹0");
  });

  it("keeps paise when non-zero", () => {
    expect(formatRupees(49950)).toBe("₹499.50");
    expect(formatRupees(49905)).toBe("₹499.05");
  });
});

describe("formatTime", () => {
  it("formats an ISO instant in the given timezone", () => {
    expect(formatTime("2026-12-15T11:00:00Z", "Asia/Kolkata")).toBe("4:30 pm");
    expect(formatTime("2026-12-15T04:00:00Z", "Asia/Kolkata")).toBe("9:30 am");
  });
});

describe("formatDay", () => {
  it("formats an ISO date as weekday day month", () => {
    expect(formatDay("2026-12-15")).toBe("Tue 15 Dec");
  });
});

describe("formatDuration", () => {
  it("formats minutes into hours and minutes", () => {
    expect(formatDuration(75)).toBe("1 h 15 min");
    expect(formatDuration(45)).toBe("45 min");
    expect(formatDuration(60)).toBe("1 h");
  });
});
