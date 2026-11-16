import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { cleanup, render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { confirmEmailChange } from "../api/client";
import { ResponseError } from "../api/generated";
import { EmailConfirmPage } from "./EmailConfirmPage";

vi.mock("../api/client", async (importOriginal) => {
  const actual = await importOriginal<typeof import("../api/client")>();
  return { ...actual, confirmEmailChange: vi.fn() };
});

// Страница публичная: без входа и без живого Keycloak.
vi.mock("../auth/keycloak", () => ({
  isAuthenticated: () => false,
  accessToken: async () => "",
}));

function problemResponse(status: number, body: Record<string, unknown>): Response {
  return {
    status,
    clone: () => ({ json: async () => body }),
  } as unknown as Response;
}

function renderPage(url: string) {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[url]}>
        <Routes>
          <Route path="/email/confirm" element={<EmailConfirmPage />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe("EmailConfirmPage", () => {
  afterEach(() => cleanup());

  beforeEach(() => {
    vi.mocked(confirmEmailChange).mockReset();
  });

  it("подтверждает адрес без входа и ведёт на страницу логина", async () => {
    vi.mocked(confirmEmailChange).mockResolvedValue({ email: "new@example.com" });

    renderPage("/email/confirm?token=abc");

    expect(await screen.findByText("Почта изменена")).not.toBeNull();
    expect(screen.getByText("new@example.com")).not.toBeNull();
    expect(confirmEmailChange).toHaveBeenCalledWith("abc");
    expect(screen.getByRole("link", { name: "Войти с новым адресом" }).getAttribute("href")).toBe(
      "/login",
    );
  });

  it("объясняет заменённую ссылку и не показывает успех", async () => {
    vi.mocked(confirmEmailChange).mockRejectedValue(
      new ResponseError(
        problemResponse(410, {
          type: "/errors/email-change-token-used",
          title: "Ссылка уже использована",
          status: 410,
        }),
        "410",
      ),
    );

    renderPage("/email/confirm?token=old");

    expect(await screen.findByText("Ссылка уже использована")).not.toBeNull();
    expect(screen.queryByText("Почта изменена")).toBeNull();
  });
});
