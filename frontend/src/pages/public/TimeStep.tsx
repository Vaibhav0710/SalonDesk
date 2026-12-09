import type { FreeSlot } from "../../api/publicBooking";
import { formatDay, formatTime } from "../../lib/format";
import styles from "./public.module.css";

interface TimeStepProps {
  date: string;
  timezone: string;
  slots: FreeSlot[] | undefined;
  isLoading: boolean;
  errorMessage: string | null;
  slotTakenMessage: string | null;
  selectedTime: string | null;
  onSelect: (slot: FreeSlot) => void;
  onBack: () => void;
}

export function TimeStep({
  date,
  timezone,
  slots,
  isLoading,
  errorMessage,
  slotTakenMessage,
  selectedTime,
  onSelect,
  onBack,
}: TimeStepProps) {
  return (
    <section className={styles.card}>
      <div className={styles.stepBar}>
        <div>
          <h2 className={styles.stepTitle}>Choose time</h2>
          <p className={styles.meta}>{formatDay(date)}</p>
        </div>
        <button type="button" className={styles.buttonSecondary} onClick={onBack}>
          Back
        </button>
      </div>

      {slotTakenMessage && (
        <div role="alert" className={styles.alertError}>
          {slotTakenMessage}
        </div>
      )}

      {errorMessage && (
        <div role="alert" className={styles.alertError}>
          {errorMessage}
        </div>
      )}

      {isLoading && <p className={styles.meta}>Finding free times...</p>}

      {!isLoading && !errorMessage && slots && slots.length === 0 && (
        <div>
          <p className={styles.meta}>No free times this day. Try another day.</p>
          <div style={{ marginTop: "var(--space-3)" }}>
            <button
              type="button"
              className={styles.buttonSecondary}
              onClick={onBack}
            >
              Pick another day
            </button>
          </div>
        </div>
      )}

      {!isLoading && slots && slots.length > 0 && (
        <div className={styles.slotGrid}>
          {slots.map((slot) => (
            <button
              key={slot.time}
              type="button"
              className={`${styles.choiceChip} ${
                selectedTime === slot.time ? styles.choiceChipSelected : ""
              }`}
              onClick={() => onSelect(slot)}
            >
              {formatTime(slot.startsAt, timezone)}
            </button>
          ))}
        </div>
      )}
    </section>
  );
}
