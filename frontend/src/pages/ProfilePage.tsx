import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useEffect, useMemo, useRef, useState } from "react";
import { Controller, useForm } from "react-hook-form";
import { z } from "zod";
import { saveProfile } from "../api/client";
import { applyFieldErrors, readProblem, type ApiProblem } from "../api/errors";
import { useMe, useProfileDocuments } from "../api/hooks";
import { useProblem } from "../api/useProblem";
import type { ClientProfileDto, MeDto } from "../api/generated";
import { keycloak } from "../auth/keycloak";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { Field } from "../components/Field";
import { Notice } from "../components/Notice";
import { PageHeader } from "../components/PageChrome";
import { ProfileDocumentLibrary } from "../components/ProfileDocumentLibrary";
import { formatDate, formatInitials, formatPlural } from "../format";

const profileSchema = z.object({
  lastName: z.string().trim().min(1, "Укажите фамилию").max(100, "Не длиннее 100 символов"),
  firstName: z.string().trim().min(1, "Укажите имя").max(100, "Не длиннее 100 символов"),
  middleName: z.string().trim().max(100, "Не длиннее 100 символов").optional(),
  birthDate: z
    .string()
    .min(1, "Укажите дату рождения")
    .refine((value) => {
      const date = new Date(`${value}T00:00:00Z`);
      if (Number.isNaN(date.getTime())) {
        return false;
      }
      const now = new Date();
      let age = now.getUTCFullYear() - date.getUTCFullYear();
      const monthDelta = now.getUTCMonth() - date.getUTCMonth();
      if (monthDelta < 0 || (monthDelta === 0 && now.getUTCDate() < date.getUTCDate())) {
        age -= 1;
      }
      return age >= 18 && age <= 70;
    }, "Возраст должен быть от 18 до 70 лет"),
  phone: z
    .string()
    .trim()
    .refine(
      (value) => /^\+7\d{10}$/.test(value.replace(/[\s()-]/g, "")),
      "Введите телефон полностью: +7 916 204-45-67",
    ),
  passport: z
    .string()
    .trim()
    .refine(
      (value) => value.replace(/\D/g, "").length === 10,
      "Введите серию (4 цифры) и номер (6 цифр)",
    ),
});

type ProfileFormValues = z.infer<typeof profileSchema>;

const EMPTY_FORM: ProfileFormValues = {
  lastName: "",
  firstName: "",
  middleName: "",
  birthDate: "",
  phone: "+7",
  passport: "",
};

function formatPhone(value: string): string {
  let digits = value.replace(/\D/g, "");
  if (digits.startsWith("8")) {
    digits = `7${digits.slice(1)}`;
  }
  if (!digits.startsWith("7")) {
    digits = `7${digits}`;
  }
  const rest = digits.slice(1, 11);
  let formatted = "+7";
  if (rest.length > 0) {
    formatted += ` ${rest.slice(0, 3)}`;
  }
  if (rest.length > 3) {
    formatted += ` ${rest.slice(3, 6)}`;
  }
  if (rest.length > 6) {
    formatted += `-${rest.slice(6, 8)}`;
  }
  if (rest.length > 8) {
    formatted += `-${rest.slice(8, 10)}`;
  }
  return formatted;
}

function formatPassport(value: string): string {
  const digits = value.replace(/\D/g, "").slice(0, 10);
  return digits.length > 4 ? `${digits.slice(0, 4)} ${digits.slice(4)}` : digits;
}

function caretForDigits(formatted: string, digitCount: number): number {
  if (digitCount <= 0) {
    return 0;
  }
  let seen = 0;
  for (let index = 0; index < formatted.length; index += 1) {
    if (/\d/.test(formatted.charAt(index))) {
      seen += 1;
      if (seen === digitCount) {
        return index + 1;
      }
    }
  }
  return formatted.length;
}

interface MaskedInputProps {
  id: string;
  value: string;
  format: (value: string) => string;
  onChange: (value: string) => void;
  onBlur: () => void;
  type?: string;
  inputMode?: "text" | "tel" | "numeric";
  autoComplete?: string;
  placeholder?: string;
  invalid?: boolean;
  disabled?: boolean;
}

/** Маска телефона и паспорта с сохранением позиции каретки. */
function MaskedInput({
  id,
  value,
  format,
  onChange,
  onBlur,
  type = "text",
  inputMode,
  autoComplete,
  placeholder,
  invalid,
  disabled,
}: MaskedInputProps) {
  const inputRef = useRef<HTMLInputElement>(null);
  const pendingDigits = useRef<number | null>(null);

  useEffect(() => {
    const input = inputRef.current;
    if (pendingDigits.current === null || !input) {
      return;
    }
    const position = caretForDigits(input.value, pendingDigits.current);
    input.setSelectionRange(position, position);
    pendingDigits.current = null;
  }, [value]);

  return (
    <input
      ref={inputRef}
      id={id}
      className="input"
      type={type}
      inputMode={inputMode}
      autoComplete={autoComplete}
      placeholder={placeholder}
      aria-invalid={invalid}
      disabled={disabled}
      value={value}
      onBlur={onBlur}
      onChange={(event) => {
        const caret = event.target.selectionStart ?? 0;
        pendingDigits.current = event.target.value.slice(0, caret).replace(/\D/g, "").length;
        onChange(format(event.target.value));
      }}
    />
  );
}

function toFormValues(profile: ClientProfileDto): ProfileFormValues {
  return {
    lastName: profile.lastName,
    firstName: profile.firstName,
    middleName: profile.middleName ?? "",
    birthDate: profile.birthDate.toISOString().slice(0, 10),
    phone: formatPhone(profile.phone),
    passport: formatPassport(`${profile.passportSeries}${profile.passportNumber}`),
  };
}

function isoDateYearsAgo(years: number): string {
  const date = new Date();
  date.setFullYear(date.getFullYear() - years);
  return date.toISOString().slice(0, 10);
}

interface AccountClaims {
  given_name?: string;
  family_name?: string;
}

/**
 * Имя из учётной записи: при регистрации Keycloak спрашивает имя и фамилию, поэтому
 * форма профиля предзаполняется ими до первого сохранения (ADR 0021).
 */
function claimsName(): Pick<ProfileFormValues, "lastName" | "firstName"> {
  const claims = (keycloak.tokenParsed ?? {}) as AccountClaims;
  return {
    lastName: claims.family_name?.trim() ?? "",
    firstName: claims.given_name?.trim() ?? "",
  };
}

export function ProfilePage() {
  const { data: me, isPending, error, refetch } = useMe();
  const loadProblem = useProblem(error);
  const queryClient = useQueryClient();
  const profileDocuments = useProfileDocuments();
  const [problem, setProblem] = useState<ApiProblem | null>(null);
  const [saved, setSaved] = useState(false);

  const {
    control,
    register,
    handleSubmit,
    reset,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<ProfileFormValues>({
    resolver: zodResolver(profileSchema),
    defaultValues: EMPTY_FORM,
  });

  const profile = me?.clientProfile;
  const initialValues = useMemo(
    () => (profile ? toFormValues(profile) : { ...EMPTY_FORM, ...claimsName() }),
    [profile],
  );

  useEffect(() => {
    reset(initialValues);
  }, [initialValues, reset]);

  const mutation = useMutation({
    mutationFn: (values: ProfileFormValues) => {
      const digits = values.passport.replace(/\D/g, "");
      const payload: ClientProfileDto = {
        lastName: values.lastName,
        firstName: values.firstName,
        middleName: values.middleName?.trim() ? values.middleName.trim() : undefined,
        birthDate: new Date(`${values.birthDate}T00:00:00Z`),
        phone: values.phone.replace(/[\s()-]/g, ""),
        passportSeries: digits.slice(0, 4),
        passportNumber: digits.slice(4),
      };
      return saveProfile(payload);
    },
    onSuccess: (updated) => {
      setProblem(null);
      setSaved(true);
      queryClient.setQueryData<MeDto>(["me"], (current) =>
        current ? { ...current, clientProfile: updated } : current,
      );
      // Кэш уже обновлён, но перечитываем /me: сайдбар берёт имя из него (ADR 0021),
      // а отметки проверки и замка приходят только с сервера.
      void queryClient.invalidateQueries({ queryKey: ["me"] });
    },
    onError: async (error) => {
      setSaved(false);
      const parsed = await readProblem(error);
      setProblem(parsed);
      applyFieldErrors(parsed, setError);
    },
  });

  if (isPending) {
    return <LoadingBlock label="Загружаем профиль…" />;
  }

  if (error) {
    return loadProblem ? (
      <ErrorPanel problem={loadProblem} onRetry={() => void refetch()} />
    ) : (
      <LoadingBlock label="Проверяем доступ…" />
    );
  }

  const verifiedAt = profile?.documentsVerifiedAt;
  // Проверенность считается сервером: проверено, не менялось после проверки, не старше
  // 12 месяцев (ADR 0024). Замок профиля — независимая отметка (ADR 0022).
  const documentsCurrent = Boolean(profile?.documentsCurrent);
  const documentsChangedAt = profile?.documentsChangedAt;
  const locked = Boolean(profile?.profileLockedAt);

  return (
    <>
      <PageHeader
        title="Профиль"
        description="Данные профиля используются в заявках и договоре. Изменения вступают в силу после сохранения."
      />

      {saved ? (
        <div className="mb-4">
          <Notice variant="ok" title="Профиль сохранён">
            <p>Новые данные уже подставятся в следующую заявку и договор.</p>
          </Notice>
        </div>
      ) : null}

      {locked ? (
        <div className="mb-4">
          <Notice variant="warn" title="Профиль заблокирован, изменения — через банк">
            <p>
              ФИО, дату рождения и паспорт проверил сотрудник банка, поэтому изменить их здесь
              нельзя. Телефон по-прежнему можно менять самостоятельно.
            </p>
          </Notice>
        </div>
      ) : null}

      {!profile ? (
        <div className="mb-4">
          <Notice variant="warn" title="Заполните профиль">
            <p>
              Имя и фамилия подставлены из учётной записи — проверьте их. Укажите дату рождения,
              телефон и паспорт: после сохранения станут доступны заявки на кредит.
            </p>
          </Notice>
        </div>
      ) : null}

      {problem && problem.type !== "/errors/validation-failed" ? (
        <div className="mb-4">
          <Notice variant="danger" title={problem.title}>
            {problem.detail ? <p>{problem.detail}</p> : null}
          </Notice>
        </div>
      ) : null}

      <div className="split">
        <div className="panel">
          <div className="panel__head">
            <div>
              <div className="panel__title">Личные данные</div>
              <div className="panel__sub">Поля с отметкой * обязательны</div>
            </div>
          </div>
          <div className="panel__body">
            {profile ? (
              <div className="profile-head" style={{ marginBottom: "var(--space-5)" }}>
                <span className="avatar avatar--accent">
                  {formatInitials(`${profile.firstName} ${profile.lastName}`)}
                </span>
                <div>
                  <div className="title-md">
                    {[profile.lastName, profile.firstName, profile.middleName]
                      .filter(Boolean)
                      .join(" ")}
                  </div>
                  <div className="meta">Клиент банка</div>
                </div>
              </div>
            ) : null}

            <form noValidate onSubmit={handleSubmit((values) => mutation.mutate(values))}>
              <div className="form-grid">
                <Field id="lastName" label="Фамилия" required error={errors.lastName?.message}>
                  <input
                    id="lastName"
                    className="input"
                    autoComplete="family-name"
                    aria-invalid={Boolean(errors.lastName)}
                    disabled={locked}
                    {...register("lastName")}
                  />
                </Field>

                <Field id="firstName" label="Имя" required error={errors.firstName?.message}>
                  <input
                    id="firstName"
                    className="input"
                    autoComplete="given-name"
                    aria-invalid={Boolean(errors.firstName)}
                    disabled={locked}
                    {...register("firstName")}
                  />
                </Field>

                <Field id="middleName" label="Отчество" error={errors.middleName?.message}>
                  <input
                    id="middleName"
                    className="input"
                    autoComplete="additional-name"
                    aria-invalid={Boolean(errors.middleName)}
                    disabled={locked}
                    {...register("middleName")}
                  />
                </Field>

                <Field
                  id="birthDate"
                  label="Дата рождения"
                  required
                  hint="Возраст от 18 до 70 лет"
                  error={errors.birthDate?.message}
                >
                  <input
                    id="birthDate"
                    className="input"
                    type="date"
                    min={isoDateYearsAgo(70)}
                    max={isoDateYearsAgo(18)}
                    aria-invalid={Boolean(errors.birthDate)}
                    disabled={locked}
                    {...register("birthDate")}
                  />
                </Field>

                <Controller
                  control={control}
                  name="phone"
                  render={({ field }) => (
                    <Field
                      id="phone"
                      label="Телефон"
                      required
                      hint="Формат +7 916 204-45-67 подставляется автоматически"
                      error={errors.phone?.message}
                    >
                      <MaskedInput
                        id="phone"
                        type="tel"
                        inputMode="tel"
                        autoComplete="tel"
                        placeholder="+7 916 000-00-00"
                        invalid={Boolean(errors.phone)}
                        value={field.value}
                        onBlur={field.onBlur}
                        onChange={field.onChange}
                        format={formatPhone}
                      />
                    </Field>
                  )}
                />

                <Controller
                  control={control}
                  name="passport"
                  render={({ field }) => (
                    <Field
                      id="passport"
                      label="Паспорт"
                      required
                      hint="Серия и номер: 4 цифры, пробел, 6 цифр"
                      error={errors.passport?.message}
                    >
                      <MaskedInput
                        id="passport"
                        inputMode="numeric"
                        autoComplete="off"
                        placeholder="4508 123456"
                        invalid={Boolean(errors.passport)}
                        disabled={locked}
                        value={field.value}
                        onBlur={field.onBlur}
                        onChange={field.onChange}
                        format={formatPassport}
                      />
                    </Field>
                  )}
                />

                <Field
                  id="email"
                  label="Почта"
                  className="span-2"
                  hint="Почта учётной записи: здесь только просмотр, изменить её можно будет отдельно."
                >
                  <input
                    id="email"
                    className="input"
                    type="email"
                    autoComplete="email"
                    value={me?.email ?? ""}
                    readOnly
                  />
                </Field>
              </div>

              <div className="form-actions">
                <span className="meta">
                  Данные защищены и видны только вам и сотрудникам банка.
                </span>
                <button
                  type="submit"
                  className="btn btn--primary"
                  disabled={isSubmitting || mutation.isPending}
                >
                  {mutation.isPending ? "Сохраняем…" : "Сохранить профиль"}
                </button>
              </div>
            </form>
          </div>
        </div>

        <aside className="stack">
          <div className="panel">
            <div className="panel__head">
              <div className="panel__title">Профиль</div>
            </div>
            <div className="panel__body">
              {locked ? (
                <>
                  <div className="ds-row">
                    <span className="badge badge--warn">
                      <span className="badge__dot" aria-hidden="true" />
                      Заблокирован
                    </span>
                  </div>
                  <p className="meta" style={{ marginTop: "var(--space-3)" }}>
                    ФИО, дата рождения и паспорт проверены сотрудником банка. Изменения — через
                    банк, телефон можно менять здесь.
                  </p>
                </>
              ) : (
                <>
                  <div className="ds-row">
                    <span className="badge badge--neutral">
                      <span className="badge__dot" aria-hidden="true" />
                      Можно менять
                    </span>
                  </div>
                  <p className="meta" style={{ marginTop: "var(--space-3)" }}>
                    Правки открыты, пока сотрудник банка не проверил документы.
                  </p>
                </>
              )}
            </div>
          </div>

          <div className="panel">
            <div className="panel__head">
              <div className="panel__title">Статус документов</div>
            </div>
            <div className="panel__body">
              {documentsCurrent ? (
                <>
                  <div className="ds-row">
                    <span className="badge badge--ok">
                      <span className="badge__dot" aria-hidden="true" />
                      Проверены
                    </span>
                    <span className="meta">{formatDate(verifiedAt)}</span>
                  </div>
                </>
              ) : verifiedAt ? (
                <>
                  <div className="ds-row">
                    <span className="badge badge--warn">
                      <span className="badge__dot" aria-hidden="true" />
                      Не проверены
                    </span>
                  </div>
                  <p className="meta" style={{ marginTop: "var(--space-3)" }}>
                    Документы проверяли {formatDate(verifiedAt)}, но набор изменился
                    {documentsChangedAt ? ` ${formatDate(documentsChangedAt)}` : ""} — следующую
                    заявку рассмотрит кредитный специалист. Замок профиля при этом остаётся.
                  </p>
                </>
              ) : (
                <>
                  <div className="ds-row">
                    <span className="badge badge--neutral">
                      <span className="badge__dot" aria-hidden="true" />
                      Не проверены
                    </span>
                  </div>
                  <p className="meta" style={{ marginTop: "var(--space-3)" }}>
                    Пакет документов проверит кредитный специалист при рассмотрении заявки.
                  </p>
                </>
              )}
            </div>
          </div>
        </aside>
      </div>

      <section className="panel" style={{ marginTop: "var(--space-6)" }}>
        <div className="panel__head">
          <div>
            <div className="panel__title">Документы</div>
            <div className="panel__sub">
              Загрузите один раз — при подаче заявки их можно выбрать, а не загружать заново
            </div>
          </div>
          <span className="badge badge--neutral">
            {profileDocuments.data?.length ?? 0}{" "}
            {formatPlural(profileDocuments.data?.length ?? 0, ["файл", "файла", "файлов"])}
          </span>
        </div>
        <div className="panel__body">
          {profile ? (
            <ProfileDocumentLibrary />
          ) : (
            <Notice title="Сначала сохраните профиль">
              <p>После сохранения личных данных здесь появится личная библиотека документов.</p>
            </Notice>
          )}
        </div>
      </section>
    </>
  );
}
