import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { HttpResponse, http } from "msw";
import { setupServer } from "msw/node";
import { MemoryRouter } from "react-router-dom";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import { AppRoutes } from "./App";
import { clearCsrfToken } from "./api/client";

const server = setupServer(
  http.get("/api/auth/csrf", () =>
    HttpResponse.json({ headerName: "X-XSRF-TOKEN", token: "csrf-1" }),
  ),
);

beforeAll(() => server.listen({ onUnhandledFrame: "error" }));
afterEach(() => {
  server.resetHandlers();
  clearCsrfToken();
});
afterAll(() => server.close());

function renderApp(initialPath: string) {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={[initialPath]}>
        <AppRoutes />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe("App route guards", () => {
  it("redirects to /app/login when /api/auth/me returns 401", async () => {
    server.use(
      http.get("/api/auth/me", () =>
        HttpResponse.json(
          { code: "UNAUTHENTICATED", message: "Please log in." },
          { status: 401 },
        ),
      ),
    );

    renderApp("/app/services");

    expect(
      await screen.findByRole("heading", { name: /owner sign in/i }),
    ).toBeInTheDocument();
  });

  it("redirects to /app/password when mustChangePassword is true and lets owner update password", async () => {
    let mustChangePassword = true;
    server.use(
      http.get("/api/auth/me", () =>
        HttpResponse.json({
          userId: "u1",
          email: "owner@salon.test",
          fullName: "Priya",
          platformAdmin: false,
          mustChangePassword,
          salonId: "s1",
          role: "OWNER",
        }),
      ),
      http.post("/api/auth/password", () => {
        mustChangePassword = false;
        return new HttpResponse(null, { status: 204 });
      }),
      http.get("/api/owner/services", () => HttpResponse.json([])),
    );

    const user = userEvent.setup();
    renderApp("/app/services");

    expect(
      await screen.findByRole("heading", { name: /change password/i }),
    ).toBeInTheDocument();

    await user.type(screen.getByLabelText(/current password/i), "temp-password-1");
    await user.type(screen.getByLabelText(/^new password$/i), "new-strong-password-1");
    await user.type(screen.getByLabelText(/confirm new password/i), "new-strong-password-1");
    await user.click(screen.getByRole("button", { name: /update password/i }));

    await waitFor(() => {
      expect(
        screen.getByRole("heading", { name: /services/i }),
      ).toBeInTheDocument();
    });
  });
});
