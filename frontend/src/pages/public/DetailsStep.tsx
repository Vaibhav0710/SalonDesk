import { useState, type FormEvent } from "react";
import type { FreeSlot } from "../../api/publicBooking";
import type { ServiceResponse } from "../../api/services";
import {
  formatDay,
  formatDuration,
  formatRupees,
  formatTime,
} from "../../lib/format";
import styles from "./public.module.css";

interface DetailsStepProps {
  services: ServiceResponse[];
  stylistName: string;
  date: string;
  slot: FreeSlot;
  timezone: string;
  submitting: boolean;
  errorMessage: string | null;
  onSubmit: (details: {
    customerName: string;
    phone: string;
    notes: string;
  }) => void;
  onBack: () => void;
}

export function DetailsStep({
  services,
  stylistName,
  date,
  slot,
  timezone,
  submitting,
  errorMessage,
  onSubmit,
  onBack,
}: DetailsStepProps) {
  const [customerName, setCustomerName] = useState("");
  const [phone, setPhone] = useState("");
  const [notes, setNotes] = useState("");

  const totalPaise = services.reduce((sum, s) => sum + s.pricePaise, 0);
  const totalDuration = services.reduce((sum, s) => sum + s.durationMin, 0);

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    onSubmit({
      customerName: customerName.trim(),
      phone: phone.trim(),
      notes: notes.trim(),
    });
  };

  return (
    <section className={styles.card}>
      <div className={styles.stepBar}>
        <h2 className={styles.stepTitle}>Your details</h2>
        <button type="button" className={styles.buttonSecondary} onClick={onBack}>
          Back
        </button>
      </div>

      <div className={styles.meta}>
        <div>
          {services.map((s) => s.name).join(" + ")} ·{" "}
          {formatDuration(totalDuration)}
        </div>
        <div>
          {stylistName} · {formatDay(date)},{" "}
          {formatTime(slot.startsAt, timezone)}
        </div>
        <div className={styles.optionName}>{formatRupees(totalPaise)}</div>
      </div>

      {errorMessage && (
        <div role="alert" className={styles.alertError}>
          {errorMessage}
        </div>
      )}

      <form className={styles.form} onSubmit={handleSubmit}>
        <div className={styles.field}>
          <label htmlFor="customer-name" className={styles.label}>
            Your name
          </label>
          <input
            id="customer-name"
            type="text"
            required
            maxLength={80}
            className={styles.input}
            value={customerName}
            onChange={(e) => setCustomerName(e.target.value)}
          />
        </div>

        <div className={styles.field}>
          <label htmlFor="customer-phone" className={styles.label}>
            Mobile number
          </label>
          <div className={styles.phoneWrap}>
            <span className={styles.phonePrefix}>+91</span>
            <input
              id="customer-phone"
              type="tel"
              inputMode="numeric"
              maxLength={10}
              pattern="[6-9][0-9]{9}"
              required
              className={`${styles.input} ${styles.phoneInput}`}
              value={phone}
              onChange={(e) =>
                setPhone(e.target.value.replace(/\D/g, "").slice(0, 10))
              }
            />
          </div>
        </div>

        <div className={styles.field}>
          <label htmlFor="customer-notes" className={styles.label}>
            Notes (optional)
          </label>
          <input
            id="customer-notes"
            type="text"
            maxLength={300}
            className={styles.input}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
          />
        </div>

        <button
          type="submit"
          className={styles.buttonPrimary}
          disabled={submitting}
        >
          {submitting ? "Booking..." : "Confirm booking"}
        </button>
      </form>
    </section>
  );
}
