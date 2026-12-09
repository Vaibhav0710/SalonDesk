import { Link, useNavigate, useParams } from "react-router-dom";
import { ApiError } from "../../api/client";
import { useServices } from "../../api/services";
import {
  useCreateStaff,
  useStaff,
  useUpdateStaff,
  type StaffRequest,
} from "../../api/staff";
import { OwnerNav } from "./OwnerNav";
import { StaffDetailsCard } from "./StaffDetailsCard";
import { StaffLeaveCard } from "./StaffLeaveCard";
import { StaffServicesCard } from "./StaffServicesCard";
import { StaffShiftsCard } from "./StaffShiftsCard";
import styles from "./owner.module.css";

export function StaffEditPage() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const isNew = !id;

  const staffQuery = useStaff(id ?? "");
  const servicesQuery = useServices();
  const createStaff = useCreateStaff();
  const updateStaff = useUpdateStaff(id ?? "");

  const handleSaveDetails = async (body: StaffRequest) => {
    if (isNew) {
      const created = await createStaff.mutateAsync(body);
      navigate(`/app/staff/${created.id}`, { replace: true });
      return;
    }
    await updateStaff.mutateAsync(body);
  };

  return (
    <main className={styles.page}>
      <div className={styles.container}>
        <OwnerNav active="staff" />

        <header className={styles.header}>
          <div>
            <p className={styles.brand}>SalonDesk</p>
            <h1 className={styles.title}>
              {isNew ? "New stylist" : (staffQuery.data?.name ?? "Edit stylist")}
            </h1>
          </div>
          <Link to="/app/staff" className={styles.buttonSecondary}>
            Back to staff
          </Link>
        </header>

        {!isNew && staffQuery.isLoading && (
          <p className={styles.subtitle}>Loading stylist...</p>
        )}

        {!isNew && staffQuery.error && (
          <div role="alert" className={styles.alertError}>
            {staffQuery.error instanceof ApiError
              ? staffQuery.error.message
              : "Could not load stylist."}
          </div>
        )}

        {(isNew || staffQuery.data) && (
          <StaffDetailsCard
            staff={isNew ? null : (staffQuery.data ?? null)}
            saving={createStaff.isPending || updateStaff.isPending}
            onSave={handleSaveDetails}
          />
        )}

        {!isNew && staffQuery.data && (
          <>
            <StaffServicesCard
              staffId={staffQuery.data.id}
              initialServiceIds={staffQuery.data.serviceIds}
              services={servicesQuery.data ?? []}
            />
            <StaffShiftsCard
              staffId={staffQuery.data.id}
              initialHours={staffQuery.data.weeklyHours}
            />
            <StaffLeaveCard staffId={staffQuery.data.id} />
          </>
        )}
      </div>
    </main>
  );
}
