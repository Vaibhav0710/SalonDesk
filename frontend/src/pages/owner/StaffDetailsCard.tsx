import { useState, type FormEvent } from "react";
import { ApiError } from "../../api/client";
import type { StaffRequest, StaffResponse } from "../../api/staff";
import styles from "./owner.module.css";

interface StaffDetailsCardProps {
  staff: StaffResponse | null;
  saving: boolean;
  onSave: (body: StaffRequest) => Promise<void>;
}

export function StaffDetailsCard({
  staff,
  saving,
  onSave,
}: StaffDetailsCardProps) {
  const [name, setName] = useState(staff?.name ?? "");
  const [phone, setPhone] = useState(staff?.phone ?? "");
  const [active, setActive] = useState(staff?.active ?? true);
  const [displayOrder, setDisplayOrder] = useState(
    String(staff?.displayOrder ?? 0),
  );
  const [statusMessage, setStatusMessage] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setStatusMessage(null);
    setErrorMessage(null);
    try {
      await onSave({
        name: name.trim(),
        phone: phone.trim() || null,
        active,
        displayOrder: Number(displayOrder) || 0,
      });
      setStatusMessage("Details saved.");
    } catch (err) {
      setErrorMessage(
        err instanceof ApiError
          ? err.message
          : "Could not save details. Please try again.",
      );
    }
  };

  return (
    <section className={styles.card}>
      <h2 className={styles.serviceName}>Details</h2>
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
      <form className={styles.form} onSubmit={handleSubmit}>
        <div className={styles.field}>
          <label htmlFor="staff-name" className={styles.label}>
            Name
          </label>
          <input
            id="staff-name"
            type="text"
            required
            maxLength={100}
            className={styles.input}
            value={name}
            onChange={(e) => setName(e.target.value)}
          />
        </div>

        <div className={styles.fieldRow}>
          <div className={styles.field}>
            <label htmlFor="staff-phone" className={styles.label}>
              Phone (optional)
            </label>
            <input
              id="staff-phone"
              type="tel"
              inputMode="numeric"
              maxLength={10}
              className={styles.input}
              value={phone}
              onChange={(e) =>
                setPhone(e.target.value.replace(/\D/g, "").slice(0, 10))
              }
            />
          </div>

          <div className={styles.field}>
            <label htmlFor="staff-order" className={styles.label}>
              Display order
            </label>
            <input
              id="staff-order"
              type="number"
              min={0}
              className={styles.input}
              value={displayOrder}
              onChange={(e) => setDisplayOrder(e.target.value)}
            />
          </div>
        </div>

        <label className={styles.checkRow}>
          <input
            type="checkbox"
            className={styles.checkbox}
            checked={active}
            onChange={(e) => setActive(e.target.checked)}
          />
          <span>Active (can take bookings)</span>
        </label>

        <div>
          <button
            type="submit"
            className={styles.buttonPrimary}
            disabled={saving}
          >
            {saving ? "Saving..." : staff ? "Save details" : "Create stylist"}
          </button>
        </div>
      </form>
    </section>
  );
}
