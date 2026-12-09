import { useState } from "react";
import { useParams } from "react-router-dom";
import { ApiError } from "../../api/client";
import { useBookingView, useCancelBooking } from "../../api/publicBooking";
import {
  formatClockTime,
  formatDay,
  formatDuration,
  formatRupees,
} from "../../lib/format";
import { StatusBadge } from "./StatusBadge";
import styles from "./public.module.css";

export function ManageBookingPage() {
  const { token = "" } = useParams<{ token: string }>();
  const bookingQuery = useBookingView(token);
  const cancelBooking = useCancelBooking(token);
  const [confirming, setConfirming] = useState(false);
  const [cancelError, setCancelError] = useState<string | null>(null);

  if (bookingQuery.isLoading) {
    return (
      <main className={styles.page}>
        <div className={styles.container}>
          <p className={styles.meta}>Loading booking...</p>
        </div>
      </main>
    );
  }

  if (bookingQuery.isError || !bookingQuery.data) {
    return (
      <main className={styles.page}>
        <div className={styles.container}>
          <div role="alert" className={styles.alertError}>
            {bookingQuery.error instanceof ApiError
              ? bookingQuery.error.message
              : "Booking not found."}
          </div>
        </div>
      </main>
    );
  }

  const booking = bookingQuery.data;

  const handleConfirmCancel = async () => {
    setCancelError(null);
    try {
      await cancelBooking.mutateAsync();
      setConfirming(false);
    } catch (err) {
      setCancelError(
        err instanceof ApiError
          ? err.message
          : "Could not cancel booking. Please call the salon.",
      );
    }
  };

  return (
    <main className={styles.page}>
      <div className={styles.container}>
        <header className={styles.header}>
          <h1 className={styles.salonName}>{booking.salonName}</h1>
          <p className={styles.meta}>
            {booking.salonAddress ? `${booking.salonAddress} · ` : ""}
            {booking.salonPhone}
          </p>
        </header>

        <section className={styles.card}>
          <StatusBadge status={booking.status} />

          <div className={styles.meta}>
            <div className={styles.optionName}>
              {formatDay(booking.date)}, {formatClockTime(booking.time)}
            </div>
            <div>With {booking.stylistName}</div>
          </div>

          <ul className={styles.list}>
            {booking.services.map((svc, idx) => (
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
              {formatRupees(booking.totalPaise)}
            </span>
          </div>

          {cancelError && (
            <div role="alert" className={styles.alertError}>
              {cancelError}
            </div>
          )}

          {booking.canCancel && !confirming && (
            <div>
              <button
                type="button"
                className={styles.buttonDanger}
                onClick={() => setConfirming(true)}
              >
                Cancel booking
              </button>
            </div>
          )}

          {booking.canCancel && confirming && (
            <div className={styles.field}>
              <p className={styles.label}>
                Are you sure you want to cancel this booking?
              </p>
              <div className={styles.actions}>
                <button
                  type="button"
                  className={styles.buttonDanger}
                  disabled={cancelBooking.isPending}
                  onClick={handleConfirmCancel}
                >
                  {cancelBooking.isPending
                    ? "Cancelling..."
                    : "Yes, cancel booking"}
                </button>
                <button
                  type="button"
                  className={styles.buttonSecondary}
                  disabled={cancelBooking.isPending}
                  onClick={() => setConfirming(false)}
                >
                  Keep booking
                </button>
              </div>
            </div>
          )}
        </section>
      </div>
    </main>
  );
}
