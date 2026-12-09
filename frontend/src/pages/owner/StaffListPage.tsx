import { Link } from "react-router-dom";
import { ApiError } from "../../api/client";
import { useStaffList } from "../../api/staff";
import { summarizeSchedule } from "../../lib/shifts";
import { OwnerNav } from "./OwnerNav";
import styles from "./owner.module.css";

export function StaffListPage() {
  const staffQuery = useStaffList();

  return (
    <main className={styles.page}>
      <div className={styles.container}>
        <OwnerNav active="staff" />

        <header className={styles.header}>
          <div>
            <p className={styles.brand}>SalonDesk</p>
            <h1 className={styles.title}>Staff</h1>
          </div>
          <Link to="/app/staff/new" className={styles.buttonPrimary}>
            Add stylist
          </Link>
        </header>

        {staffQuery.isLoading && (
          <p className={styles.subtitle}>Loading staff...</p>
        )}

        {staffQuery.error && (
          <div role="alert" className={styles.alertError}>
            {staffQuery.error instanceof ApiError
              ? staffQuery.error.message
              : "Could not load staff. Please try again."}
          </div>
        )}

        {staffQuery.data && staffQuery.data.length === 0 && (
          <section className={styles.card}>
            <p className={styles.subtitle}>
              No stylists yet. Add your first stylist to start taking bookings.
            </p>
          </section>
        )}

        {staffQuery.data && staffQuery.data.length > 0 && (
          <ul className={styles.list}>
            {staffQuery.data.map((member) => (
              <li key={member.id} className={styles.card}>
                <div className={styles.serviceRow}>
                  <div className={styles.serviceTop}>
                    <div>
                      <div className={styles.serviceName}>{member.name}</div>
                      <div className={styles.serviceMeta}>
                        <span>
                          {member.serviceIds.length}{" "}
                          {member.serviceIds.length === 1
                            ? "service"
                            : "services"}
                        </span>
                        <span>{summarizeSchedule(member.weeklyHours)}</span>
                      </div>
                    </div>
                    <span
                      className={
                        member.active
                          ? styles.badgeActive
                          : styles.badgeInactive
                      }
                    >
                      {member.active ? "Active" : "Inactive"}
                    </span>
                  </div>

                  <div className={styles.actions}>
                    <Link
                      to={`/app/staff/${member.id}`}
                      className={styles.buttonSecondary}
                    >
                      Edit
                    </Link>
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
