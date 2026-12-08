import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { apiFetch, clearCsrfToken, fetchCsrfToken } from "./client";

export interface MeResponse {
  userId: string;
  email: string;
  fullName: string;
  platformAdmin: boolean;
  mustChangePassword: boolean;
  salonId: string | null;
  role: "OWNER" | "STAFF" | null;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string;
}

export const ME_QUERY_KEY = ["auth", "me"] as const;

export function useMe() {
  return useQuery({
    queryKey: ME_QUERY_KEY,
    queryFn: () => apiFetch<MeResponse>("/api/auth/me"),
    retry: false,
  });
}

export function useLogin() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: LoginRequest) =>
      apiFetch<MeResponse>("/api/auth/login", {
        method: "POST",
        body: JSON.stringify(body),
      }),
    onSuccess: (me) => {
      queryClient.setQueryData(ME_QUERY_KEY, me);
    },
  });
}

export function useChangePassword() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: ChangePasswordRequest) =>
      apiFetch<void>("/api/auth/password", {
        method: "POST",
        body: JSON.stringify(body),
      }),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ME_QUERY_KEY });
    },
  });
}

export function useLogout() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async () => {
      await apiFetch<void>("/api/auth/logout", { method: "POST" });
      clearCsrfToken();
      await fetchCsrfToken().catch(() => undefined);
    },
    onSuccess: () => {
      queryClient.removeQueries();
    },
  });
}
