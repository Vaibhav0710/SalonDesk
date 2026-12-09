import type { ServiceResponse } from "../../api/services";
import { formatDuration, formatRupees } from "../../lib/format";
import styles from "./public.module.css";

interface ServiceStepProps {
  services: ServiceResponse[];
  selectedIds: string[];
  onToggle: (serviceId: string) => void;
  onNext: () => void;
}

const MAX_SERVICES = 5;

export function ServiceStep({
  services,
  selectedIds,
  onToggle,
  onNext,
}: ServiceStepProps) {
  const selected = services.filter((s) => selectedIds.includes(s.id));
  const totalPaise = selected.reduce((sum, s) => sum + s.pricePaise, 0);
  const totalDuration = selected.reduce((sum, s) => sum + s.durationMin, 0);
  const atLimit = selectedIds.length >= MAX_SERVICES;

  return (
    <section className={styles.card}>
      <h2 className={styles.stepTitle}>Choose services</h2>
      {services.length === 0 ? (
        <p className={styles.meta}>No services available to book right now.</p>
      ) : (
        <ul className={styles.list}>
          {services.map((service) => {
            const checked = selectedIds.includes(service.id);
            const disabled = !checked && atLimit;
            return (
              <li key={service.id}>
                <label
                  className={`${styles.serviceOption} ${
                    checked ? styles.serviceOptionSelected : ""
                  }`}
                >
                  <span className={styles.serviceLeft}>
                    <input
                      type="checkbox"
                      className={styles.checkbox}
                      checked={checked}
                      disabled={disabled}
                      onChange={() => onToggle(service.id)}
                      aria-label={service.name}
                    />
                    <span>
                      <span className={styles.optionName}>{service.name}</span>
                      <span className={styles.meta} style={{ display: "block" }}>
                        {formatDuration(service.durationMin)}
                      </span>
                    </span>
                  </span>
                  <span className={styles.optionPrice}>
                    {formatRupees(service.pricePaise)}
                  </span>
                </label>
              </li>
            );
          })}
        </ul>
      )}

      {atLimit && (
        <p className={styles.meta}>You can book up to 5 services at once.</p>
      )}

      <div className={styles.summaryBar}>
        <div>
          <div className={styles.optionName}>{formatRupees(totalPaise)}</div>
          <div className={styles.meta}>
            {selected.length === 0
              ? "Pick at least 1 service"
              : `${selected.length} selected · ${formatDuration(totalDuration)}`}
          </div>
        </div>
        <button
          type="button"
          className={styles.buttonPrimary}
          disabled={selected.length === 0}
          onClick={onNext}
        >
          Continue
        </button>
      </div>
    </section>
  );
}
