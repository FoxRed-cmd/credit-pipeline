import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { cleanup, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { saveProfile } from "../api/client";
import type { ClientProfileDto } from "../api/generated";
import { useMe, useProfileDocuments } from "../api/hooks";
import { ProfilePage } from "./ProfilePage";

vi.mock("../api/client", () => ({ saveProfile: vi.fn() }));
vi.mock("../api/hooks", () => ({ useMe: vi.fn(), useProfileDocuments: vi.fn() }));
vi.mock("../auth/keycloak", () => ({ keycloak: { tokenParsed: {} } }));
vi.mock("../components/ProfileDocumentLibrary", () => ({
  ProfileDocumentLibrary: () => null,
}));
vi.mock("../components/ProfileEmailSection", () => ({ ProfileEmailSection: () => null }));

const PROFILE: ClientProfileDto = {
  lastName: "Соколов",
  firstName: "Иван",
  middleName: "Петрович",
  birthDate: new Date(Date.UTC(1990, 2, 12, 12)),
  phone: "+79162044567",
  passportSeries: "4508",
  passportNumber: "123456",
};

function setup(profile: ClientProfileDto) {
  vi.mocked(useMe).mockReturnValue({
    data: { email: "client@example.com", role: "CLIENT", clientProfile: profile },
    isPending: false,
    error: null,
    refetch: vi.fn(),
  } as unknown as ReturnType<typeof useMe>);
  vi.mocked(useProfileDocuments).mockReturnValue({
    data: [],
  } as unknown as ReturnType<typeof useProfileDocuments>);

  const queryClient = new QueryClient({ defaultOptions: { mutations: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter>
        <ProfilePage />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe("ProfilePage", () => {
  afterEach(() => cleanup());

  beforeEach(() => {
    vi.mocked(saveProfile).mockReset();
  });

  it("подтверждённый профиль показывает личные данные текстом, а не полями", () => {
    setup({
      ...PROFILE,
      documentsVerifiedAt: new Date(2026, 0, 15),
      profileLockedAt: new Date(2026, 0, 15),
    });

    expect(screen.getByText("Профиль подтверждён")).not.toBeNull();
    expect(screen.getByText("Подтверждён")).not.toBeNull();
    expect(screen.getByText("Соколов")).not.toBeNull();
    expect(screen.getByText("12.03.1990")).not.toBeNull();
    expect(screen.getByText("4508 123456")).not.toBeNull();

    // Нередактируемые данные — не поля ввода и не disabled-контролы.
    expect(screen.queryByLabelText(/^Фамилия/)).toBeNull();
    expect(screen.queryByLabelText(/^Дата рождения/)).toBeNull();
    expect(screen.queryByLabelText(/^Паспорт/)).toBeNull();
    expect(document.querySelector("input:disabled")).toBeNull();
    expect(screen.getByLabelText(/^Телефон/)).not.toBeNull();
  });

  it("сохраняет телефон, отправляя подтверждённые данные без изменений", async () => {
    vi.mocked(saveProfile).mockResolvedValue(PROFILE);
    const user = userEvent.setup();
    setup({ ...PROFILE, profileLockedAt: new Date(2026, 0, 15) });

    const phone = screen.getByLabelText(/^Телефон/);
    await user.clear(phone);
    await user.type(phone, "9160000000");
    await user.click(screen.getByRole("button", { name: "Сохранить профиль" }));

    await waitFor(() => expect(saveProfile).toHaveBeenCalledTimes(1));
    expect(vi.mocked(saveProfile).mock.calls[0][0]).toMatchObject({
      lastName: "Соколов",
      firstName: "Иван",
      middleName: "Петрович",
      passportSeries: "4508",
      passportNumber: "123456",
      phone: "+79160000000",
    });
  });

  it("до подтверждения профиль остаётся редактируемым", () => {
    setup(PROFILE);

    expect(screen.getByText("Можно менять")).not.toBeNull();
    expect(screen.getByLabelText(/^Фамилия/)).not.toBeNull();
    expect(screen.getByLabelText(/^Паспорт/)).not.toBeNull();
  });
});
