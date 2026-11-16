import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { useSearchParams } from "react-router-dom";
import { z } from "zod";
import { cancelEmailChange, requestEmailChange } from "../api/client";
import { applyFieldErrors, readProblem, type ApiProblem } from "../api/errors";
import type { MeDto, PendingEmailDto } from "../api/generated";
import { needsStepUp, stepUp } from "../auth/keycloak";
import { formatDateTime } from "../format";
import { Field } from "./Field";
import { Notice } from "./Notice";

/** Параметр возврата из Keycloak: после step-up форма открывается сама. */
const STEP_UP_PARAM = "email";
const STEP_UP_VALUE = "change";

const emailSchema = z.object({
  newEmail: z
    .string()
    .trim()
    .min(1, "Укажите почту")
    .max(255, "Не длиннее 255 символов")
    .email("Почта в формате name@example.com"),
});

type EmailFormValues = z.infer<typeof emailSchema>;

const EMPTY_FORM: EmailFormValues = { newEmail: "" };

interface ProfileEmailSectionProps {
  /** Действующий адрес из {@code /me}: до подтверждения ссылки он не меняется. */
  email: string;
  /** Ожидающая подтверждения смена, если она уже запрошена (ADR 0023). */
  pendingEmail?: PendingEmailDto;
}

/**
 * Почта учётной записи — логин клиента. Смена идёт в два шага (ADR 0023): повторный вход
 * (step-up, свежий {@code auth_time}) и подтверждение ссылкой из письма на новый адрес.
 * До перехода по ссылке действует прежний адрес, поэтому ожидание видно отдельным блоком.
 *
 * Живёт внутри карточки «Контакты» рядом с телефоном, поэтому не рисует собственный panel
 * и не заводит вложенную форму: сохранение профиля отправляет внешняя форма, а смена почты —
 * отдельный запрос по кнопке.
 */
export function ProfileEmailSection({ email, pendingEmail }: ProfileEmailSectionProps) {
  const queryClient = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();
  // Возврат из step-up приходит с ?email=change: форма открывается сразу при монтировании.
  // Параметр не сбрасывается в эффекте: StrictMode монтирует компонент дважды, и очистка URL
  // в первом проходе оставила бы второй проход без формы (пользователь видел бы, что шаг
  // «ничего не сделал»). URL очищается, когда форма закрывается или письмо запрошено.
  const reopenedAfterStepUp = searchParams.get(STEP_UP_PARAM) === STEP_UP_VALUE;
  const [editing, setEditing] = useState(() => reopenedAfterStepUp && !needsStepUp());
  const [problem, setProblem] = useState<ApiProblem | null>(null);
  const [cancelled, setCancelled] = useState(false);

  const clearStepUpParam = () => {
    if (reopenedAfterStepUp) {
      setSearchParams({}, { replace: true });
    }
  };

  const {
    register,
    handleSubmit,
    reset,
    setError,
    formState: { errors },
  } = useForm<EmailFormValues>({
    resolver: zodResolver(emailSchema),
    defaultValues: EMPTY_FORM,
  });

  // Форма почты живёт внутри формы профиля, поэтому отправляется кнопкой, а не submit-событием.
  const submit = handleSubmit((values) => request.mutate(values));

  const rememberPending = (pending?: PendingEmailDto) => {
    queryClient.setQueryData<MeDto>(["me"], (current) =>
      current ? { ...current, pendingEmail: pending } : current,
    );
    // Сайдбар и профиль читают адрес из /me: после подтверждения там уже новый адрес.
    void queryClient.invalidateQueries({ queryKey: ["me"] });
  };

  const request = useMutation({
    mutationFn: (values: EmailFormValues) => requestEmailChange(values.newEmail),
    onSuccess: (pending) => {
      setProblem(null);
      setCancelled(false);
      setEditing(false);
      reset(EMPTY_FORM);
      clearStepUpParam();
      rememberPending(pending);
    },
    onError: async (error) => {
      const parsed = await readProblem(error);
      applyFieldErrors(parsed, setError);
      if (parsed.type === "/errors/email-already-taken") {
        // 409 — конфликт адреса: показываем его рядом с полем, а не общим уведомлением.
        setError("newEmail", { message: parsed.detail ?? "Этот адрес почты уже занят" });
        setProblem(null);
        return;
      }
      setProblem(parsed);
    },
  });

  const cancel = useMutation({
    mutationFn: () => cancelEmailChange(),
    onSuccess: () => {
      setProblem(null);
      setCancelled(true);
      rememberPending(undefined);
    },
    onError: async (error) => setProblem(await readProblem(error)),
  });

  /**
   * Перед формой нужен свежий вход: Keycloak спросит пароль, вернёт на профиль, и форма
   * откроется сама по параметру {@code ?email=change}.
   */
  const startEditing = async () => {
    setProblem(null);
    setCancelled(false);
    if (needsStepUp()) {
      await stepUp(`/profile?${STEP_UP_PARAM}=${STEP_UP_VALUE}`);
      return;
    }
    reset(EMPTY_FORM);
    setEditing(true);
  };

  const stopEditing = () => {
    setEditing(false);
    setProblem(null);
    reset(EMPTY_FORM);
    clearStepUpParam();
  };

  return (
    <div className="stack">
      <div className="ds-row ds-row--between">
        <div>
          <div className="body">{email}</div>
          <div className="meta">Почта учётной записи, она же логин</div>
        </div>
        {editing ? null : (
          <button
            type="button"
            className="btn btn--secondary btn--sm"
            onClick={() => void startEditing()}
          >
            Изменить
          </button>
        )}
      </div>

      {cancelled && !pendingEmail ? (
        <Notice variant="ok" title="Смена почты отменена">
          <p>Действует прежний адрес. Новую ссылку можно запросить в любой момент.</p>
        </Notice>
      ) : null}

      {problem && problem.type !== "/errors/validation-failed" ? (
        <Notice variant="danger" title={problem.title}>
          {problem.detail ? <p>{problem.detail}</p> : null}
          {problem.type === "/errors/reauthentication-required" ? (
            <p style={{ marginTop: "var(--space-3)" }}>
              <button
                type="button"
                className="btn btn--secondary btn--sm"
                onClick={() => void startEditing()}
              >
                Войти заново
              </button>
            </p>
          ) : null}
        </Notice>
      ) : null}

      {pendingEmail && !editing ? (
        <Notice variant="info" title={`Ожидает подтверждения: ${pendingEmail.newEmail}`}>
          <p>
            Мы отправили письмо со ссылкой на новый адрес: она действует до{" "}
            {formatDateTime(pendingEmail.expiresAt)}. Пока вы не перейдёте по ней, для входа и писем
            банка используется {email}.
          </p>
          <p style={{ marginTop: "var(--space-2)" }}>
            После подтверждения на прежний адрес придёт письмо о смене — так владелец учётной записи
            заметит попытку угона.
          </p>
          <div className="ds-row ds-row--wrap" style={{ marginTop: "var(--space-3)" }}>
            <button
              type="button"
              className="btn btn--secondary btn--sm"
              disabled={cancel.isPending}
              onClick={() => cancel.mutate()}
            >
              {cancel.isPending ? "Отменяем…" : "Отменить"}
            </button>
          </div>
        </Notice>
      ) : null}

      {editing ? (
        <div>
          <div className="form-grid">
            <Field
              id="newEmail"
              label="Новый адрес"
              required
              className="span-2"
              hint="Ссылка для подтверждения придёт на этот адрес и будет действовать 24 часа"
              error={errors.newEmail?.message}
            >
              <input
                id="newEmail"
                className="input"
                type="email"
                autoComplete="email"
                autoFocus
                aria-invalid={Boolean(errors.newEmail)}
                onKeyDown={(event) => {
                  if (event.key === "Enter") {
                    event.preventDefault();
                    void submit();
                  }
                }}
                {...register("newEmail")}
              />
            </Field>
          </div>
          <div className="form-actions">
            <span className="meta">Логин изменится только после перехода по ссылке из письма.</span>
            <div className="ds-row">
              <button type="button" className="btn btn--ghost" onClick={stopEditing}>
                Отмена
              </button>
              <button
                type="button"
                className="btn btn--primary"
                disabled={request.isPending}
                onClick={() => void submit()}
              >
                {request.isPending ? "Отправляем…" : "Отправить ссылку"}
              </button>
            </div>
          </div>
        </div>
      ) : null}

      {!pendingEmail && !editing ? (
        <p className="meta">
          При смене адреса мы попросим войти заново и пришлём ссылку на новый адрес. Старый адрес
          продолжит действовать, пока ссылка не подтверждена.
        </p>
      ) : null}
    </div>
  );
}
