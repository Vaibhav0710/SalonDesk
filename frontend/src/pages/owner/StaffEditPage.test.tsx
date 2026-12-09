import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { HttpResponse, http } from "msw";
import { setupServer } from "msw/node";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import { clearCsrfToken } from "../../api/client";
import type { TimeOffResponse } from "../../api/staff";
import { StaffEditPage } from "./StaffEditPage";

const mockServices = [
  {
    id: "svc-1",
    name: "Ladies haircut",
    category: "Hair",
    pricePaise: 50000,
    durationMin: 45,
    active: true,
  },
  {
    id: "svc-2",
    name: "Bridal makeup",
    category: "Makeup",
    pricePaise: 500000,
    durationMin: 120,
    active: true,
  },
  {
    id: "svc-3",
    name: "Old spa",
    category: "Spa",
    pricePaise: 90000,
    durationMin: 60,
    active: false,
  },
];

const baseStaff = {
  id: "st-1",
  name: "Anita",
  phone: "9876543210",
  active: true,
  displayOrder: 0,
  serviceIds: [],
  weeklyHours: [],
  hasLogin: false,
};

const server = setupServer(
  http.get("/api/auth/csrf", () =>
    HttpResponse.json({ headerName: "X-XSRF-TOKEN", token: "csrf-1" }),
  ),
  http.get("/api/owner/services", () => HttpResponse.json(mockServices)),
  http.get("/api/owner/staff/st-1", () => HttpResponse.json(baseStaff)),
  http.get("/api/owner/staff/st-1/time-off", () => HttpResponse.json([])),
);

beforeAll(() => server.listen({ onUnhandledFrame: "error" }));
afterEach(() => {
  server.resetHandlers();
  clearCsrfToken();
});
afterAll(() => server.close());

function renderStaffEdit(path = "/app/staff/st-1") {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={[path]}>
        <Routes>
          <Route path="/app/staff/:id" element={<StaffEditPage />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe("StaffEditPage", () => {
  it("ticks two services and sends exactly those service ids", async () => {
    let savedServiceIds: string[] = [];
    server.use(
      http.put("/api/owner/staff/st-1/services", async ({ request }) => {
        savedServiceIds = (await request.json()) as string[];
        return HttpResponse.json({ ...baseStaff, serviceIds: savedServiceIds });
      }),
    );

    const user = userEvent.setup();
    renderStaffEdit();

    await screen.findByDisplayValue("Anita");
    await screen.findByLabelText("Ladies haircut");
    expect(screen.queryByLabelText("Old spa")).not.toBeInTheDocument();

    await user.click(screen.getByLabelText("Ladies haircut"));
    await user.click(screen.getByLabelText("Bridal makeup"));
    await user.click(screen.getByRole("button", { name: /save services/i }));

    expect(await screen.findByText(/services saved/i)).toBeInTheDocument();
    expect(savedServiceIds).toEqual(["svc-1", "svc-2"]);
  });

  it("saves a shift with a break as two blocks and shows server errors", async () => {
    let savedBlocks: unknown[] = [];
    let shouldFail = false;
    server.use(
      http.put("/api/owner/staff/st-1/hours", async ({ request }) => {
        if (shouldFail) {
          return HttpResponse.json(
            { code: "HOURS_OVERLAP", message: "Working hours overlap on Monday." },
            { status: 400 },
          );
        }
        const body = (await request.json()) as { blocks: unknown[] };
        savedBlocks = body.blocks;
        return HttpResponse.json({ ...baseStaff, weeklyHours: savedBlocks });
      }),
    );

    const user = userEvent.setup();
    renderStaffEdit();

    await screen.findByDisplayValue("Anita");

    const mondayRow = screen.getByTestId("shift-day-1");
    await user.click(within(mondayRow).getByRole("checkbox", { name: /working/i }));
    fireEvent.change(within(mondayRow).getByLabelText(/start/i), {
      target: { value: "10:00" },
    });
    fireEvent.change(within(mondayRow).getByLabelText(/end/i), {
      target: { value: "20:00" },
    });
    await user.click(within(mondayRow).getByRole("button", { name: /add break/i }));
    fireEvent.change(within(mondayRow).getByLabelText(/break start/i), {
      target: { value: "13:00" },
    });
    fireEvent.change(within(mondayRow).getByLabelText(/break end/i), {
      target: { value: "14:00" },
    });

    await user.click(screen.getByRole("button", { name: /save shift/i }));

    expect(await screen.findByText(/hours saved/i)).toBeInTheDocument();
    expect(savedBlocks).toEqual([
      { dayOfWeek: 1, start: "10:00", end: "13:00" },
      { dayOfWeek: 1, start: "14:00", end: "20:00" },
    ]);

    shouldFail = true;
    await user.click(screen.getByRole("button", { name: /save shift/i }));
    expect(
      await screen.findByText("Working hours overlap on Monday."),
    ).toBeInTheDocument();
  });

  it("adds and deletes leave entries", async () => {
    let timeOffList: TimeOffResponse[] = [
      {
        id: "to-1",
        startsAt: "2026-12-18T04:30:00Z",
        endsAt: "2026-12-18T07:30:00Z",
        reason: "Dentist",
      },
    ];
    let deletedId = "";
    server.use(
      http.get("/api/owner/staff/st-1/time-off", () =>
        HttpResponse.json(timeOffList),
      ),
      http.post("/api/owner/staff/st-1/time-off", async ({ request }) => {
        const body = (await request.json()) as {
          startsAt: string;
          endsAt: string;
          reason: string | null;
        };
        const created = {
          id: "to-2",
          startsAt: `${body.startsAt}:00Z`,
          endsAt: `${body.endsAt}:00Z`,
          reason: body.reason,
        };
        timeOffList = [...timeOffList, created];
        return HttpResponse.json(created, { status: 201 });
      }),
      http.delete("/api/owner/staff/st-1/time-off/:toId", ({ params }) => {
        deletedId = String(params.toId);
        timeOffList = timeOffList.filter((t) => t.id !== deletedId);
        return new HttpResponse(null, { status: 204 });
      }),
    );

    const user = userEvent.setup();
    renderStaffEdit();

    expect(await screen.findByText("Dentist")).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/leave from/i), {
      target: { value: "2026-12-20T10:00" },
    });
    fireEvent.change(screen.getByLabelText(/leave to/i), {
      target: { value: "2026-12-20T14:00" },
    });
    await user.type(screen.getByLabelText(/reason/i), "Family event");
    await user.click(screen.getByRole("button", { name: /add leave/i }));

    expect(await screen.findByText("Family event")).toBeInTheDocument();

    const dentistCard = screen.getByText("Dentist").closest("li") as HTMLElement;
    await user.click(within(dentistCard).getByRole("button", { name: /delete/i }));

    await waitFor(() => {
      expect(deletedId).toBe("to-1");
      expect(screen.queryByText("Dentist")).not.toBeInTheDocument();
    });
  });
});
