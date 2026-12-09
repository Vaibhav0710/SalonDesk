import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { HttpResponse, http } from "msw";
import { setupServer } from "msw/node";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import { clearCsrfToken } from "../../api/client";
import { ManageBookingPage } from "./ManageBookingPage";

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

function renderManage(token = "tok-1") {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={[`/b/${token}`]}>
        <Routes>
          <Route path="/b/:token" element={<ManageBookingPage />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe("ManageBookingPage", () => {
  it("shows the booking, asks to confirm cancel, and updates status to Cancelled", async () => {
    let status = "CONFIRMED";
    let canCancel = true;
    server.use(
      http.get("/api/public/bookings/tok-1", () =>
        HttpResponse.json({
          salonName: "Glamour Studio",
          salonPhone: "9876543210",
          salonAddress: "FC Road, Pune",
          status,
          date: "2026-12-15",
          time: "16:30:00",
          startsAt: "2026-12-15T11:00:00Z",
          endsAt: "2026-12-15T11:30:00Z",
          stylistName: "Ravi",
          services: [{ name: "Haircut", pricePaise: 40000, durationMin: 30 }],
          totalPaise: 40000,
          canCancel,
        }),
      ),
      http.post("/api/public/bookings/tok-1/cancel", () => {
        status = "CANCELLED";
        canCancel = false;
        return HttpResponse.json({
          salonName: "Glamour Studio",
          salonPhone: "9876543210",
          salonAddress: "FC Road, Pune",
          status,
          date: "2026-12-15",
          time: "16:30:00",
          startsAt: "2026-12-15T11:00:00Z",
          endsAt: "2026-12-15T11:30:00Z",
          stylistName: "Ravi",
          services: [{ name: "Haircut", pricePaise: 40000, durationMin: 30 }],
          totalPaise: 40000,
          canCancel,
        });
      }),
    );

    const user = userEvent.setup();
    renderManage();

    expect(await screen.findByText("Glamour Studio")).toBeInTheDocument();
    expect(screen.getByText("Confirmed")).toBeInTheDocument();
    expect(screen.getAllByText("₹400")).toHaveLength(2);

    await user.click(screen.getByRole("button", { name: /cancel booking/i }));
    expect(screen.getByText(/are you sure/i)).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: /yes, cancel booking/i }));

    expect(await screen.findByText("Cancelled")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /cancel booking/i })).not.toBeInTheDocument();
  });

  it("hides the cancel button when canCancel is false", async () => {
    server.use(
      http.get("/api/public/bookings/tok-2", () =>
        HttpResponse.json({
          salonName: "Glamour Studio",
          salonPhone: "9876543210",
          salonAddress: null,
          status: "CONFIRMED",
          date: "2026-12-15",
          time: "16:30:00",
          startsAt: "2026-12-15T11:00:00Z",
          endsAt: "2026-12-15T11:30:00Z",
          stylistName: "Ravi",
          services: [{ name: "Haircut", pricePaise: 40000, durationMin: 30 }],
          totalPaise: 40000,
          canCancel: false,
        }),
      ),
    );

    renderManage("tok-2");

    expect(await screen.findByText("Glamour Studio")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /cancel booking/i })).not.toBeInTheDocument();
  });
});
