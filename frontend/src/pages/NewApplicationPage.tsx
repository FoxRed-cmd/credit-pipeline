import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Alert, Button, Card, Col, Form, Row } from "react-bootstrap";
import { useForm, useWatch } from "react-hook-form";
import { Link, useNavigate } from "react-router-dom";
import { z } from "zod";
import {
  createApplication,
  saveBorrowerProfile,
  submitApplication,
  updateApplication,
} from "../api/client";
import { applyFieldErrors, readProblem, type ApiProblem } from "../api/errors";
import { useMe } from "../api/hooks";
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
import { formatMoney, parseAmount } from "../format";
import { MAX_AMOUNT, MAX_TERM_MONTHS, MIN_TERM_MONTHS } from "../applicationLimits";
import { annuityPayment, RATE_RANGE } from "../loan";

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

export function NewApplicationPage() {
  const { data: me, isPending, error, refetch } = useMe();
  const loadProblem = useProblem(error);
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const [step, setStep] = useState<1 | 2>(1);
  const [applicationId, setApplicationId] = useState<number | null>(null);
  const [applicationNumber, setApplicationNumber] = useState<string | null>(null);
  const [problem, setProblem] = useState<ApiProblem | null>(null);
  const [profileRequired, setProfileRequired] = useState(false);
  const [saving, setSaving] = useState(false);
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

  const finishDraft = () => {
    if (applicationId === null) {
      return;
    }
    queryClient.invalidateQueries({ queryKey: ["applications"] });
    queryClient.invalidateQueries({ queryKey: ["application", applicationId] });
    navigate(`/my/applications/${applicationId}`);
  };

  const handleBorrowerError = async (mutationError: unknown) => {
    const parsed = await readProblem(mutationError);
    setProblem(parsed);
    applyFieldErrors(parsed, borrowerForm.setError);
  };

  const saveDraftProfile = async (values: BorrowerFormValues) => {
    if (applicationId === null) {
      return;
    }
    setSaving(true);
    setProblem(null);
    try {
      await saveBorrowerProfile(applicationId, toBorrowerRequest(values));
      finishDraft();
    } catch (mutationError) {
      await handleBorrowerError(mutationError);
    } finally {
      setSaving(false);
    }
  };

  const handleSaveDraft = () => {
    if (borrowerValues.monthlyIncome.trim() === "") {
      finishDraft();
      return;
    }
    void borrowerForm.handleSubmit(saveDraftProfile)();
  };

  const submitDraft = async (values: BorrowerFormValues) => {
    if (applicationId === null) {
      return;
    }
    setSubmitting(true);
    setProblem(null);
    try {
      await saveBorrowerProfile(applicationId, toBorrowerRequest(values));
      await submitApplication(applicationId);
      finishDraft();
    } catch (mutationError) {
      await handleBorrowerError(mutationError);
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
        eyebrow={`Шаг ${step} из 2`}
        title={step === 1 ? "Условия кредита" : "Анкета заёмщика"}
        description={
          step === 1
            ? "Сумма, срок и цель. Платёж и ставка уточнятся после скоринга."
            : applicationNumber
              ? `Заявка ${applicationNumber}. Без анкеты скоринг и ПДН не считаются.`
              : "Без анкеты скоринг и ПДН не считаются."
        }
        actions={
          <Link className="btn btn-outline-secondary" to="/my/applications">
            К моим заявкам
          </Link>
        }
      />

      {problem ? (
        <Alert variant="danger">
          <strong>{problem.title}.</strong> {problem.detail}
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
                      <strong>{termsValues.termMonths} мес.</strong>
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
      ) : (
        <Card className="form-card">
          <Card.Body>
            <BorrowerProfileFields form={borrowerForm} />
            <div className="form-actions">
              <Button
                variant="outline-secondary"
                onClick={() => setStep(1)}
                disabled={saving || submitting}
              >
                Назад
              </Button>
              <Button
                variant="outline-primary"
                onClick={handleSaveDraft}
                disabled={saving || submitting}
              >
                {saving ? "Сохраняем…" : "Сохранить черновик"}
              </Button>
              {borrowerReady ? (
                <Button
                  variant="success"
                  onClick={borrowerForm.handleSubmit(submitDraft)}
                  disabled={submitting || saving}
                >
                  {submitting ? "Отправляем…" : "Отправить заявку"}
                </Button>
              ) : (
                <span className="form-hint">Заполните анкету, чтобы отправить заявку.</span>
              )}
            </div>
          </Card.Body>
        </Card>
      )}
    </>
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
