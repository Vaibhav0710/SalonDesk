import { useState } from "react";
import { ApiError } from "../../api/client";
import { useSetStaffHours } from "../../api/staff";
import {
  blocksToShifts,
  DAY_NAMES,
  shiftsToBlocks,
  validateShift,
  type DayShift,
  type HoursBlock,
} from "../../lib/shifts";
import styles from "./owner.module.css";

interface StaffShiftsCardProps {
  staffId: string;
  initialHours: HoursBlock[];
}

export function StaffShiftsCard({
  staffId,
  initialHours,
}: StaffShiftsCardProps) {
  const setHours = useSetStaffHours(staffId);
  const [days, setDays] = useState<DayShift[]>(() =>
    blocksToShifts(initialHours),
  );
  const [statusMessage, setStatusMessage] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const updateDay = (dayNum: number, updater: (prev: DayShift) => DayShift) => {
    setStatusMessage(null);
    setErrorMessage(null);
    setDays((prev) => prev.map((d) => (d.day === dayNum ? updater(d) : d)));
  };

  const copyMondayToAllWorking = () => {
    setStatusMessage(null);
    setErrorMessage(null);
    const monday = days.find((d) => d.day === 1);
    if (!monday) {
      return;
    }
    setDays((prev) =>
      prev.map((d) =>
        d.day !== 1 && d.working
          ? {
              ...d,
              start: monday.start,
              end: monday.end,
              breaks: monday.breaks.map((b) => ({ ...b })),
            }
          : d,
      ),
    );
  };

  const handleSave = async () => {
    setStatusMessage(null);
    setErrorMessage(null);
    for (const day of days) {
      const err = validateShift(day);
      if (err) {
        setErrorMessage(err);
        return;
      }
    }
    try {
      await setHours.mutateAsync(shiftsToBlocks(days));
      setStatusMessage("Hours saved.");
    } catch (err) {
      setErrorMessage(
        err instanceof ApiError
          ? err.message
          : "Could not save working hours. Please try again.",
      );
    }
  };

  return (
    <section className={styles.card}>
      <div className={styles.header}>
        <h2 className={styles.serviceName}>Weekly shift</h2>
        <button
          type="button"
          className={styles.buttonSecondary}
          onClick={copyMondayToAllWorking}
        >
          Copy Monday to all working days
        </button>
      </div>

      {errorMessage && (
        <div role="alert" className={styles.alertError}>
          {errorMessage}
        </div>
      )}
      {statusMessage && (
        <div role="status" className={styles.alertSuccess}>
          {statusMessage}
        </div>
      )}

      <div className={styles.list}>
        {days.map((day) => (
          <div
            key={day.day}
            data-testid={`shift-day-${day.day}`}
            className={styles.shiftDay}
          >
            <div className={styles.shiftHeader}>
              <span className={styles.label}>{DAY_NAMES[day.day]}</span>
              <label className={styles.checkRow}>
                <input
                  type="checkbox"
                  className={styles.checkbox}
                  checked={day.working}
                  onChange={(e) =>
                    updateDay(day.day, (d) => ({
                      ...d,
                      working: e.target.checked,
                    }))
                  }
                />
                <span>Working</span>
              </label>
            </div>

            {day.working && (
              <>
                <div className={styles.timeRow}>
                  <div className={styles.field}>
                    <label
                      htmlFor={`shift-start-${day.day}`}
                      className={styles.subtitle}
                    >
                      Start
                    </label>
                    <input
                      id={`shift-start-${day.day}`}
                      type="time"
                      step={300}
                      className={styles.input}
                      value={day.start}
                      onChange={(e) =>
                        updateDay(day.day, (d) => ({
                          ...d,
                          start: e.target.value,
                        }))
                      }
                    />
                  </div>
                  <div className={styles.field}>
                    <label
                      htmlFor={`shift-end-${day.day}`}
                      className={styles.subtitle}
                    >
                      End
                    </label>
                    <input
                      id={`shift-end-${day.day}`}
                      type="time"
                      step={300}
                      className={styles.input}
                      value={day.end}
                      onChange={(e) =>
                        updateDay(day.day, (d) => ({
                          ...d,
                          end: e.target.value,
                        }))
                      }
                    />
                  </div>
                </div>

                {day.breaks.map((brk, idx) => (
                  <div key={idx} className={styles.breakRow}>
                    <div className={styles.field}>
                      <label
                        htmlFor={`break-start-${day.day}-${idx}`}
                        className={styles.subtitle}
                      >
                        Break start
                      </label>
                      <input
                        id={`break-start-${day.day}-${idx}`}
                        type="time"
                        step={300}
                        className={styles.input}
                        value={brk.start}
                        onChange={(e) =>
                          updateDay(day.day, (d) => ({
                            ...d,
                            breaks: d.breaks.map((b, bIdx) =>
                              bIdx === idx
                                ? { ...b, start: e.target.value }
                                : b,
                            ),
                          }))
                        }
                      />
                    </div>
                    <div className={styles.field}>
                      <label
                        htmlFor={`break-end-${day.day}-${idx}`}
                        className={styles.subtitle}
                      >
                        Break end
                      </label>
                      <input
                        id={`break-end-${day.day}-${idx}`}
                        type="time"
                        step={300}
                        className={styles.input}
                        value={brk.end}
                        onChange={(e) =>
                          updateDay(day.day, (d) => ({
                            ...d,
                            breaks: d.breaks.map((b, bIdx) =>
                              bIdx === idx ? { ...b, end: e.target.value } : b,
                            ),
                          }))
                        }
                      />
                    </div>
                    <button
                      type="button"
                      className={styles.buttonSecondary}
                      onClick={() =>
                        updateDay(day.day, (d) => ({
                          ...d,
                          breaks: d.breaks.filter((_, bIdx) => bIdx !== idx),
                        }))
                      }
                    >
                      Remove
                    </button>
                  </div>
                ))}

                <div>
                  <button
                    type="button"
                    className={styles.buttonSecondary}
                    onClick={() =>
                      updateDay(day.day, (d) => ({
                        ...d,
                        breaks: [...d.breaks, { start: "13:00", end: "14:00" }],
                      }))
                    }
                  >
                    Add break
                  </button>
                </div>
              </>
            )}
          </div>
        ))}
      </div>

      <div>
        <button
          type="button"
          className={styles.buttonPrimary}
          disabled={setHours.isPending}
          onClick={handleSave}
        >
          {setHours.isPending ? "Saving..." : "Save shift"}
        </button>
      </div>
    </section>
  );
}
