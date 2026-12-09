import styles from "./public.module.css";

const LABELS: Record<string, string> = {
  PENDING: "Pending",
  CONFIRMED: "Confirmed",
  COMPLETED: "Completed",
  NO_SHOW: "No-show",
  CANCELLED: "Cancelled",
  EXPIRED: "Expired",
};

export function StatusBadge({ status }: { status: string }) {
  const label = LABELS[status] ?? status;
  const variant =
    status === "CONFIRMED"
      ? styles.badgeConfirmed
      : status === "COMPLETED"
        ? styles.badgeCompleted
        : status === "PENDING"
          ? styles.badgePending
          : status === "CANCELLED" || status === "NO_SHOW"
            ? styles.badgeDanger
            : styles.badgeMuted;

  return <span className={`${styles.badge} ${variant}`}>{label}</span>;
}
