import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { HttpResponse, http } from "msw";
import { setupServer } from "msw/node";
import { MemoryRouter } from "react-router-dom";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import { clearCsrfToken } from "../../api/client";
import type { ServiceResponse } from "../../api/services";
import { ServicesPage } from "./ServicesPage";

const mockServices: ServiceResponse[] = [
  {
    id: "svc-1",
    name: "Haircut",
    category: "Hair",
    pricePaise: 49950,
    durationMin: 30,
    active: true,
  },
  {
    id: "svc-2",
    name: "Old Facial",
    category: "Skin",
    pricePaise: 125000,
    durationMin: 60,
    active: false,
  },
];

const server = setupServer(
  http.get("/api/auth/csrf", () =>
    HttpResponse.json({ headerName: "X-XSRF-TOKEN", token: "csrf-1" }),
  ),
  http.get("/api/owner/services", () => HttpResponse.json(mockServices)),
);

beforeAll(() => server.listen({ onUnhandledFrame: "error" }));
afterEach(() => {
  server.resetHandlers();
  clearCsrfToken();
});
afterAll(() => server.close());

function renderServices() {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter>
        <ServicesPage />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe("ServicesPage", () => {
  it("lists services from the API and shows Inactive badge text for inactive ones", async () => {
    renderServices();

    expect(await screen.findByText("Haircut")).toBeInTheDocument();
    expect(screen.getByText("₹499.50")).toBeInTheDocument();
    expect(screen.getByText("30 min")).toBeInTheDocument();

    const inactiveCard = screen.getByText("Old Facial").closest("li");
    expect(inactiveCard).not.toBeNull();
    expect(within(inactiveCard as HTMLElement).getByText("Inactive")).toBeInTheDocument();
    expect(within(inactiveCard as HTMLElement).getByText("₹1,250")).toBeInTheDocument();
  });

  it("creates a service and toggles active status", async () => {
    let services = [...mockServices];
    server.use(
      http.get("/api/owner/services", () => HttpResponse.json(services)),
      http.post("/api/owner/services", async ({ request }) => {
        const body = (await request.json()) as {
          name: string;
          category: string | null;
          priceRupees: number;
          durationMin: number;
        };
        const created: ServiceResponse = {
          id: "svc-3",
          name: body.name,
          category: body.category,
          pricePaise: Math.round(body.priceRupees * 100),
          durationMin: body.durationMin,
          active: true,
        };
        services = [created, ...services];
        return HttpResponse.json(created, { status: 201 });
      }),
      http.post("/api/owner/services/svc-1/deactivate", () => {
        services = services.map((s) =>
          s.id === "svc-1" ? { ...s, active: false } : s,
        );
        return HttpResponse.json(services.find((s) => s.id === "svc-1"));
      }),
    );

    const user = userEvent.setup();
    renderServices();

    await screen.findByText("Haircut");

    await user.click(screen.getByRole("button", { name: /add service/i }));
    await user.type(screen.getByLabelText(/service name/i), "Beard Trim");
    await user.type(screen.getByLabelText(/category/i), "Grooming");
    await user.clear(screen.getByLabelText(/price/i));
    await user.type(screen.getByLabelText(/price/i), "250");
    await user.clear(screen.getByLabelText(/duration/i));
    await user.type(screen.getByLabelText(/duration/i), "15");
    await user.click(screen.getByRole("button", { name: /save service/i }));

    expect(await screen.findByText("Beard Trim")).toBeInTheDocument();
    expect(screen.getByText("₹250")).toBeInTheDocument();

    const haircutCard = screen.getByText("Haircut").closest("li") as HTMLElement;
    await user.click(within(haircutCard).getByRole("button", { name: /deactivate/i }));

    expect(
      await within(screen.getByText("Haircut").closest("li") as HTMLElement).findByText(
        "Inactive",
      ),
    ).toBeInTheDocument();
  });
});
