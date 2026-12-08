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
