import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { cleanup, render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { afterEach, describe, expect, it, vi } from "vitest";
import type { ApplicationCardDto } from "../api/generated";
import { useApplication } from "../api/hooks";
import { OfficerApplicationPage } from "./OfficerApplicationPage";

vi.mock("../api/hooks", () => ({ useApplication: vi.fn() }));

const APPLICATION: ApplicationCardDto = {
  id: 41,
  number: "КЗ-2026-000041",
  status: "UNDER_REVIEW",
  amount: 450000,
  termMonths: 36,
  purpose: "Ремонт квартиры",
  client: {
    id: 7,
    fullName: "Соколов Иван Петрович",
    phone: "+79162044567",
    email: "client@example.com",
    passportMasked: "4508 ******",
    documentsCurrent: true,
    documentsVerifiedAt: new Date(2026, 0, 15),
  },
  documents: [],
  history: [],
  allowedOperations: [],
};

function setup(profileLockedAt?: Date) {
  vi.mocked(useApplication).mockReturnValue({
    data: { ...APPLICATION, client: { ...APPLICATION.client, profileLockedAt } },
    isPending: false,
    error: null,
    refetch: vi.fn(),
  } as unknown as ReturnType<typeof useApplication>);

  const queryClient = new QueryClient();
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={["/officer/applications/41"]}>
        <Routes>
          <Route path="/officer/applications/:id" element={<OfficerApplicationPage />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe("OfficerApplicationPage", () => {
  afterEach(() => cleanup());

  it("показывает подтверждённый профиль, а не замок профиля", () => {
    setup(new Date(2026, 0, 15));

    expect(screen.getByText(/профиль подтверждён/i)).not.toBeNull();
    expect(screen.queryByText(/профиль заблокирован/i)).toBeNull();
  });

  it("показывает неподтверждённый профиль, если проверки ещё не было", () => {
    setup();

    expect(screen.getByText(/профиль не подтверждён/i)).not.toBeNull();
    expect(screen.queryByText(/не заблокирован/i)).toBeNull();
  });
});
