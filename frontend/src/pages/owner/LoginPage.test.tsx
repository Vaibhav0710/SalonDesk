import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { HttpResponse, http } from "msw";
import { setupServer } from "msw/node";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import { clearCsrfToken } from "../../api/client";
import { LoginPage } from "./LoginPage";

const server = setupServer(
  http.get("/api/auth/csrf", () =>
    HttpResponse.json({ headerName: "X-XSRF-TOKEN", token: "csrf-token-1" }),
  ),
);

beforeAll(() => server.listen({ onUnhandledFrame: "error" }));
afterEach(() => {
  server.resetHandlers();
  clearCsrfToken();
});
afterAll(() => server.close());

function renderLogin() {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={["/app/login"]}>
        <Routes>
          <Route path="/app/login" element={<LoginPage />} />
          <Route path="/app/services" element={<div>Services Target</div>} />
          <Route path="/app/password" element={<div>Password Target</div>} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe("LoginPage", () => {
  it("shows the server message on 401 invalid credentials", async () => {
    server.use(
      http.post("/api/auth/login", () =>
        HttpResponse.json(
          { code: "INVALID_CREDENTIALS", message: "Email or password is wrong." },
          { status: 401 },
        ),
      ),
    );

    const user = userEvent.setup();
    renderLogin();

    await user.type(screen.getByLabelText(/email/i), "owner@salon.test");
    await user.type(screen.getByLabelText(/password/i), "wrong-password");
    await user.click(screen.getByRole("button", { name: /sign in/i }));

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Email or password is wrong.",
    );
  });

  it("retries once when CSRF token is invalid and navigates on success", async () => {
    let attempts = 0;
    let csrfCalls = 0;
    server.use(
      http.get("/api/auth/csrf", () => {
        csrfCalls += 1;
        return HttpResponse.json({
          headerName: "X-XSRF-TOKEN",
          token: `csrf-token-${csrfCalls}`,
        });
      }),
      http.post("/api/auth/login", ({ request }) => {
        attempts += 1;
        if (request.headers.get("X-XSRF-TOKEN") === "csrf-token-1") {
          return HttpResponse.json(
            {
              code: "CSRF_TOKEN_INVALID",
              message: "Your session expired. Please reload the page.",
            },
            { status: 403 },
          );
        }
        return HttpResponse.json({
          userId: "u1",
          email: "owner@salon.test",
          fullName: "Priya",
          platformAdmin: false,
          mustChangePassword: false,
          salonId: "s1",
          role: "OWNER",
        });
      }),
    );

    const user = userEvent.setup();
    renderLogin();

    await user.type(screen.getByLabelText(/email/i), "owner@salon.test");
    await user.type(screen.getByLabelText(/password/i), "correct-password-1");
    await user.click(screen.getByRole("button", { name: /sign in/i }));

    await waitFor(() => {
      expect(screen.getByText("Services Target")).toBeInTheDocument();
    });
    expect(attempts).toBe(2);
    expect(csrfCalls).toBe(2);
  });
});
