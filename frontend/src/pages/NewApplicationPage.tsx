import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Alert, Button, Card, Col, Form, Row } from "react-bootstrap";
import { useForm, useWatch } from "react-hook-form";
import { Link, useNavigate } from "react-router-dom";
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
import { BorrowerProfileFields } from "../components/BorrowerProfileFields";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { PageHeader } from "../components/PageChrome";
import { ProfileRequiredNotice } from "../components/ProfileRequiredNotice";
import { ProfileDocumentLibrary } from "../components/ProfileDocumentLibrary";
import { missingRequiredTypes } from "../documents";
import { formatMoney, parseAmount } from "../format";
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

export function NewApplicationPage() {
  const { data: me, isPending, error, refetch } = useMe();
  const loadProblem = useProblem(error);
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const profileDocuments = useProfileDocuments();

  const [step, setStep] = useState<Step>(1);
  const [applicationId, setApplicationId] = useState<number | null>(null);
  const [applicationNumber, setApplicationNumber] = useState<string | null>(null);
  const [selectedDocumentIds, setSelectedDocumentIds] = useState<number[] | null>(null);
  const [problem, setProblem] = useState<ApiProblem | null>(null);
  const [profileRequired, setProfileRequired] = useState(false);
  const [savingBorrower, setSavingBorrower] = useState(false);
  const [savingDraft, setSavingDraft] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  const termsForm = useForm<ApplicationFormValues>({
    resolver: zodResolver(applicationSchema),
    defaultValues: { amount: "450000", termMonths: "36", purpose: "" },
  });
  const borrowerForm = useBorrowerProfileForm();
  const termsValues = useWatch({ control: termsForm.control }) as ApplicationFormValues;
  const borrowerValues = useWatch({ control: borrowerForm.control }) as BorrowerFormValues;
  const borrowerReady = isBorrowerProfileFilled(borrowerValues);

  const amount = parseAmount(termsValues.amount);
  const months = Number(termsValues.termMonths);
  const minPayment = annuityPayment(amount, months, RATE_RANGE.min);
  const maxPayment = annuityPayment(amount, months, RATE_RANGE.max);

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
      setApplicationNumber(application.number);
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

  const handleSaveDraft = () => {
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
        <PageHeader eyebrow="Новая заявка" title="Нужен профиль" />
        <ProfileRequiredNotice />
      </>
    );
  }

  return (
    <>
      <PageHeader
        eyebrow={`Шаг ${step} из 3`}
        title={STEP_LABELS[step]}
        description={
          step === 1
            ? "Сумма, срок и цель. Платёж и ставка уточнятся после скоринга."
            : step === 2
              ? applicationNumber
                ? `Заявка ${applicationNumber}. Без анкеты скоринг и ПДН не считаются.`
                : "Без анкеты скоринг и ПДН не считаются."
              : "Проверьте пакет документов. Он собирается до отправки заявки — догружать после не придётся."
        }
        actions={
          <Link className="btn btn-outline-secondary" to="/my/applications">
            К моим заявкам
          </Link>
        }
      />

      <Stepper step={step} />

      {problem ? (
        <Alert variant="danger">
          <strong>{problem.title}.</strong> {problem.detail}
          {problem.missingDocuments?.length ? (
            <div className="mt-2">
              Не хватает:{" "}
              <strong>
                {problem.missingDocuments
                  .map((type) => DOCUMENT_TYPE_LABELS[type] ?? type)
                  .join(", ")}
              </strong>
              .
            </div>
          ) : null}
        </Alert>
      ) : null}

      {step === 1 ? (
        <Row className="g-4">
          <Col lg={7}>
            <Card className="form-card">
              <Card.Body>
                <Form
                  noValidate
                  onSubmit={termsForm.handleSubmit((values) => saveTerms.mutate(values))}
                >
                  <Form.Group controlId="amount" className="mb-3">
                    <Form.Label>Сумма, ₽</Form.Label>
                    <Form.Control
                      inputMode="decimal"
                      isInvalid={Boolean(termsForm.formState.errors.amount)}
                      {...termsForm.register("amount")}
                    />
                    <Form.Control.Feedback type="invalid">
                      {termsForm.formState.errors.amount?.message}
                    </Form.Control.Feedback>
                  </Form.Group>

                  <Form.Group controlId="termMonths" className="mb-3">
                    <div className="d-flex justify-content-between">
                      <Form.Label>Срок</Form.Label>
                      <strong className="mono">{termsValues.termMonths} мес.</strong>
                    </div>
                    <Form.Range min={6} max={84} step={1} {...termsForm.register("termMonths")} />
                    <Form.Control.Feedback type="invalid">
                      {termsForm.formState.errors.termMonths?.message}
                    </Form.Control.Feedback>
                  </Form.Group>

                  <Form.Group controlId="purpose">
                    <Form.Label>Цель кредита</Form.Label>
                    <Form.Control
                      as="textarea"
                      rows={3}
                      isInvalid={Boolean(termsForm.formState.errors.purpose)}
                      placeholder="Например, ремонт квартиры"
                      {...termsForm.register("purpose")}
                    />
                    <Form.Control.Feedback type="invalid">
                      {termsForm.formState.errors.purpose?.message}
                    </Form.Control.Feedback>
                  </Form.Group>

                  <div className="form-actions">
                    <Button type="submit" disabled={saveTerms.isPending}>
                      {saveTerms.isPending ? "Сохраняем…" : "Далее — анкета"}
                    </Button>
                    <Link className="btn btn-outline-secondary" to="/my/applications">
                      Отмена
                    </Link>
                  </div>
                </Form>
              </Card.Body>
            </Card>
          </Col>
          <Col lg={5}>
            <CalculationCard
              minPayment={minPayment}
              maxPayment={maxPayment}
              amount={amount}
              months={months}
            />
          </Col>
        </Row>
      ) : null}

      {step === 2 ? (
        <Card className="form-card">
          <Card.Body>
            <BorrowerProfileFields form={borrowerForm} />
            <div className="form-actions">
              <Button
                variant="outline-secondary"
                onClick={() => setStep(1)}
                disabled={savingBorrower || savingDraft || submitting}
              >
                Назад
              </Button>
              <Button
                variant="outline-primary"
                onClick={handleSaveDraft}
                disabled={savingBorrower || savingDraft || submitting}
              >
                {savingDraft ? "Сохраняем…" : "Сохранить черновик"}
              </Button>
              <Button
                onClick={() => void borrowerForm.handleSubmit(continueToDocuments)()}
                disabled={!borrowerReady || savingBorrower || savingDraft || submitting}
              >
                {savingBorrower ? "Сохраняем анкету…" : "Далее — документы"}
              </Button>
            </div>
            {!borrowerReady ? (
              <p className="form-hint mt-3 mb-0">Заполните анкету, чтобы перейти к документам.</p>
            ) : null}
          </Card.Body>
        </Card>
      ) : null}

      {step === 3 ? (
        <Card className="form-card">
          <Card.Body>
            <div className="ds-row ds-row--between ds-row--top mb-4">
              <div>
                <h2 className="h4">Пакет документов</h2>
                <p className="meta mb-0">
                  Отмечены документы из профиля — они подтянутся в заявку автоматически. Можно снять
                  отметку или добавить новый файл.
                </p>
              </div>
              <span className={`badge badge--${documentsReady ? "ok" : "warn"}`}>
                <span className="badge__dot" aria-hidden="true" />
                {documentsReady ? "Пакет полон" : "Пакет неполный"}
              </span>
            </div>

            <ProfileDocumentLibrary
              selectable
              selectedIds={effectiveSelectedDocumentIds}
              onSelectionChange={setSelectedDocumentIds}
            />

            <div className="form-actions">
              <Button
                variant="outline-secondary"
                onClick={() => setStep(2)}
                disabled={savingDraft || submitting}
              >
                Назад
              </Button>
              <Button
                variant="outline-primary"
                onClick={handleSaveDraft}
                disabled={savingDraft || submitting}
              >
                {savingDraft ? "Сохраняем…" : "Сохранить черновик"}
              </Button>
              <Button
                onClick={() => void submitDraft()}
                disabled={!documentsReady || submitting || savingDraft}
              >
                {submitting ? "Отправляем…" : "Отправить заявку"}
              </Button>
            </div>
            {!documentsReady ? (
              <p className="form-hint mt-3 mb-0">
                Отметьте или загрузите:{" "}
                {missingDocuments.map((type) => DOCUMENT_TYPE_LABELS[type]).join(", ")}.
              </p>
            ) : null}
          </Card.Body>
        </Card>
      ) : null}
    </>
  );
}

function Stepper({ step }: { step: Step }) {
  const steps: Step[] = [1, 2, 3];
  return (
    <div className="stepper" aria-label="Шаги заявки">
      {steps.map((value, index) => (
        <span key={value} className="stepper__part">
          <span
            className={`step${value === step ? " is-current" : value < step ? " is-done" : ""}`}
          >
            <span className="step__num">{value}</span>
            <span>{STEP_LABELS[value]}</span>
          </span>
          {index < steps.length - 1 ? <span className="step-line" aria-hidden="true" /> : null}
        </span>
      ))}
    </div>
  );
}

interface CalculationCardProps {
  minPayment: number;
  maxPayment: number;
  amount: number;
  months: number;
}

function CalculationCard({ minPayment, maxPayment, amount, months }: CalculationCardProps) {
  const valid = Number.isFinite(minPayment) && Number.isFinite(maxPayment);
  return (
    <Card className="form-card calculation-card">
      <Card.Body>
        <p className="eyebrow">Предварительный расчёт</p>
        <h2 className="calculation-card__payment">
          {valid ? `${formatMoney(minPayment)} — ${formatMoney(maxPayment)}` : "—"}
        </h2>
        <p className="text-muted mb-3">
          в месяц при ставке от {RATE_RANGE.min},00 % до {RATE_RANGE.max},00 % годовых
        </p>
        <dl className="calculation-list">
          <dt>Сумма</dt>
          <dd>{formatMoney(amount)}</dd>
          <dt>Срок</dt>
          <dd>{Number.isFinite(months) ? `${months} мес.` : "—"}</dd>
          <dt>Ставка</dt>
          <dd>зависит от скорингового балла</dd>
        </dl>
        <p className="text-muted mb-0">
          Точные сумма, срок и ставка фиксируются в кредитном решении.
        </p>
      </Card.Body>
    </Card>
  );
}
