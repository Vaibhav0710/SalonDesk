/** Formats paise in Indian digit grouping, dropping .00 for whole rupee amounts. */
export function formatRupees(paise: number): string {
  const wholePaise = Math.round(paise);
  const hasPaise = wholePaise % 100 !== 0;
  const rupees = wholePaise / 100;
  const formatted = rupees.toLocaleString("en-IN", {
    minimumFractionDigits: hasPaise ? 2 : 0,
    maximumFractionDigits: hasPaise ? 2 : 0,
  });
  return `₹${formatted}`;
}

/** Formats an ISO timestamp into the salon's local 12-hour time such as "4:30 pm". */
export function formatTime(iso: string, tz: string): string {
  const date = new Date(iso);
  const parts = new Intl.DateTimeFormat("en-IN", {
    timeZone: tz,
    hour: "numeric",
    minute: "2-digit",
    hour12: true,
  }).formatToParts(date);

  const hour = parts.find((p) => p.type === "hour")?.value ?? "";
  const minute = parts.find((p) => p.type === "minute")?.value ?? "";
  const period = (parts.find((p) => p.type === "dayPeriod")?.value ?? "").toLowerCase();
  return `${hour}:${minute} ${period}`.trim();
}

/** Formats a salon-local time string ("16:30:00" or "16:30") as "4:30 pm". */
export function formatClockTime(time: string): string {
  const [hourRaw, minuteRaw] = time.split(":");
  const hour24 = Number(hourRaw);
  const minute = (minuteRaw ?? "00").slice(0, 2);
  const period = hour24 >= 12 ? "pm" : "am";
  const hour12 = hour24 % 12 === 0 ? 12 : hour24 % 12;
  return `${hour12}:${minute} ${period}`;
}

/** Formats an ISO date ("2026-12-15") as "Tue 15 Dec". */
export function formatDay(isoDate: string): string {
  const date = new Date(`${isoDate}T00:00:00Z`);
  const parts = new Intl.DateTimeFormat("en-GB", {
    timeZone: "UTC",
    weekday: "short",
    day: "numeric",
    month: "short",
  }).formatToParts(date);

  const weekday = parts.find((p) => p.type === "weekday")?.value ?? "";
  const day = parts.find((p) => p.type === "day")?.value ?? "";
  const month = parts.find((p) => p.type === "month")?.value ?? "";
  return `${weekday} ${day} ${month}`.trim();
}

/** Formats a duration in minutes as "1 h 15 min", "45 min", or "1 h". */
export function formatDuration(min: number): string {
  const hours = Math.floor(min / 60);
  const mins = min % 60;
  if (hours === 0) {
    return `${mins} min`;
  }
  if (mins === 0) {
    return `${hours} h`;
  }
  return `${hours} h ${mins} min`;
}

/** Returns today's ISO date ("YYYY-MM-DD") in the given IANA timezone. */
export function salonTodayIso(tz: string): string {
  return new Intl.DateTimeFormat("en-CA", {
    timeZone: tz,
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).format(new Date());
}

/** Adds whole calendar days to an ISO date ("YYYY-MM-DD") and returns the new ISO date. */
export function addDaysIso(isoDate: string, days: number): string {
  const date = new Date(`${isoDate}T00:00:00Z`);
  date.setUTCDate(date.getUTCDate() + days);
  return date.toISOString().slice(0, 10);
}
