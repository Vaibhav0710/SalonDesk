import { addDaysIso, formatDay, salonTodayIso } from "../../lib/format";
import styles from "./public.module.css";

interface DayStepProps {
  timezone: string;
  bookingWindowDays: number;
  selectedDate: string | null;
  onSelect: (isoDate: string) => void;
  onBack: () => void;
}

const MAX_DAY_CHIPS = 14;

export function DayStep({
  timezone,
  bookingWindowDays,
  selectedDate,
  onSelect,
  onBack,
}: DayStepProps) {
  const today = salonTodayIso(timezone);
  const count = Math.min(MAX_DAY_CHIPS, bookingWindowDays + 1);
  const days = Array.from({ length: count }, (_, i) => addDaysIso(today, i));

  return (
    <section className={styles.card}>
      <div className={styles.stepBar}>
        <h2 className={styles.stepTitle}>Choose day</h2>
        <button type="button" className={styles.buttonSecondary} onClick={onBack}>
          Back
        </button>
      </div>

      <div className={styles.chipGrid}>
        {days.map((iso, index) => (
          <button
            key={iso}
            type="button"
            data-testid="day-chip"
            className={`${styles.choiceChip} ${
              selectedDate === iso ? styles.choiceChipSelected : ""
            }`}
            onClick={() => onSelect(iso)}
          >
            {index === 0 ? `Today · ${formatDay(iso)}` : formatDay(iso)}
          </button>
        ))}
      </div>
    </section>
  );
}
