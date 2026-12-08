import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { apiFetch } from "./client";

export interface ServiceResponse {
  id: string;
  name: string;
  category: string | null;
  pricePaise: number;
  durationMin: number;
  active: boolean;
}

export interface ServiceRequest {
  name: string;
  category: string | null;
  priceRupees: number;
  durationMin: number;
}

export const SERVICES_QUERY_KEY = ["owner", "services"] as const;

export function useServices() {
  return useQuery({
    queryKey: SERVICES_QUERY_KEY,
    queryFn: () => apiFetch<ServiceResponse[]>("/api/owner/services"),
  });
}

export function useCreateService() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: ServiceRequest) =>
      apiFetch<ServiceResponse>("/api/owner/services", {
        method: "POST",
        body: JSON.stringify(body),
      }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: SERVICES_QUERY_KEY }),
  });
}

export function useUpdateService() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, body }: { id: string; body: ServiceRequest }) =>
      apiFetch<ServiceResponse>(`/api/owner/services/${id}`, {
        method: "PUT",
        body: JSON.stringify(body),
      }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: SERVICES_QUERY_KEY }),
  });
}

export function useDeactivateService() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: string) =>
      apiFetch<ServiceResponse>(`/api/owner/services/${id}/deactivate`, {
        method: "POST",
      }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: SERVICES_QUERY_KEY }),
  });
}

export function useActivateService() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: string) =>
      apiFetch<ServiceResponse>(`/api/owner/services/${id}/activate`, {
        method: "POST",
      }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: SERVICES_QUERY_KEY }),
  });
}
