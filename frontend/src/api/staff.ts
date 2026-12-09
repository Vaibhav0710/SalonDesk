import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import type { HoursBlock } from "../lib/shifts";
import { apiFetch } from "./client";

export interface StaffResponse {
  id: string;
  name: string;
  phone: string | null;
  active: boolean;
  displayOrder: number;
  serviceIds: string[];
  weeklyHours: HoursBlock[];
  hasLogin: boolean;
}

export interface StaffRequest {
  name: string;
  phone: string | null;
  active: boolean;
  displayOrder: number;
}

export interface TimeOffRequest {
  startsAt: string;
  endsAt: string;
  reason: string | null;
}

export interface TimeOffResponse {
  id: string;
  startsAt: string;
  endsAt: string;
  reason: string | null;
}

export const STAFF_LIST_KEY = ["owner", "staff"] as const;

export function useStaffList() {
  return useQuery({
    queryKey: STAFF_LIST_KEY,
    queryFn: () => apiFetch<StaffResponse[]>("/api/owner/staff"),
  });
}

export function useStaff(id: string) {
  return useQuery({
    queryKey: ["owner", "staff", id],
    queryFn: () => apiFetch<StaffResponse>(`/api/owner/staff/${id}`),
    enabled: Boolean(id),
  });
}

export function useCreateStaff() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: StaffRequest) =>
      apiFetch<StaffResponse>("/api/owner/staff", {
        method: "POST",
        body: JSON.stringify(body),
      }),
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: STAFF_LIST_KEY }),
  });
}

export function useUpdateStaff(id: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: StaffRequest) =>
      apiFetch<StaffResponse>(`/api/owner/staff/${id}`, {
        method: "PUT",
        body: JSON.stringify(body),
      }),
    onSuccess: (updated) => {
      queryClient.setQueryData(["owner", "staff", id], updated);
      void queryClient.invalidateQueries({ queryKey: STAFF_LIST_KEY });
    },
  });
}

export function useSetStaffServices(id: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (serviceIds: string[]) =>
      apiFetch<StaffResponse>(`/api/owner/staff/${id}/services`, {
        method: "PUT",
        body: JSON.stringify(serviceIds),
      }),
    onSuccess: (updated) => {
      queryClient.setQueryData(["owner", "staff", id], updated);
      void queryClient.invalidateQueries({ queryKey: STAFF_LIST_KEY });
    },
  });
}

export function useSetStaffHours(id: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (blocks: HoursBlock[]) =>
      apiFetch<StaffResponse>(`/api/owner/staff/${id}/hours`, {
        method: "PUT",
        body: JSON.stringify({ blocks }),
      }),
    onSuccess: (updated) => {
      queryClient.setQueryData(["owner", "staff", id], updated);
      void queryClient.invalidateQueries({ queryKey: STAFF_LIST_KEY });
    },
  });
}

export function useStaffTimeOff(id: string) {
  return useQuery({
    queryKey: ["owner", "staff", id, "time-off"],
    queryFn: () =>
      apiFetch<TimeOffResponse[]>(`/api/owner/staff/${id}/time-off`),
    enabled: Boolean(id),
  });
}

export function useAddTimeOff(id: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: TimeOffRequest) =>
      apiFetch<TimeOffResponse>(`/api/owner/staff/${id}/time-off`, {
        method: "POST",
        body: JSON.stringify(body),
      }),
    onSuccess: () =>
      queryClient.invalidateQueries({
        queryKey: ["owner", "staff", id, "time-off"],
      }),
  });
}

export function useDeleteTimeOff(id: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (timeOffId: string) =>
      apiFetch<void>(`/api/owner/staff/${id}/time-off/${timeOffId}`, {
        method: "DELETE",
      }),
    onSuccess: () =>
      queryClient.invalidateQueries({
        queryKey: ["owner", "staff", id, "time-off"],
      }),
  });
}
