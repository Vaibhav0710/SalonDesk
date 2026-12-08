import { useState, type FormEvent } from "react";
import { useNavigate } from "react-router-dom";
import { useLogout } from "../../api/auth";
import { ApiError } from "../../api/client";
import {
  useActivateService,
  useCreateService,
  useDeactivateService,
  useServices,
  useUpdateService,
  type ServiceResponse,
} from "../../api/services";
import { formatRupees } from "../../lib/format";
import styles from "./owner.module.css";

interface ServiceFormState {
  name: string;
  category: string;
  priceRupees: string;
  durationMin: string;
}

const EMPTY_FORM: ServiceFormState = {
  name: "",
  category: "",
  priceRupees: "",
  durationMin: "30",
};

export function ServicesPage() {
  const navigate = useNavigate();
  const logout = useLogout();
  const servicesQuery = useServices();
  const createService = useCreateService();
  const updateService = useUpdateService();
  const deactivateService = useDeactivateService();
  const activateService = useActivateService();

  const [formOpen, setFormOpen] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [form, setForm] = useState<ServiceFormState>(EMPTY_FORM);
  const [actionError, setActionError] = useState<string | null>(null);

  const openCreate = () => {
    setEditingId(null);
    setForm(EMPTY_FORM);
    setActionError(null);
    setFormOpen(true);
  };

  const openEdit = (service: ServiceResponse) => {
    setEditingId(service.id);
    setForm({
      name: service.name,
      category: service.category ?? "",
      priceRupees: (service.pricePaise / 100).toString(),
      durationMin: service.durationMin.toString(),
    });
    setActionError(null);
    setFormOpen(true);
  };

  const handleSave = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setActionError(null);
    const body = {
      name: form.name.trim(),
      category: form.category.trim() || null,
      priceRupees: Number(form.priceRupees),
      durationMin: Number(form.durationMin),
    };
    try {
      if (editingId) {
        await updateService.mutateAsync({ id: editingId, body });
      } else {
        await createService.mutateAsync(body);
      }
      setFormOpen(false);
      setEditingId(null);
      setForm(EMPTY_FORM);
    } catch (err) {
      setActionError(toUserMessage(err));
    }
  };

  const handleToggleActive = async (service: ServiceResponse) => {
    setActionError(null);
    try {
      if (service.active) {
        await deactivateService.mutateAsync(service.id);
      } else {
        await activateService.mutateAsync(service.id);
      }
    } catch (err) {
      setActionError(toUserMessage(err));
    }
  };

  const handleLogout = async () => {
    await logout.mutateAsync();
    navigate("/app/login", { replace: true });
  };

  const saving = createService.isPending || updateService.isPending;

  return (
    <main className={styles.page}>
      <div className={styles.container}>
        <header className={styles.header}>
          <div>
            <p className={styles.brand}>SalonDesk</p>
            <h1 className={styles.title}>Services</h1>
          </div>
          <div className={styles.actions}>
            {!formOpen && (
              <button
                type="button"
                className={styles.buttonPrimary}
                onClick={openCreate}
              >
                Add service
              </button>
            )}
            <button
              type="button"
              className={styles.buttonSecondary}
              onClick={handleLogout}
              disabled={logout.isPending}
            >
              Sign out
            </button>
          </div>
        </header>

        {actionError && (
          <div role="alert" className={styles.alertError}>
            {actionError}
          </div>
        )}

        {formOpen && (
          <section className={styles.card}>
            <form className={styles.form} onSubmit={handleSave}>
              <h2 className={styles.serviceName}>
                {editingId ? "Edit service" : "New service"}
              </h2>

              <div className={styles.field}>
                <label htmlFor="service-name" className={styles.label}>
                  Service name
                </label>
                <input
                  id="service-name"
                  type="text"
                  required
                  maxLength={80}
                  className={styles.input}
                  value={form.name}
                  onChange={(e) => setForm({ ...form, name: e.target.value })}
                />
              </div>

              <div className={styles.field}>
                <label htmlFor="service-category" className={styles.label}>
                  Category (optional)
                </label>
                <input
                  id="service-category"
                  type="text"
                  maxLength={80}
                  className={styles.input}
                  value={form.category}
                  onChange={(e) =>
                    setForm({ ...form, category: e.target.value })
                  }
                />
              </div>

              <div className={styles.fieldRow}>
                <div className={styles.field}>
                  <label htmlFor="service-price" className={styles.label}>
                    Price (₹)
                  </label>
                  <input
                    id="service-price"
                    type="number"
                    required
                    min="0"
                    max="100000"
                    step="0.01"
                    className={styles.input}
                    value={form.priceRupees}
                    onChange={(e) =>
                      setForm({ ...form, priceRupees: e.target.value })
                    }
                  />
                </div>

                <div className={styles.field}>
                  <label htmlFor="service-duration" className={styles.label}>
                    Duration (min)
                  </label>
                  <input
                    id="service-duration"
                    type="number"
                    required
                    min="5"
                    max="480"
                    step="5"
                    className={styles.input}
                    value={form.durationMin}
                    onChange={(e) =>
                      setForm({ ...form, durationMin: e.target.value })
                    }
                  />
                </div>
              </div>

              <div className={styles.actions}>
                <button
                  type="submit"
                  className={styles.buttonPrimary}
                  disabled={saving}
                >
                  {saving ? "Saving..." : "Save service"}
                </button>
                <button
                  type="button"
                  className={styles.buttonSecondary}
                  onClick={() => setFormOpen(false)}
                >
                  Cancel
                </button>
              </div>
            </form>
          </section>
        )}

        {servicesQuery.isLoading && (
          <p className={styles.subtitle}>Loading services...</p>
        )}

        {servicesQuery.error && (
          <div role="alert" className={styles.alertError}>
            {toUserMessage(servicesQuery.error)}
          </div>
        )}

        {servicesQuery.data && servicesQuery.data.length === 0 && (
          <section className={styles.card}>
            <p className={styles.subtitle}>
              No services yet. Add your first service to start taking bookings.
            </p>
          </section>
        )}

        {servicesQuery.data && servicesQuery.data.length > 0 && (
          <ul className={styles.list}>
            {servicesQuery.data.map((service) => (
              <li key={service.id} className={styles.card}>
                <div className={styles.serviceRow}>
                  <div className={styles.serviceTop}>
                    <div>
                      <div className={styles.serviceName}>{service.name}</div>
                      <div className={styles.serviceMeta}>
                        {service.category && <span>{service.category}</span>}
                        <span>{service.durationMin} min</span>
                        {!service.active && (
                          <span className={styles.badgeInactive}>Inactive</span>
                        )}
                      </div>
                    </div>
                    <div className={styles.servicePrice}>
                      {formatRupees(service.pricePaise)}
                    </div>
                  </div>

                  <div className={styles.actions}>
                    <button
                      type="button"
                      className={styles.buttonSecondary}
                      onClick={() => openEdit(service)}
                    >
                      Edit
                    </button>
                    <button
                      type="button"
                      className={
                        service.active
                          ? styles.buttonDanger
                          : styles.buttonSecondary
                      }
                      onClick={() => handleToggleActive(service)}
                      disabled={
                        deactivateService.isPending || activateService.isPending
                      }
                    >
                      {service.active ? "Deactivate" : "Activate"}
                    </button>
                  </div>
                </div>
              </li>
            ))}
          </ul>
        )}
      </div>
    </main>
  );
}

function toUserMessage(error: unknown): string {
  if (error instanceof ApiError) {
    return error.message;
  }
  return "Something went wrong. Please try again.";
}
