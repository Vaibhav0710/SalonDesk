import type { PublicStylist } from "../../api/publicBooking";
import styles from "./public.module.css";

interface StylistStepProps {
  stylists: PublicStylist[];
  selectedStaffId: string | null;
  onSelect: (staffId: string | null) => void;
  onBack: () => void;
}

export function StylistStep({
  stylists,
  selectedStaffId,
  onSelect,
  onBack,
}: StylistStepProps) {
  return (
    <section className={styles.card}>
      <div className={styles.stepBar}>
        <h2 className={styles.stepTitle}>Choose stylist</h2>
        <button type="button" className={styles.buttonSecondary} onClick={onBack}>
          Back
        </button>
      </div>

      {stylists.length === 0 ? (
        <p className={styles.meta}>
          No stylist offers all selected services together. Try changing your
          services.
        </p>
      ) : (
        <div className={styles.list}>
          <button
            type="button"
            className={`${styles.stylistButton} ${
              selectedStaffId === null ? styles.stylistButtonSelected : ""
            }`}
            onClick={() => onSelect(null)}
          >
            <span className={styles.avatar}>*</span>
            <span>
              <span className={styles.optionName}>Any available</span>
              <span className={styles.meta} style={{ display: "block" }}>
                Earliest free stylist for your services
              </span>
            </span>
          </button>

          {stylists.map((stylist) => (
            <button
              key={stylist.id}
              type="button"
              className={`${styles.stylistButton} ${
                selectedStaffId === stylist.id ? styles.stylistButtonSelected : ""
              }`}
              onClick={() => onSelect(stylist.id)}
            >
              <span className={styles.avatar}>{initials(stylist.name)}</span>
              <span className={styles.optionName}>{stylist.name}</span>
            </button>
          ))}
        </div>
      )}
    </section>
  );
}

function initials(name: string): string {
  return name
    .trim()
    .split(/\s+/)
    .slice(0, 2)
    .map((part) => part[0]?.toUpperCase() ?? "")
    .join("");
}
