import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Fragment, useState } from "react";
import { Controller, useForm, useWatch } from "react-hook-form";
import { useNavigate } from "react-router-dom";
import { z } from "zod";
import {
  attachProfileDocuments,
  createApplication,
  saveBorrowerProfile,
  submitApplication,
  updateApplication,
} from "../api/client";
import { applyFieldErrors, readProblem, type ApiProblem } from "../api/errors";
import { useMe, useProfileDocuments } from "../api/hooks";
import { useProblem } from "../api/useProblem";
import {
  isBorrowerProfileFilled,
  toBorrowerRequest,
  useBorrowerProfileForm,
  type BorrowerFormValues,
} from "../borrowerProfile";
import { AmountInput } from "../components/AmountInput";
import { BorrowerProfileFields } from "../components/BorrowerProfileFields";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { Field } from "../components/Field";
import { Icon } from "../components/Icon";
import { Notice } from "../components/Notice";
import { PageHeader } from "../components/PageChrome";
import { ProfileRequiredNotice } from "../components/ProfileRequiredNotice";
import { ProfileDocumentLibrary } from "../components/ProfileDocumentLibrary";
import { missingRequiredTypes } from "../documents";
import {
  finalizeAmountInput,
  formatAmountInput,
  formatMoney,
  formatPercent,
  parseAmount,
} from "../format";
import { MAX_AMOUNT, MAX_TERM_MONTHS, MIN_TERM_MONTHS } from "../applicationLimits";
import { annuityPayment, RATE_RANGE } from "../loan";
import { DOCUMENT_TYPE_LABELS } from "../status";

const applicationSchema = z.object({
  amount: z
    .string()
    .trim()
    .refine(
      (value) => {
        const amount = parseAmount(value);
        return Number.isFinite(amount) && amount > 0 && amount <= MAX_AMOUNT;
      },
      `Сумма — от 0,01 до ${MAX_AMOUNT.toLocaleString("ru-RU")} ₽`,
    ),
  termMonths: z.string().refine((value) => {
    const months = Number(value);
    return Number.isInteger(months) && months >= MIN_TERM_MONTHS && months <= MAX_TERM_MONTHS;
  }, `Срок — от ${MIN_TERM_MONTHS} до ${MAX_TERM_MONTHS} месяцев`),
  purpose: z
    .string()
    .trim()
    .min(5, "Опишите цель не короче 5 символов")
    .max(255, "Не длиннее 255 символов"),
});

type ApplicationFormValues = z.infer<typeof applicationSchema>;
type Step = 1 | 2 | 3;

const STEP_LABELS: Record<Step, string> = {
  1: "Условия кредита",
  2: "Анкета заёмщика",
  3: "Документы",
};

const RATE_TEXT = formatPercent(RATE_RANGE.min);

const NEW_APPLICATION_DESCRIPTION =
  "Заполните условия и анкету заёмщика — кредитное решение придёт после отправки.";

/** Отметки на шкале срока: границы и круглые значения. */
const TERM_TICK_MONTHS = [MIN_TERM_MONTHS, 24, 48, MAX_TERM_MONTHS];

/** Положение отметки на шкале, в процентах от её ширины. */
function termTickOffset(months: number): number {
  return ((months - MIN_TERM_MONTHS) / (MAX_TERM_MONTHS - MIN_TERM_MONTHS)) * 100;
}

export function NewApplicationPage() {
  const { data: me, isPending, error, refetch } = useMe();
  const loadProblem = useProblem(error);
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const profileDocuments = useProfileDocuments();

  const [step, setStep] = useState<Step>(1);
  const [applicationId, setApplicationId] = useState<number | null>(null);
  const [selectedDocumentIds, setSelectedDocumentIds] = useState<number[] | null>(null);
  const [problem, setProblem] = useState<ApiProblem | null>(null);
  const [profileRequired, setProfileRequired] = useState(false);
  const [savingBorrower, setSavingBorrower] = useState(false);
  const [savingDraft, setSavingDraft] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  const termsForm = useForm<ApplicationFormValues>({
    resolver: zodResolver(applicationSchema),
    defaultValues: {
      amount: formatAmountInput(450000),
      termMonths: "36",
      purpose: "",
    },
  });
  const borrowerForm = useBorrowerProfileForm();
  const termsValues = useWatch({ control: termsForm.control }) as ApplicationFormValues;
  const borrowerValues = useWatch({ control: borrowerForm.control }) as BorrowerFormValues;
  const borrowerReady = isBorrowerProfileFilled(borrowerValues);

  const amount = parseAmount(termsValues.amount);
  const months = Number(termsValues.termMonths);
  const validTerms = Number.isFinite(amount) && amount > 0 && Number.isFinite(months) && months > 0;
  const monthlyPayment = validTerms ? annuityPayment(amount, months, RATE_RANGE.min) : NaN;
  const totalPayment = Number.isFinite(monthlyPayment) ? monthlyPayment * months : NaN;

  // Все документы профиля отмечены заранее: клиенту не нужно выбирать файлы вручную.
  const effectiveSelectedDocumentIds =
    selectedDocumentIds ?? (profileDocuments.data ?? []).map((document) => document.id);

  const selectedDocuments = (profileDocuments.data ?? []).filter((document) =>
    effectiveSelectedDocumentIds.includes(document.id),
  );
  const missingDocuments = missingRequiredTypes(selectedDocuments);
  const documentsReady = missingDocuments.length === 0;

  const refresh = () => {
    queryClient.invalidateQueries({ queryKey: ["applications"] });
    queryClient.invalidateQueries({ queryKey: ["profile-documents"] });
    if (applicationId !== null) {
      queryClient.invalidateQueries({ queryKey: ["application", applicationId] });
    }
  };

  const finishDraft = () => {
    if (applicationId === null) {
      return;
    }
    refresh();
    navigate(`/my/applications/${applicationId}`);
  };

  const saveTerms = useMutation({
    mutationFn: (values: ApplicationFormValues) => {
      const request = {
        amount: parseAmount(values.amount),
        termMonths: Number(values.termMonths),
        purpose: values.purpose.trim(),
      };
      return applicationId === null
        ? createApplication(request)
        : updateApplication(applicationId, request);
    },
    onSuccess: (application) => {
      setProblem(null);
      setProfileRequired(false);
      setApplicationId(application.id);
      setStep(2);
    },
    onError: async (mutationError) => {
      const parsed = await readProblem(mutationError);
      if (parsed.type === "/errors/profile-required") {
        setProfileRequired(true);
        return;
      }
      setProblem(parsed);
      applyFieldErrors(parsed, termsForm.setError);
    },
  });

  const handleBorrowerError = async (mutationError: unknown) => {
    const parsed = await readProblem(mutationError);
    setProblem(parsed);
    applyFieldErrors(parsed, borrowerForm.setError);
  };

  const continueToDocuments = async (values: BorrowerFormValues) => {
    if (applicationId === null) {
      return;
    }
    setSavingBorrower(true);
    setProblem(null);
    try {
      await saveBorrowerProfile(applicationId, toBorrowerRequest(values));
      setStep(3);
    } catch (mutationError) {
      await handleBorrowerError(mutationError);
    } finally {
      setSavingBorrower(false);
    }
  };

  const saveDraftFromTerms = (values: ApplicationFormValues) => {
    setSavingDraft(true);
    setProblem(null);
    const request = {
      amount: parseAmount(values.amount),
      termMonths: Number(values.termMonths),
      purpose: values.purpose.trim(),
    };
    const pending =
      applicationId === null
        ? createApplication(request)
        : updateApplication(applicationId, request);
    pending
      .then((application) => {
        setApplicationId(application.id);
        refresh();
        navigate(`/my/applications/${application.id}`);
      })
      .catch(async (mutationError) => {
        const parsed = await readProblem(mutationError);
        if (parsed.type === "/errors/profile-required") {
          setProfileRequired(true);
          return;
        }
        setProblem(parsed);
        applyFieldErrors(parsed, termsForm.setError);
      })
      .finally(() => setSavingDraft(false));
  };

  const handleSaveDraft = () => {
    if (step === 1) {
      void termsForm.handleSubmit(saveDraftFromTerms)();
      return;
    }
    if (applicationId === null) {
      setSavingDraft(false);
      return;
    }
    if (step === 2 && borrowerValues.monthlyIncome.trim() !== "") {
      void borrowerForm.handleSubmit(async (values) => {
        setSavingDraft(true);
        setProblem(null);
        try {
          await saveBorrowerProfile(applicationId, toBorrowerRequest(values));
          finishDraft();
        } catch (mutationError) {
          await handleBorrowerError(mutationError);
        } finally {
          setSavingDraft(false);
        }
      })();
      return;
    }
    setSavingDraft(true);
    setProblem(null);
    const ids = effectiveSelectedDocumentIds;
    const attach =
      step === 3 && ids.length > 0
        ? attachProfileDocuments(applicationId, ids)
        : Promise.resolve([]);
    attach
      .then(() => finishDraft())
      .catch(async (mutationError) => setProblem(await readProblem(mutationError)))
      .finally(() => setSavingDraft(false));
  };

  const submitDraft = async () => {
    if (applicationId === null) {
      return;
    }
    setSubmitting(true);
    setProblem(null);
    try {
      await attachProfileDocuments(applicationId, effectiveSelectedDocumentIds);
      await submitApplication(applicationId);
      finishDraft();
    } catch (mutationError) {
      setProblem(await readProblem(mutationError));
    } finally {
      setSubmitting(false);
    }
  };

  if (isPending) {
    return <LoadingBlock label="Проверяем профиль…" />;
  }

  if (error) {
    return loadProblem ? (
      <ErrorPanel problem={loadProblem} onRetry={() => void refetch()} />
    ) : (
      <LoadingBlock label="Проверяем доступ…" />
    );
  }

  if (!me?.clientProfile || profileRequired) {
    return (
      <>
        <PageHeader title="Новая заявка" description={NEW_APPLICATION_DESCRIPTION} />
        <ProfileRequiredNotice />
      </>
    );
  }

  const backDisabled = savingBorrower || savingDraft || submitting;

  return (
    <>
      <PageHeader title="Новая заявка" description={NEW_APPLICATION_DESCRIPTION} />

      <Stepper step={step} />

      {problem ? (
        <div className="mb-4">
          <Notice variant="danger" title={problem.title}>
            <p>{problem.detail}</p>
            {problem.missingDocuments?.length ? (
              <p>
                Не хватает:{" "}
                <strong>
                  {problem.missingDocuments
                    .map((type) => DOCUMENT_TYPE_LABELS[type] ?? type)
                    .join(", ")}
                </strong>
                .
              </p>
            ) : null}
          </Notice>
        </div>
      ) : null}

      <div className="split split--wide-aside">
        <div className="panel">
          <div className="panel__body">
            {step === 1 ? (
              <form
                noValidate
                onSubmit={termsForm.handleSubmit((values) => saveTerms.mutate(values))}
              >
                <h2 className="title-lg" style={{ marginBottom: "var(--space-1)" }}>
                  Параметры кредита
                </h2>
                <p className="meta" style={{ marginBottom: "var(--space-5)" }}>
                  Сумма, срок и цель попадут в кредитное решение и договор.
                </p>
                <div className="form-grid">
                  <Field
                    id="amount"
                    label="Сумма кредита"
                    required
                    hint={`До ${MAX_AMOUNT.toLocaleString("ru-RU")} ₽ · копейки через запятую`}
                    error={termsForm.formState.errors.amount?.message}
                  >
                    <div className="input-affix">
                      <Controller
                        control={termsForm.control}
                        name="amount"
                        render={({ field }) => (
                          <AmountInput
                            id="amount"
                            name={field.name}
                            ref={field.ref}
                            placeholder="300 000,00"
                            value={field.value}
                            onChange={field.onChange}
                            onBlur={() => {
                              field.onBlur();
                              termsForm.setValue("amount", finalizeAmountInput(field.value), {
                                shouldValidate: true,
                              });
                            }}
                          />
                        )}
                      />
                      <span className="input-affix__unit">₽</span>
                    </div>
                  </Field>

                  <Field
                    id="termMonths"
                    label="Срок"
                    required
                    hint="От 6 до 84 месяцев"
                    error={termsForm.formState.errors.termMonths?.message}
                  >
                    <div className="range-row">
                      <input
                        type="range"
                        id="termMonths"
                        min={MIN_TERM_MONTHS}
                        max={MAX_TERM_MONTHS}
                        step={1}
                        aria-label="Срок кредита в месяцах"
                        {...termsForm.register("termMonths")}
                      />
                      <output className="range-output" htmlFor="termMonths">
                        {termsValues.termMonths} мес.
                      </output>
                      <div className="slider-ticks" aria-hidden="true">
                        {TERM_TICK_MONTHS.map((months) => (
                          <span key={months} style={{ left: `${termTickOffset(months)}%` }}>
                            {months}
                          </span>
                        ))}
                      </div>
                    </div>
                  </Field>

                  <div className="span-2">
                    <Field
                      id="purpose"
                      label="Цель кредита"
                      required
                      hint="Коротко опишите назначение, 5–255 символов"
                      error={termsForm.formState.errors.purpose?.message}
                    >
                      <textarea
                        className="textarea"
                        id="purpose"
                        rows={3}
                        placeholder="Например, ремонт квартиры"
                        {...termsForm.register("purpose")}
                      />
                    </Field>
                  </div>
                </div>

                <div className="form-actions">
                  <button
                    type="button"
                    className="btn btn--secondary"
                    onClick={handleSaveDraft}
                    disabled={backDisabled}
                  >
                    {savingDraft ? "Сохраняем…" : "Сохранить черновик"}
                  </button>
                  <button type="submit" className="btn btn--primary" disabled={saveTerms.isPending}>
                    Далее
                    <Icon name="arrow-right" size="sm" />
                  </button>
                </div>
              </form>
            ) : null}

            {step === 2 ? (
              <form noValidate onSubmit={borrowerForm.handleSubmit(continueToDocuments)}>
                <h2 className="title-lg" style={{ marginBottom: "var(--space-1)" }}>
                  Анкета заёмщика
                </h2>
                <p className="meta" style={{ marginBottom: "var(--space-5)" }}>
                  Доход и занятость попадут в анкету заёмщика.
                </p>
                <BorrowerProfileFields form={borrowerForm} />

                <div className="form-actions">
                  <div className="ds-row ds-row--wrap">
                    <button
                      type="button"
                      className="btn btn--ghost"
                      onClick={() => setStep(1)}
                      disabled={backDisabled}
                    >
                      <Icon name="arrow-left" size="sm" />
                      Назад
                    </button>
                    <button
                      type="button"
                      className="btn btn--secondary"
                      onClick={handleSaveDraft}
                      disabled={backDisabled}
                    >
                      {savingDraft ? "Сохраняем…" : "Сохранить черновик"}
                    </button>
                  </div>
                  <button
                    type="submit"
                    className="btn btn--primary"
                    disabled={!borrowerReady || backDisabled}
                  >
                    {savingBorrower ? "Сохраняем анкету…" : "Далее"}
                    <Icon name="arrow-right" size="sm" />
                  </button>
                </div>
                {!borrowerReady ? (
                  <p className="field__hint" style={{ marginTop: "var(--space-3)" }}>
                    Заполните анкету, чтобы перейти к документам.
                  </p>
                ) : null}
              </form>
            ) : null}

            {step === 3 ? (
              <div>
                <h2 className="title-lg" style={{ marginBottom: "var(--space-1)" }}>
                  Документы
                </h2>
                <p className="meta" style={{ marginBottom: "var(--space-5)" }}>
                  Выберите документы из профиля или загрузите новые. Всё, что загрузите здесь,
                  сохранится в профиле и пригодится в следующих заявках.
                </p>

                <ProfileDocumentLibrary
                  selectable
                  selectedIds={effectiveSelectedDocumentIds}
                  onSelectionChange={setSelectedDocumentIds}
                />

                <div className="form-actions">
                  <div className="ds-row ds-row--wrap">
                    <button
                      type="button"
                      className="btn btn--ghost"
                      onClick={() => setStep(2)}
                      disabled={savingDraft || submitting}
                    >
                      <Icon name="arrow-left" size="sm" />
                      Назад
                    </button>
                    <button
                      type="button"
                      className="btn btn--secondary"
                      onClick={handleSaveDraft}
                      disabled={savingDraft || submitting}
                    >
                      {savingDraft ? "Сохраняем…" : "Сохранить черновик"}
                    </button>
                  </div>
                  <button
                    type="button"
                    className="btn btn--primary"
                    onClick={() => void submitDraft()}
                    disabled={!documentsReady || submitting || savingDraft}
                  >
                    {submitting ? "Отправляем…" : "Отправить заявку"}
                  </button>
                </div>
                {!documentsReady ? (
                  <p className="field__hint" style={{ marginTop: "var(--space-3)" }}>
                    Отметьте или загрузите:{" "}
                    {missingDocuments.map((type) => DOCUMENT_TYPE_LABELS[type]).join(", ")}.
                  </p>
                ) : null}
              </div>
            ) : null}
          </div>
        </div>

        <aside className="calc-panel">
          <div className="eyebrow">Предварительный расчёт</div>
          <div className="calc-panel__amount">{formatMoney(validTerms ? amount : 0)}</div>
          <div className="meta" style={{ marginTop: 2 }}>
            Срок {Number.isFinite(months) ? months : 0} мес. · ставка от {RATE_TEXT}
          </div>
          <div className="summary-rows">
            <div className="summary-row">
              <span className="summary-row__label">Ежемесячный платёж</span>
              <span className="summary-row__value">
                {Number.isFinite(monthlyPayment) ? formatMoney(monthlyPayment) : "—"}
              </span>
            </div>
            <div className="summary-row">
              <span className="summary-row__label">Проценты за срок</span>
              <span className="summary-row__value">
                {Number.isFinite(totalPayment) ? formatMoney(totalPayment - amount) : "—"}
              </span>
            </div>
            <div className="summary-row summary-row--total">
              <span className="summary-row__label">Всего к возврату</span>
              <span className="summary-row__value">
                {Number.isFinite(totalPayment) ? formatMoney(totalPayment) : "—"}
              </span>
            </div>
          </div>
          <div style={{ marginTop: "var(--space-5)" }}>
            <Notice>
              Расчёт предварительный: точные условия банк подтвердит при рассмотрении заявки.
            </Notice>
          </div>
        </aside>
      </div>
    </>
  );
}

function Stepper({ step }: { step: Step }) {
  const steps: Step[] = [1, 2, 3];
  return (
    <div className="stepper" aria-label="Шаги заявки">
      {steps.map((value, index) => (
        <Fragment key={value}>
          <div className={`step${value === step ? " is-current" : value < step ? " is-done" : ""}`}>
            <span className="step__num">{value}</span>
            <span>{STEP_LABELS[value]}</span>
          </div>
          {index < steps.length - 1 ? <span className="step-line" aria-hidden="true" /> : null}
        </Fragment>
      ))}
    </div>
  );
}
