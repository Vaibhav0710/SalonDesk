import { useState, type FormEvent } from "react";
import { ApiError } from "../../api/client";
import {
  useAddTimeOff,
  useDeleteTimeOff,
  useStaffTimeOff,
} from "../../api/staff";
import { formatDay, formatTime } from "../../lib/format";
import styles from "./owner.module.css";

const DEFAULT_SALON_TZ = "Asia/Kolkata";

export function StaffLeaveCard({ staffId }: { staffId: string }) {
  const timeOffQuery = useStaffTimeOff(staffId);
  const addTimeOff = useAddTimeOff(staffId);
  const deleteTimeOff = useDeleteTimeOff(staffId);

  const [startsAt, setStartsAt] = useState("");
  const [endsAt, setEndsAt] = useState("");
  const [reason, setReason] = useState("");
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const handleAdd = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setErrorMessage(null);
    try {
      await addTimeOff.mutateAsync({
        startsAt,
        endsAt,
        reason: reason.trim() || null,
      });
      setStartsAt("");
      setEndsAt("");
      setReason("");
    } catch (err) {
      setErrorMessage(
        err instanceof ApiError
          ? err.message
          : "Could not add leave. Please try again.",
      );
    }
  };

  const handleDelete = async (timeOffId: string) => {
    setErrorMessage(null);
    try {
      await deleteTimeOff.mutateAsync(timeOffId);
    } catch (err) {
      setErrorMessage(
        err instanceof ApiError
          ? err.message
          : "Could not delete leave. Please try again.",
      );
    }
  };

  return (
    <section className={styles.card}>
      <h2 className={styles.serviceName}>Leave</h2>

      {errorMessage && (
        <div role="alert" className={styles.alertError}>
          {errorMessage}
        </div>
      )}

      {timeOffQuery.isLoading && (
        <p className={styles.subtitle}>Loading leave...</p>
      )}

      {timeOffQuery.data && timeOffQuery.data.length === 0 && (
        <p className={styles.subtitle}>No leave scheduled.</p>
      )}

      {timeOffQuery.data && timeOffQuery.data.length > 0 && (
        <ul className={styles.list}>
          {timeOffQuery.data.map((entry) => (
            <li key={entry.id} className={styles.shiftDay}>
              <div className={styles.serviceTop}>
                <div>
                  <div className={styles.label}>
                    {formatLeaveWindow(entry.startsAt, entry.endsAt)}
                  </div>
                  {entry.reason && (
                    <div className={styles.subtitle}>{entry.reason}</div>
                  )}
                </div>
                <button
                  type="button"
                  className={styles.buttonDanger}
                  disabled={deleteTimeOff.isPending}
                  onClick={() => handleDelete(entry.id)}
                >
                  Delete
                </button>
              </div>
            </li>
          ))}
        </ul>
      )}

      <form className={styles.form} onSubmit={handleAdd}>
        <div className={styles.fieldRow}>
          <div className={styles.field}>
            <label htmlFor="leave-from" className={styles.label}>
              Leave from
            </label>
            <input
              id="leave-from"
              type="datetime-local"
              required
              className={styles.input}
              value={startsAt}
              onChange={(e) => setStartsAt(e.target.value)}
            />
          </div>
          <div className={styles.field}>
            <label htmlFor="leave-to" className={styles.label}>
              Leave to
            </label>
            <input
              id="leave-to"
              type="datetime-local"
              required
              className={styles.input}
              value={endsAt}
              onChange={(e) => setEndsAt(e.target.value)}
            />
          </div>
        </div>

        <div className={styles.field}>
          <label htmlFor="leave-reason" className={styles.label}>
            Reason (optional)
          </label>
          <input
            id="leave-reason"
            type="text"
            maxLength={200}
            className={styles.input}
            value={reason}
            onChange={(e) => setReason(e.target.value)}
          />
        </div>

        <div>
          <button
            type="submit"
            className={styles.buttonPrimary}
            disabled={addTimeOff.isPending}
          >
            {addTimeOff.isPending ? "Adding..." : "Add leave"}
          </button>
        </div>
      </form>
    </section>
  );
}

function formatLeaveWindow(startsAt: string, endsAt: string): string {
  const startDate = isoDateInTz(startsAt, DEFAULT_SALON_TZ);
  const endDate = isoDateInTz(endsAt, DEFAULT_SALON_TZ);
  const startStr = `${formatDay(startDate)}, ${formatTime(startsAt, DEFAULT_SALON_TZ)}`;
  const endStr =
    startDate === endDate
      ? formatTime(endsAt, DEFAULT_SALON_TZ)
      : `${formatDay(endDate)}, ${formatTime(endsAt, DEFAULT_SALON_TZ)}`;
  return `${startStr} – ${endStr}`;
}

function isoDateInTz(iso: string, tz: string): string {
  return new Intl.DateTimeFormat("en-CA", {
    timeZone: tz,
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).format(new Date(iso));
}
