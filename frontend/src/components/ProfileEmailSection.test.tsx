import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { StrictMode } from "react";
import { cleanup, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { cancelEmailChange, requestEmailChange } from "../api/client";
import { needsStepUp, stepUp } from "../auth/keycloak";
import { ResponseError, type PendingEmailDto } from "../api/generated";
import { ProfileEmailSection } from "./ProfileEmailSection";

vi.mock("../api/client", () => ({
  requestEmailChange: vi.fn(),
  cancelEmailChange: vi.fn(),
}));

vi.mock("../auth/keycloak", () => ({
  needsStepUp: vi.fn(),
  stepUp: vi.fn(),
}));

const PENDING: PendingEmailDto = {
  newEmail: "new@example.com",
  requestedAt: new Date(),
  expiresAt: new Date(Date.now() + 24 * 60 * 60 * 1000),
};

/** Ответ ProblemDetail так, как его читает `readProblem`. */
function problemResponse(status: number, body: Record<string, unknown>): Response {
  return {
    status,
    clone: () => ({ json: async () => body }),
  } as unknown as Response;
}

function setup(
  props: { email: string; pendingEmail?: PendingEmailDto },
  options: { initialEntries?: string[]; strict?: boolean } = {},
) {
  const queryClient = new QueryClient({ defaultOptions: { mutations: { retry: false } } });
  const tree = (next: { email: string; pendingEmail?: PendingEmailDto }) => {
    const content = (
      <QueryClientProvider client={queryClient}>
        <MemoryRouter initialEntries={options.initialEntries}>
          <ProfileEmailSection {...next} />
        </MemoryRouter>
      </QueryClientProvider>
    );
    return options.strict ? <StrictMode>{content}</StrictMode> : content;
  };
  const view = render(tree(props));
  return { ...view, rerender: (next: typeof props) => view.rerender(tree(next)) };
}

describe("ProfileEmailSection", () => {
  afterEach(() => cleanup());

  beforeEach(() => {
    vi.mocked(requestEmailChange).mockReset();
    vi.mocked(cancelEmailChange).mockReset();
    vi.mocked(needsStepUp).mockReset();
    vi.mocked(stepUp).mockReset();
    vi.mocked(stepUp).mockResolvedValue(undefined);
  });

  it("при старом входе уводит на повторный вход и не открывает форму", async () => {
    vi.mocked(needsStepUp).mockReturnValue(true);
    const user = userEvent.setup();
    setup({ email: "old@example.com" });

    await user.click(screen.getByRole("button", { name: "Изменить" }));

    expect(stepUp).toHaveBeenCalledWith("/profile?email=change");
    expect(screen.queryByRole("button", { name: "Отправить ссылку" })).toBeNull();
  });

  it("при свежем входе показывает форму нового адреса", async () => {
    vi.mocked(needsStepUp).mockReturnValue(false);
    const user = userEvent.setup();
    setup({ email: "old@example.com" });

    await user.click(screen.getByRole("button", { name: "Изменить" }));

    expect(stepUp).not.toHaveBeenCalled();
    expect(screen.getByRole("button", { name: "Отправить ссылку" })).not.toBeNull();
  });

  it("после step-up открывает форму по параметру email=change (в том числе в StrictMode)", () => {
    vi.mocked(needsStepUp).mockReturnValue(false);
    setup(
      { email: "old@example.com" },
      { initialEntries: ["/profile?email=change"], strict: true },
    );

    expect(screen.getByRole("button", { name: "Отправить ссылку" })).not.toBeNull();
  });

  it("успешная отмена убирает ожидание и показывает подтверждение", async () => {
    vi.mocked(cancelEmailChange).mockResolvedValue(undefined);
    const user = userEvent.setup();
    const { rerender } = setup({ email: "old@example.com", pendingEmail: PENDING });

    await user.click(screen.getByRole("button", { name: "Отменить" }));

    await waitFor(() => expect(cancelEmailChange).toHaveBeenCalledTimes(1));
    // Родитель перечитывает /me: ожидания больше нет, поэтому виден блок об отмене.
    rerender({ email: "old@example.com" });
    expect(screen.getByText("Смена почты отменена")).not.toBeNull();
  });

  it("409 занятого адреса показывается ошибкой поля, а не общим уведомлением", async () => {
    vi.mocked(needsStepUp).mockReturnValue(false);
    vi.mocked(requestEmailChange).mockRejectedValue(
      new ResponseError(
        problemResponse(409, {
          type: "/errors/email-already-taken",
          title: "Адрес занят",
          status: 409,
          detail: "Этот адрес почты уже занят",
        }),
        "409",
      ),
    );
    const user = userEvent.setup();
    setup({ email: "old@example.com" });

    await user.click(screen.getByRole("button", { name: "Изменить" }));
    await user.type(screen.getByRole("textbox"), "taken@example.com");
    await user.click(screen.getByRole("button", { name: "Отправить ссылку" }));

    expect(await screen.findByText("Этот адрес почты уже занят")).not.toBeNull();
    expect(requestEmailChange).toHaveBeenCalledWith("taken@example.com");
  });
});
