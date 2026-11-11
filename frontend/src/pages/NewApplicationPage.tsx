import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation } from "@tanstack/react-query";
import { useState } from "react";
import { Alert, Button, Card, Col, Form, Row } from "react-bootstrap";
import { useForm } from "react-hook-form";
import { Link } from "react-router-dom";
import { z } from "zod";
import { createApplication } from "../api/client";
import { applyFieldErrors, readProblem, type ApiProblem } from "../api/errors";
import { useMe } from "../api/hooks";
import { useProblem } from "../api/useProblem";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { PageHeader } from "../components/PageChrome";
import { ProfileRequiredNotice } from "../components/ProfileRequiredNotice";

const applicationSchema = z.object({
  amount: z
    .string()
    .trim()
    .refine((value) => {
      const amount = Number(value.replace(",", "."));
      return Number.isFinite(amount) && amount > 0 && amount <= 5_000_000;
    }, "Сумма — от 0,01 до 5 000 000 ₽"),
  termMonths: z.string().refine((value) => {
    const months = Number(value);
    return Number.isInteger(months) && months >= 6 && months <= 84;
  }, "Срок — от 6 до 84 месяцев"),
  purpose: z
    .string()
    .trim()
    .min(5, "Опишите цель не короче 5 символов")
    .max(255, "Не длиннее 255 символов"),
});

type ApplicationFormValues = z.infer<typeof applicationSchema>;

const TERMS = Array.from({ length: 79 }, (_, index) => index + 6);

export function NewApplicationPage() {
  const { data: me, isPending, error, refetch } = useMe();
  const loadProblem = useProblem(error);
  const [problem, setProblem] = useState<ApiProblem | null>(null);
  const [profileRequired, setProfileRequired] = useState(false);
  const [number, setNumber] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<ApplicationFormValues>({
    resolver: zodResolver(applicationSchema),
    defaultValues: { amount: "450000", termMonths: "36", purpose: "" },
  });

  const mutation = useMutation({
    mutationFn: (values: ApplicationFormValues) =>
      createApplication({
        amount: Number(values.amount.replace(",", ".")),
        termMonths: Number(values.termMonths),
        purpose: values.purpose.trim(),
      }),
    onSuccess: (created) => {
      setProblem(null);
      setProfileRequired(false);
      setNumber(created.number);
    },
    onError: async (error) => {
      setNumber(null);
      const parsed = await readProblem(error);
      if (parsed.type === "/errors/profile-required") {
        setProfileRequired(true);
        return;
      }
      setProblem(parsed);
      applyFieldErrors(parsed, setError);
    },
  });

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

  if (number) {
    return (
      <>
        <PageHeader eyebrow="Новая заявка" title="Черновик создан" />
        <Alert variant="success">
          <Alert.Heading>Заявка {number}</Alert.Heading>
          <p className="mb-3">
            Черновик сохранён. Анкета заёмщика, документы и отправка появятся в следующем обновлении
            карточки заявки.
          </p>
          <Link className="btn btn-success" to="/my/applications">
            К моим заявкам
          </Link>
        </Alert>
      </>
    );
  }

  return (
    <>
      <PageHeader
        eyebrow="Новая заявка"
        title="Условия кредита"
        description="Сумма, срок и цель. Ставка и платёж будут рассчитаны после анкеты и скоринга."
      />
      {problem ? (
        <Alert variant="danger">
          <strong>{problem.title}.</strong> {problem.detail}
        </Alert>
      ) : null}
      <Card className="form-card">
        <Card.Body>
          <Form noValidate onSubmit={handleSubmit((values) => mutation.mutate(values))}>
            <Row className="g-3">
              <Col md={6}>
                <Form.Group controlId="amount">
                  <Form.Label>Сумма, ₽</Form.Label>
                  <Form.Control
                    inputMode="decimal"
                    isInvalid={Boolean(errors.amount)}
                    {...register("amount")}
                  />
                  <Form.Control.Feedback type="invalid">
                    {errors.amount?.message}
                  </Form.Control.Feedback>
                </Form.Group>
              </Col>
              <Col md={6}>
                <Form.Group controlId="termMonths">
                  <Form.Label>Срок, месяцев</Form.Label>
                  <Form.Select isInvalid={Boolean(errors.termMonths)} {...register("termMonths")}>
                    {TERMS.map((term) => (
                      <option key={term} value={term}>
                        {term}
                      </option>
                    ))}
                  </Form.Select>
                  <Form.Control.Feedback type="invalid">
                    {errors.termMonths?.message}
                  </Form.Control.Feedback>
                </Form.Group>
              </Col>
              <Col xs={12}>
                <Form.Group controlId="purpose">
                  <Form.Label>Цель кредита</Form.Label>
                  <Form.Control
                    as="textarea"
                    rows={3}
                    isInvalid={Boolean(errors.purpose)}
                    placeholder="Например, ремонт квартиры"
                    {...register("purpose")}
                  />
                  <Form.Control.Feedback type="invalid">
                    {errors.purpose?.message}
                  </Form.Control.Feedback>
                </Form.Group>
              </Col>
            </Row>
            <div className="form-actions">
              <Button type="submit" disabled={isSubmitting || mutation.isPending}>
                {mutation.isPending ? "Создаём…" : "Создать черновик"}
              </Button>
              <Link className="btn btn-outline-secondary" to="/my/applications">
                Отмена
              </Link>
            </div>
          </Form>
        </Card.Body>
      </Card>
    </>
  );
}
