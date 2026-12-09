import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { HttpResponse, http } from "msw";
import { setupServer } from "msw/node";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import { clearCsrfToken } from "../../api/client";
import { BookingFlowPage } from "./BookingFlowPage";

const mockSalon = {
  name: "Glamour Studio",
  phone: "9876543210",
  address: "FC Road, Pune",
  timezone: "Asia/Kolkata",
  bookingWindowDays: 30,
  services: [
    {
      id: "svc-1",
      name: "Haircut",
      category: "Hair",
      pricePaise: 30000,
      durationMin: 30,
      active: true,
    },
    {
      id: "svc-2",
      name: "Beard Trim",
      category: "Hair",
      pricePaise: 15000,
      durationMin: 15,
      active: true,
    },
  ],
  stylists: [
    { id: "st-1", name: "Ravi", serviceIds: ["svc-1", "svc-2"] },
    { id: "st-2", name: "Meera", serviceIds: ["svc-1"] },
  ],
};

const server = setupServer(
  http.get("/api/auth/csrf", () =>
    HttpResponse.json({ headerName: "X-XSRF-TOKEN", token: "csrf-1" }),
  ),
  http.get("/api/public/salons/glamour-studio", () =>
    HttpResponse.json(mockSalon),
  ),
);

beforeAll(() => server.listen({ onUnhandledFrame: "error" }));
afterEach(() => {
  server.resetHandlers();
  clearCsrfToken();
});
afterAll(() => server.close());

function renderFlow() {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={["/s/glamour-studio"]}>
        <Routes>
          <Route path="/s/:slug" element={<BookingFlowPage />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe("BookingFlowPage", () => {
  it("completes the full happy path to the done screen and sends no staffId for Any available", async () => {
    let capturedBody: Record<string, unknown> | undefined;
    server.use(
      http.get("/api/public/salons/glamour-studio/availability", ({ request }) => {
        const url = new URL(request.url);
        const date = url.searchParams.get("date") ?? "2026-12-15";
        return HttpResponse.json({
          date,
          durationMin: 30,
          slots: [
            {
              time: "10:00:00",
              startsAt: `${date}T04:30:00Z`,
              staffIds: ["st-1", "st-2"],
            },
          ],
        });
      }),
      http.post("/api/public/salons/glamour-studio/bookings", async ({ request }) => {
        capturedBody = (await request.json()) as Record<string, unknown>;
        const date = String(capturedBody.date);
        return HttpResponse.json(
          {
            salonName: "Glamour Studio",
            status: "CONFIRMED",
            date,
            time: "10:00:00",
            startsAt: `${date}T04:30:00Z`,
            endsAt: `${date}T05:00:00Z`,
            stylistName: "Ravi",
            services: [{ name: "Haircut", pricePaise: 30000, durationMin: 30 }],
            totalPaise: 30000,
            manageToken: "tok-abc-123",
          },
          { status: 201 },
        );
      }),
    );

    const user = userEvent.setup();
    renderFlow();

    await screen.findByText("Haircut");
    await user.click(screen.getByRole("checkbox", { name: /haircut/i }));
    await user.click(screen.getByRole("button", { name: /continue/i }));

    await screen.findByRole("button", { name: /any available/i });
    await user.click(screen.getByRole("button", { name: /any available/i }));

    const dayButtons = await screen.findAllByTestId("day-chip");
    await user.click(dayButtons[1]);

    await user.click(await screen.findByRole("button", { name: /10:00 am/i }));

    await user.type(screen.getByLabelText(/your name/i), "Priya Sharma");
    await user.type(screen.getByLabelText(/mobile number/i), "9876543210");
    await user.click(screen.getByRole("button", { name: /confirm booking/i }));

    expect(await screen.findByText(/booking confirmed/i)).toBeInTheDocument();
    expect(screen.getByText(/\/b\/tok-abc-123/)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /copy link/i })).toBeInTheDocument();
    expect(capturedBody).toBeDefined();
    expect((capturedBody as Record<string, unknown> | undefined)?.staffId).toBeUndefined();
  });

  it("returns to the time step with fresh availability when submit returns 409 SLOT_TAKEN", async () => {
    let availabilityCalls = 0;
    server.use(
      http.get("/api/public/salons/glamour-studio/availability", ({ request }) => {
        availabilityCalls += 1;
        const url = new URL(request.url);
        const date = url.searchParams.get("date") ?? "2026-12-15";
        const slots =
          availabilityCalls === 1
            ? [
                { time: "10:00:00", startsAt: `${date}T04:30:00Z`, staffIds: ["st-1"] },
                { time: "11:00:00", startsAt: `${date}T05:30:00Z`, staffIds: ["st-1"] },
              ]
            : [{ time: "11:00:00", startsAt: `${date}T05:30:00Z`, staffIds: ["st-1"] }];
        return HttpResponse.json({ date, durationMin: 30, slots });
      }),
      http.post("/api/public/salons/glamour-studio/bookings", () =>
        HttpResponse.json(
          { code: "SLOT_TAKEN", message: "That time was just booked. Please pick another." },
          { status: 409 },
        ),
      ),
    );

    const user = userEvent.setup();
    renderFlow();

    await screen.findByText("Haircut");
    await user.click(screen.getByRole("checkbox", { name: /haircut/i }));
    await user.click(screen.getByRole("button", { name: /continue/i }));
    await user.click(await screen.findByRole("button", { name: /ravi/i }));

    const dayButtons = await screen.findAllByTestId("day-chip");
    await user.click(dayButtons[1]);

    await user.click(await screen.findByRole("button", { name: /10:00 am/i }));
    await user.type(screen.getByLabelText(/your name/i), "Priya");
    await user.type(screen.getByLabelText(/mobile number/i), "9876543210");
    await user.click(screen.getByRole("button", { name: /confirm booking/i }));

    expect(
      await screen.findByText(/that time was just booked/i),
    ).toBeInTheDocument();
    expect(await screen.findByRole("button", { name: /11:00 am/i })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /10:00 am/i })).not.toBeInTheDocument();
  });
});
