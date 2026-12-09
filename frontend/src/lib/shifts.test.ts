import { describe, expect, it } from "vitest";
import {
  blocksToShifts,
  shiftsToBlocks,
  validateShift,
  type DayShift,
} from "./shifts";

describe("shiftsToBlocks and blocksToShifts", () => {
  it("converts a 10:00-20:00 shift with a 13:00-14:00 break both ways", () => {
    const monday: DayShift = {
      day: 1,
      working: true,
      start: "10:00",
      end: "20:00",
      breaks: [{ start: "13:00", end: "14:00" }],
    };

    const blocks = shiftsToBlocks([monday]);
    expect(blocks).toEqual([
      { dayOfWeek: 1, start: "10:00", end: "13:00" },
      { dayOfWeek: 1, start: "14:00", end: "20:00" },
    ]);

    const back = blocksToShifts([
      { dayOfWeek: 1, start: "10:00:00", end: "13:00:00" },
      { dayOfWeek: 1, start: "14:00:00", end: "20:00:00" },
    ]);
    expect(back).toHaveLength(7);
    expect(back[0]).toEqual(monday);
    expect(back[1].working).toBe(false);
  });

  it("handles two breaks on the same day", () => {
    const day: DayShift = {
      day: 2,
      working: true,
      start: "09:00",
      end: "20:00",
      breaks: [
        { start: "13:00", end: "14:00" },
        { start: "17:00", end: "17:30" },
      ],
    };

    const blocks = shiftsToBlocks([day]);
    expect(blocks).toEqual([
      { dayOfWeek: 2, start: "09:00", end: "13:00" },
      { dayOfWeek: 2, start: "14:00", end: "17:00" },
      { dayOfWeek: 2, start: "17:30", end: "20:00" },
    ]);
    expect(blocksToShifts(blocks)[1]).toEqual(day);
  });

  it("produces no blocks for a day off", () => {
    const off: DayShift = {
      day: 7,
      working: false,
      start: "10:00",
      end: "19:00",
      breaks: [{ start: "13:00", end: "14:00" }],
    };

    expect(shiftsToBlocks([off])).toEqual([]);
  });
});

describe("validateShift", () => {
  it("accepts a valid shift and rejects invalid boundaries, overlaps and non-5-minute steps", () => {
    expect(
      validateShift({
        day: 1,
        working: true,
        start: "10:00",
        end: "19:00",
        breaks: [{ start: "13:00", end: "14:00" }],
      }),
    ).toBeNull();

    // Break outside shift
    expect(
      validateShift({
        day: 1,
        working: true,
        start: "10:00",
        end: "19:00",
        breaks: [{ start: "18:30", end: "19:30" }],
      }),
    ).not.toBeNull();

    // Overlapping breaks
    expect(
      validateShift({
        day: 1,
        working: true,
        start: "10:00",
        end: "19:00",
        breaks: [
          { start: "13:00", end: "14:00" },
          { start: "13:30", end: "14:30" },
        ],
      }),
    ).not.toBeNull();

    // End before start
    expect(
      validateShift({
        day: 1,
        working: true,
        start: "19:00",
        end: "10:00",
        breaks: [],
      }),
    ).not.toBeNull();

    // Not on 5-minute step
    expect(
      validateShift({
        day: 1,
        working: true,
        start: "10:07",
        end: "19:00",
        breaks: [],
      }),
    ).not.toBeNull();
  });
});
