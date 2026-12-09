export interface HoursBlock {
  dayOfWeek: number;
  start: string;
  end: string;
}

export interface ShiftBreak {
  start: string;
  end: string;
}

export interface DayShift {
  day: number; // 1 = Mon .. 7 = Sun
  working: boolean;
  start: string;
  end: string;
  breaks: ShiftBreak[];
}

export const DAY_NAMES: Record<number, string> = {
  1: "Monday",
  2: "Tuesday",
  3: "Wednesday",
  4: "Thursday",
  5: "Friday",
  6: "Saturday",
  7: "Sunday",
};

const SHORT_DAY_NAMES: Record<number, string> = {
  1: "Mon",
  2: "Tue",
  3: "Wed",
  4: "Thu",
  5: "Fri",
  6: "Sat",
  7: "Sun",
};

const DEFAULT_START = "10:00";
const DEFAULT_END = "19:00";

function normalizeHm(time: string): string {
  return time.slice(0, 5);
}

function toMinutes(time: string): number | null {
  if (!/^\d{2}:\d{2}$/.test(time)) {
    return null;
  }
  const [hStr, mStr] = time.split(":");
  const h = Number(hStr);
  const m = Number(mStr);
  if (h < 0 || h > 23 || m < 0 || m > 59) {
    return null;
  }
  return h * 60 + m;
}

function isFiveMinuteStep(time: string): boolean {
  const mins = toMinutes(time);
  return mins !== null && mins % 5 === 0;
}

/** Converts 7 daily shifts (with breaks) into flat working-hour blocks for PUT /hours. */
export function shiftsToBlocks(days: DayShift[]): HoursBlock[] {
  const blocks: HoursBlock[] = [];
  for (const day of days) {
    if (!day.working) {
      continue;
    }
    const sortedBreaks = [...day.breaks].sort((a, b) =>
      a.start.localeCompare(b.start),
    );
    let cursor = normalizeHm(day.start);
    const shiftEnd = normalizeHm(day.end);
    for (const brk of sortedBreaks) {
      const bStart = normalizeHm(brk.start);
      const bEnd = normalizeHm(brk.end);
      if (cursor < bStart) {
        blocks.push({ dayOfWeek: day.day, start: cursor, end: bStart });
      }
      if (bEnd > cursor) {
        cursor = bEnd;
      }
    }
    if (cursor < shiftEnd) {
      blocks.push({ dayOfWeek: day.day, start: cursor, end: shiftEnd });
    }
  }
  return blocks;
}

/** Converts flat working-hour blocks into all 7 DayShift entries (gaps become breaks). */
export function blocksToShifts(blocks: HoursBlock[]): DayShift[] {
  const byDay = new Map<number, HoursBlock[]>();
  for (const block of blocks) {
    const list = byDay.get(block.dayOfWeek) ?? [];
    list.push({
      dayOfWeek: block.dayOfWeek,
      start: normalizeHm(block.start),
      end: normalizeHm(block.end),
    });
    byDay.set(block.dayOfWeek, list);
  }

  return [1, 2, 3, 4, 5, 6, 7].map((day) => {
    const dayBlocks = (byDay.get(day) ?? []).sort((a, b) =>
      a.start.localeCompare(b.start),
    );
    if (dayBlocks.length === 0) {
      return {
        day,
        working: false,
        start: DEFAULT_START,
        end: DEFAULT_END,
        breaks: [],
      };
    }
    const breaks: ShiftBreak[] = [];
    for (let i = 0; i < dayBlocks.length - 1; i++) {
      if (dayBlocks[i].end < dayBlocks[i + 1].start) {
        breaks.push({
          start: dayBlocks[i].end,
          end: dayBlocks[i + 1].start,
        });
      }
    }
    return {
      day,
      working: true,
      start: dayBlocks[0].start,
      end: dayBlocks[dayBlocks.length - 1].end,
      breaks,
    };
  });
}

/** Validates one day's shift and breaks; returns a human-readable error or null. */
export function validateShift(day: DayShift): string | null {
  if (!day.working) {
    return null;
  }
  const dayName = DAY_NAMES[day.day] ?? `Day ${day.day}`;
  const start = normalizeHm(day.start);
  const end = normalizeHm(day.end);
  if (!isFiveMinuteStep(start) || !isFiveMinuteStep(end)) {
    return `${dayName}: times must be on 5-minute steps.`;
  }
  const startMin = toMinutes(start);
  const endMin = toMinutes(end);
  if (startMin === null || endMin === null || startMin >= endMin) {
    return `${dayName}: shift end must be after start.`;
  }

  const parsedBreaks: { startMin: number; endMin: number }[] = [];
  for (const brk of day.breaks) {
    const bStart = normalizeHm(brk.start);
    const bEnd = normalizeHm(brk.end);
    if (!isFiveMinuteStep(bStart) || !isFiveMinuteStep(bEnd)) {
      return `${dayName}: break times must be on 5-minute steps.`;
    }
    const bStartMin = toMinutes(bStart);
    const bEndMin = toMinutes(bEnd);
    if (bStartMin === null || bEndMin === null || bStartMin >= bEndMin) {
      return `${dayName}: break end must be after start.`;
    }
    if (bStartMin <= startMin || bEndMin >= endMin) {
      return `${dayName}: breaks must fall inside the shift.`;
    }
    parsedBreaks.push({ startMin: bStartMin, endMin: bEndMin });
  }

  parsedBreaks.sort((a, b) => a.startMin - b.startMin);
  for (let i = 0; i < parsedBreaks.length - 1; i++) {
    if (parsedBreaks[i].endMin > parsedBreaks[i + 1].startMin) {
      return `${dayName}: breaks cannot overlap.`;
    }
  }
  return null;
}

/** Summarizes working days such as "Works Mon–Sat" or "No hours set". */
export function summarizeSchedule(blocks: HoursBlock[]): string {
  const days = Array.from(new Set(blocks.map((b) => b.dayOfWeek))).sort(
    (a, b) => a - b,
  );
  if (days.length === 0) {
    return "No hours set";
  }
  const contiguous =
    days.length >= 2 && days[days.length - 1] - days[0] === days.length - 1;
  if (contiguous) {
    return `Works ${SHORT_DAY_NAMES[days[0]]}–${SHORT_DAY_NAMES[days[days.length - 1]]}`;
  }
  return `Works ${days.map((d) => SHORT_DAY_NAMES[d]).join(", ")}`;
}
