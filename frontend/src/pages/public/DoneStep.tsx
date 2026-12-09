import { useState } from "react";
import { Link } from "react-router-dom";
import type { BookingConfirmation } from "../../api/publicBooking";
import {
  formatClockTime,
  formatDay,
  formatDuration,
  formatRupees,
} from "../../lib/format";
import { StatusBadge } from "./StatusBadge";
import styles from "./public.module.css";

export function DoneStep({ confirmation }: { confirmation: BookingConfirmation }) {
  const [copied, setCopied] = useState(false);
  const managePath = `/b/${confirmation.manageToken}`;
  const manageUrl = `${window.location.origin}${managePath}`;

  const handleCopy = async () => {
    if (navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(manageUrl);
      setCopied(true);
    }
  };

  return (
    <section className={styles.card}>
      <StatusBadge status={confirmation.status} />
      <h2 className={styles.stepTitle}>
        {confirmation.status === "CONFIRMED"
          ? "Booking confirmed"
          : "Booking received"}
      </h2>

      <div className={styles.meta}>
        <div>
          {formatDay(confirmation.date)}, {formatClockTime(confirmation.time)}
        </div>
        <div>With {confirmation.stylistName}</div>
      </div>

      <ul className={styles.list}>
        {confirmation.services.map((svc, idx) => (
          <li key={`${svc.name}-${idx}`} className={styles.summaryBar}>
            <span>
              {svc.name} ({formatDuration(svc.durationMin)})
            </span>
            <span>{formatRupees(svc.pricePaise)}</span>
          </li>
        ))}
      </ul>

      <div className={styles.summaryBar}>
        <span className={styles.optionName}>Total</span>
        <span className={styles.optionPrice}>
          {formatRupees(confirmation.totalPaise)}
        </span>
      </div>

      <div className={styles.field}>
        <p className={styles.label}>Your booking link</p>
        <p className={styles.meta}>
          Keep this link to view or cancel your booking.
        </p>
        <div className={styles.linkBox}>{manageUrl}</div>
      </div>

      <div className={styles.actions}>
        <button
          type="button"
          className={styles.buttonSecondary}
          onClick={handleCopy}
        >
          {copied ? "Copied" : "Copy link"}
        </button>
        <Link to={managePath} className={styles.buttonPrimary}>
          View booking
        </Link>
      </div>
    </section>
  );
}
