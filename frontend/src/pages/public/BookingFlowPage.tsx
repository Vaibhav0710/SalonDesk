import { useState } from "react";
import { useParams } from "react-router-dom";
import { ApiError } from "../../api/client";
import {
  useAvailability,
  useCreateBooking,
  usePublicSalon,
  type BookingConfirmation,
  type FreeSlot,
} from "../../api/publicBooking";
import { DayStep } from "./DayStep";
import { DetailsStep } from "./DetailsStep";
import { DoneStep } from "./DoneStep";
import { ServiceStep } from "./ServiceStep";
import { StylistStep } from "./StylistStep";
import { TimeStep } from "./TimeStep";
import styles from "./public.module.css";

type Step = "services" | "stylist" | "day" | "time" | "details" | "done";

export function BookingFlowPage() {
  const { slug = "" } = useParams<{ slug: string }>();
  const salonQuery = usePublicSalon(slug);
  const createBooking = useCreateBooking(slug);

  const [step, setStep] = useState<Step>("services");
  const [selectedServiceIds, setSelectedServiceIds] = useState<string[]>([]);
  const [selectedStaffId, setSelectedStaffId] = useState<string | null>(null);
  const [selectedDate, setSelectedDate] = useState<string | null>(null);
  const [selectedSlot, setSelectedSlot] = useState<FreeSlot | null>(null);
  const [slotTakenMessage, setSlotTakenMessage] = useState<string | null>(null);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [confirmation, setConfirmation] = useState<BookingConfirmation | null>(
    null,
  );

  const availabilityQuery = useAvailability(
    slug,
    selectedDate,
    selectedServiceIds,
    selectedStaffId,
    step === "time",
  );

  if (salonQuery.isLoading) {
    return (
      <main className={styles.page}>
        <div className={styles.container}>
          <p className={styles.meta}>Loading salon...</p>
        </div>
      </main>
    );
  }

  if (salonQuery.isError || !salonQuery.data) {
    return (
      <main className={styles.page}>
        <div className={styles.container}>
          <div role="alert" className={styles.alertError}>
            {toUserMessage(salonQuery.error, "Salon not found.")}
          </div>
        </div>
      </main>
    );
  }

  const salon = salonQuery.data;
  const selectedServices = salon.services.filter((s) =>
    selectedServiceIds.includes(s.id),
  );
  const eligibleStylists = salon.stylists.filter((stylist) =>
    selectedServiceIds.every((id) => stylist.serviceIds.includes(id)),
  );
  const selectedStylistName =
    selectedStaffId === null
      ? "Any available"
      : (salon.stylists.find((s) => s.id === selectedStaffId)?.name ??
        "Stylist");

  const toggleService = (serviceId: string) => {
    setSelectedServiceIds((prev) =>
      prev.includes(serviceId)
        ? prev.filter((id) => id !== serviceId)
        : prev.length < 5
          ? [...prev, serviceId]
          : prev,
    );
  };

  const handleSelectStylist = (staffId: string | null) => {
    setSelectedStaffId(staffId);
    setSelectedSlot(null);
    setSlotTakenMessage(null);
    setStep("day");
  };

  const handleSelectDay = (isoDate: string) => {
    setSelectedDate(isoDate);
    setSelectedSlot(null);
    setSlotTakenMessage(null);
    setStep("time");
  };

  const handleSelectTime = (slot: FreeSlot) => {
    setSelectedSlot(slot);
    setSlotTakenMessage(null);
    setSubmitError(null);
    setStep("details");
  };

  const handleSubmit = async (details: {
    customerName: string;
    phone: string;
    notes: string;
  }) => {
    if (!selectedDate || !selectedSlot) {
      return;
    }
    setSubmitError(null);
    try {
      const result = await createBooking.mutateAsync({
        serviceIds: selectedServiceIds,
        ...(selectedStaffId ? { staffId: selectedStaffId } : {}),
        date: selectedDate,
        time: selectedSlot.time,
        customerName: details.customerName,
        phone: details.phone,
        ...(details.notes ? { notes: details.notes } : {}),
      });
      setConfirmation(result);
      setStep("done");
    } catch (err) {
      if (err instanceof ApiError && err.code === "SLOT_TAKEN") {
        setSlotTakenMessage(err.message);
        setSelectedSlot(null);
        setStep("time");
        void availabilityQuery.refetch();
        return;
      }
      setSubmitError(
        toUserMessage(err, "Could not create booking. Please try again."),
      );
    }
  };

  return (
    <main className={styles.page}>
      <div className={styles.container}>
        <header className={styles.header}>
          <h1 className={styles.salonName}>{salon.name}</h1>
          <p className={styles.meta}>
            {salon.address ? `${salon.address} · ` : ""}
            {salon.phone}
          </p>
        </header>

        {step === "services" && (
          <ServiceStep
            services={salon.services}
            selectedIds={selectedServiceIds}
            onToggle={toggleService}
            onNext={() => setStep("stylist")}
          />
        )}

        {step === "stylist" && (
          <StylistStep
            stylists={eligibleStylists}
            selectedStaffId={selectedStaffId}
            onSelect={handleSelectStylist}
            onBack={() => setStep("services")}
          />
        )}

        {step === "day" && (
          <DayStep
            timezone={salon.timezone}
            bookingWindowDays={salon.bookingWindowDays}
            selectedDate={selectedDate}
            onSelect={handleSelectDay}
            onBack={() => setStep("stylist")}
          />
        )}

        {step === "time" && selectedDate && (
          <TimeStep
            date={selectedDate}
            timezone={salon.timezone}
            slots={availabilityQuery.data?.slots}
            isLoading={availabilityQuery.isLoading || availabilityQuery.isFetching}
            errorMessage={
              availabilityQuery.error
                ? toUserMessage(
                    availabilityQuery.error,
                    "Could not load free times.",
                  )
                : null
            }
            slotTakenMessage={slotTakenMessage}
            selectedTime={selectedSlot?.time ?? null}
            onSelect={handleSelectTime}
            onBack={() => setStep("day")}
          />
        )}

        {step === "details" && selectedDate && selectedSlot && (
          <DetailsStep
            services={selectedServices}
            stylistName={selectedStylistName}
            date={selectedDate}
            slot={selectedSlot}
            timezone={salon.timezone}
            submitting={createBooking.isPending}
            errorMessage={submitError}
            onSubmit={handleSubmit}
            onBack={() => setStep("time")}
          />
        )}

        {step === "done" && confirmation && (
          <DoneStep confirmation={confirmation} />
        )}
      </div>
    </main>
  );
}

function toUserMessage(error: unknown, fallback: string): string {
  if (error instanceof ApiError) {
    return error.message;
  }
  return fallback;
}
