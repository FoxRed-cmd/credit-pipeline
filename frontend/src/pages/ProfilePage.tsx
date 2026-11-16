import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useEffect, useMemo, useState } from "react";
import { Controller, useForm, useWatch } from "react-hook-form";
import { z } from "zod";
import { saveProfile } from "../api/client";
import { applyFieldErrors, readProblem, type ApiProblem } from "../api/errors";
import { useMe, useProfileDocuments } from "../api/hooks";
import { useProblem } from "../api/useProblem";
import { type ClientProfileDto, type MeDto, type PassportRecognitionDto } from "../api/generated";
import { keycloak } from "../auth/keycloak";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { Field } from "../components/Field";
import { MaskedInput } from "../components/MaskedInput";
import { formatPassport, formatPhone } from "../input-masks";
import { Notice } from "../components/Notice";
import { PageHeader } from "../components/PageChrome";
import { PassportRecognitionCard } from "../components/PassportRecognitionCard";
import { ProfileDocumentLibrary } from "../components/ProfileDocumentLibrary";
import { ProfileEmailSection } from "../components/ProfileEmailSection";
import { formatDate, formatInitials, formatPlural } from "../format";
import {
  appliedRecognizedFields,
  isAttested,
  planRecognition,
  RECOGNIZED_FIELDS,
  attestationRequired as attestationIsRequired,
  type RecognitionState,
  type RecognizedField,
} from "../profile-recognition";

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
  const [recognition, setRecognition] = useState<RecognitionState | null>(null);
  // Значения на момент галочки «Сверено с паспортом»: правка распознанного поля снимает её.
  const [attestedValues, setAttestedValues] = useState<ProfileFormValues | null>(null);
  const [replaceFilled, setReplaceFilled] = useState(false);

  const {
    control,
    register,
    handleSubmit,
    reset,
    getValues,
    setValue,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<ProfileFormValues>({
    resolver: zodResolver(profileSchema),
    defaultValues: EMPTY_FORM,
  });

  // Отметки «Распознано» и подтверждение должны реагировать на правки полей.
  const values: ProfileFormValues = { ...EMPTY_FORM, ...useWatch({ control }) };

  const profile = me?.clientProfile;
  const initialValues = useMemo(
    () => (profile ? toFormValues(profile) : { ...EMPTY_FORM, ...claimsName() }),
    [profile],
  );

  useEffect(() => {
    reset(initialValues);
  }, [initialValues, reset]);

  /** Подставляет распознанные данные: по умолчанию только в пустые поля. */
  const applyRecognition = (recognized: PassportRecognitionDto) => {
    const plan = planRecognition({
      recognized,
      current: getValues(),
      replaceFilled,
      accountName: claimsName(),
    });
    for (const field of RECOGNIZED_FIELDS) {
      const value = plan.patch[field];
      if (value !== undefined) {
        setValue(field, value, { shouldDirty: true });
      }
    }
    setRecognition(plan.state);
    setAttestedValues(null);
    setSaved(false);
  };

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
      setRecognition(null);
      setAttestedValues(null);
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
  // Значения, которые всё ещё пришли из скана: правка снимает отметку и требование галочки.
  const appliedFields = appliedRecognizedFields(recognition, values);
  const recognitionActive = appliedFields.length > 0;
  // Галочка действует, пока распознанные поля не изменились после подтверждения.
  const attested = isAttested(attestedValues, values);
  // После распознавания без отметки «Сверено с паспортом» сохранять нельзя. Замок профиля
  // снимает требование: ФИО, дату рождения и паспорт всё равно не изменить.
  const requiresAttestation = attestationIsRequired(locked, recognitionActive);
  const hasFilledFields =
    values.lastName.trim().length > 0 ||
    values.firstName.trim().length > 0 ||
    (values.middleName ?? "").trim().length > 0 ||
    values.birthDate.length > 0 ||
    values.passport.replace(/\D/g, "").length > 0;

  const recognizedBadge = (field: RecognizedField) =>
    appliedFields.includes(field) ? <span className="badge badge--accent">Распознано</span> : null;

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

      <div style={{ marginBottom: "var(--space-6)" }}>
        <PassportRecognitionCard
          locked={locked}
          hasFilledFields={hasFilledFields}
          replaceFilled={replaceFilled}
          onReplaceFilledChange={setReplaceFilled}
          onRecognized={applyRecognition}
        />
      </div>

      <form noValidate onSubmit={handleSubmit((formValues) => mutation.mutate(formValues))}>
        <div className="split">
          <div className="stack">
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

                {recognition && recognitionActive ? (
                  <div className="stack stack--tight" style={{ marginBottom: "var(--space-5)" }}>
                    {recognition.confident ? null : (
                      <Notice variant="warn" title="Проверьте поля вручную">
                        <p>
                          Часть данных на фото не распознана или распознана неуверенно — проверьте
                          каждое поле перед сохранением.
                        </p>
                      </Notice>
                    )}
                    {recognition.nameDiffers ? (
                      <Notice variant="info" title="Профиль обновит имя в Keycloak">
                        <p>
                          Распознанное ФИО отличается от имени учётной записи. После сохранения
                          профиль станет источником имени, и Keycloak обновится.
                        </p>
                      </Notice>
                    ) : null}
                    {recognition.nothingApplied ? (
                      <Notice variant="info" title="Все поля уже заполнены">
                        <p>
                          Чтобы подставить данные из скана, включите «Заменить заполненные поля» в
                          блоке «Паспорт» и нажмите «Распознать» ещё раз.
                        </p>
                      </Notice>
                    ) : null}
                  </div>
                ) : null}

                <div className="form-grid">
                  <Field
                    id="lastName"
                    label="Фамилия"
                    required
                    badge={recognizedBadge("lastName")}
                    error={errors.lastName?.message}
                  >
                    <input
                      id="lastName"
                      className="input"
                      autoComplete="family-name"
                      aria-invalid={Boolean(errors.lastName)}
                      disabled={locked}
                      {...register("lastName")}
                    />
                  </Field>

                  <Field
                    id="firstName"
                    label="Имя"
                    required
                    badge={recognizedBadge("firstName")}
                    error={errors.firstName?.message}
                  >
                    <input
                      id="firstName"
                      className="input"
                      autoComplete="given-name"
                      aria-invalid={Boolean(errors.firstName)}
                      disabled={locked}
                      {...register("firstName")}
                    />
                  </Field>

                  <Field
                    id="middleName"
                    label="Отчество"
                    badge={recognizedBadge("middleName")}
                    error={errors.middleName?.message}
                  >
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
                    badge={recognizedBadge("birthDate")}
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
                    name="passport"
                    render={({ field }) => (
                      <Field
                        id="passport"
                        label="Паспорт"
                        required
                        badge={recognizedBadge("passport")}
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
                </div>

                {requiresAttestation ? (
                  <div style={{ marginTop: "var(--space-5)" }}>
                    <label className="check">
                      <input
                        type="checkbox"
                        checked={attested}
                        onChange={(event) =>
                          setAttestedValues(event.target.checked ? { ...values } : null)
                        }
                      />
                      <span>
                        <strong>Сверено с паспортом</strong> — распознанные поля проверены. Без этой
                        отметки профиль не сохранить.
                      </span>
                    </label>
                  </div>
                ) : null}
              </div>
            </div>

            <div className="panel">
              <div className="panel__head">
                <div>
                  <div className="panel__title">Контакты</div>
                  <div className="panel__sub">
                    Телефон меняется сразу, почта — после подтверждения ссылкой из письма
                  </div>
                </div>
              </div>
              <div className="panel__body stack">
                <div className="form-grid">
                  <Controller
                    control={control}
                    name="phone"
                    render={({ field }) => (
                      <Field
                        id="phone"
                        label="Телефон"
                        required
                        className="span-2"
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
                </div>

                <ProfileEmailSection email={me?.email ?? ""} pendingEmail={me?.pendingEmail} />
              </div>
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

        <div className="form-actions" style={{ marginTop: "var(--space-6)" }}>
          <span className="meta">
            {requiresAttestation && !attested
              ? "Поставьте галочку «Сверено с паспортом», чтобы сохранить профиль."
              : "Данные защищены и видны только вам и сотрудникам банка."}
          </span>
          <button
            type="submit"
            className="btn btn--primary"
            disabled={isSubmitting || mutation.isPending || (requiresAttestation && !attested)}
          >
            {mutation.isPending ? "Сохраняем…" : "Сохранить профиль"}
          </button>
        </div>
      </form>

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
