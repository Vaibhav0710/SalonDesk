import { useState } from "react";
import { ApiError } from "../../api/client";
import type { ServiceResponse } from "../../api/services";
import { useSetStaffServices } from "../../api/staff";
import { formatDuration, formatRupees } from "../../lib/format";
import styles from "./owner.module.css";

interface StaffServicesCardProps {
  staffId: string;
  initialServiceIds: string[];
  services: ServiceResponse[];
}

export function StaffServicesCard({
  staffId,
  initialServiceIds,
  services,
}: StaffServicesCardProps) {
  const setStaffServices = useSetStaffServices(staffId);
  const [selectedIds, setSelectedIds] = useState<string[]>(initialServiceIds);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const activeServices = services.filter((s) => s.active);

  const toggle = (serviceId: string) => {
    setStatusMessage(null);
    setSelectedIds((prev) =>
      prev.includes(serviceId)
        ? prev.filter((id) => id !== serviceId)
        : [...prev, serviceId],
    );
  };

  const handleSave = async () => {
    setStatusMessage(null);
    setErrorMessage(null);
    try {
      await setStaffServices.mutateAsync(selectedIds);
      setStatusMessage("Services saved.");
    } catch (err) {
      setErrorMessage(
        err instanceof ApiError
          ? err.message
          : "Could not save services. Please try again.",
      );
    }
  };

  return (
    <section className={styles.card}>
      <h2 className={styles.serviceName}>Services</h2>
      <p className={styles.subtitle}>
        Choose which services this stylist performs.
      </p>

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

      {activeServices.length === 0 ? (
        <p className={styles.subtitle}>
          No active services yet. Add services first.
        </p>
      ) : (
        <ul className={styles.list}>
          {activeServices.map((service) => (
            <li key={service.id}>
              <label className={styles.checkRow}>
                <input
                  type="checkbox"
                  className={styles.checkbox}
                  aria-label={service.name}
                  checked={selectedIds.includes(service.id)}
                  onChange={() => toggle(service.id)}
                />
                <span>
                  {service.name}{" "}
                  <span className={styles.subtitle}>
                    ({formatDuration(service.durationMin)} ·{" "}
                    {formatRupees(service.pricePaise)})
                  </span>
                </span>
              </label>
            </li>
          ))}
        </ul>
      )}

      <div>
        <button
          type="button"
          className={styles.buttonPrimary}
          disabled={setStaffServices.isPending}
          onClick={handleSave}
        >
          {setStaffServices.isPending ? "Saving..." : "Save services"}
        </button>
      </div>
    </section>
  );
}
