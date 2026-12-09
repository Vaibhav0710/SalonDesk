import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { apiFetch } from "./client";
import type { ServiceResponse } from "./services";

export interface PublicStylist {
  id: string;
  name: string;
  serviceIds: string[];
}

export interface PublicSalonResponse {
  name: string;
  phone: string;
  address: string | null;
  timezone: string;
  bookingWindowDays: number;
  services: ServiceResponse[];
  stylists: PublicStylist[];
}

export interface FreeSlot {
  time: string;
  startsAt: string;
  staffIds: string[];
}

export interface AvailabilityResponse {
  date: string;
  durationMin: number;
  slots: FreeSlot[];
}

export interface CreateBookingRequest {
  serviceIds: string[];
  staffId?: string;
  date: string;
  time: string;
  customerName: string;
  phone: string;
  notes?: string;
}

export interface BookedService {
  name: string;
  pricePaise: number;
  durationMin: number;
}

export interface BookingConfirmation {
  salonName: string;
  status: string;
  date: string;
  time: string;
  startsAt: string;
  endsAt: string;
  stylistName: string;
  services: BookedService[];
  totalPaise: number;
  manageToken: string;
}

export interface BookingView {
  salonName: string;
  salonPhone: string;
  salonAddress: string | null;
  status: string;
  date: string;
  time: string;
  startsAt: string;
  endsAt: string;
  stylistName: string;
  services: BookedService[];
  totalPaise: number;
  canCancel: boolean;
}

export function usePublicSalon(slug: string) {
  return useQuery({
    queryKey: ["public", "salon", slug],
    queryFn: () => apiFetch<PublicSalonResponse>(`/api/public/salons/${slug}`),
    enabled: Boolean(slug),
  });
}

export function useAvailability(
  slug: string,
  date: string | null,
  serviceIds: string[],
  staffId: string | null,
  enabled: boolean,
) {
  const servicesParam = serviceIds.join(",");
  return useQuery({
    queryKey: ["public", "availability", slug, date, servicesParam, staffId],
    queryFn: () => {
      const params = new URLSearchParams({
        date: date ?? "",
        services: servicesParam,
      });
      if (staffId) {
        params.set("staff", staffId);
      }
      return apiFetch<AvailabilityResponse>(
        `/api/public/salons/${slug}/availability?${params.toString()}`,
      );
    },
    enabled: enabled && Boolean(slug) && Boolean(date) && serviceIds.length > 0,
  });
}

export function useCreateBooking(slug: string) {
  return useMutation({
    mutationFn: (body: CreateBookingRequest) =>
      apiFetch<BookingConfirmation>(`/api/public/salons/${slug}/bookings`, {
        method: "POST",
        body: JSON.stringify(body),
      }),
  });
}

export function useBookingView(token: string) {
  return useQuery({
    queryKey: ["public", "booking", token],
    queryFn: () => apiFetch<BookingView>(`/api/public/bookings/${token}`),
    enabled: Boolean(token),
  });
}

export function useCancelBooking(token: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () =>
      apiFetch<BookingView>(`/api/public/bookings/${token}/cancel`, {
        method: "POST",
      }),
    onSuccess: (updated) => {
      queryClient.setQueryData(["public", "booking", token], updated);
    },
  });
}
