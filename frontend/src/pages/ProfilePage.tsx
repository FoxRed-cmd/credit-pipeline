import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { Alert, Button, Card, Col, Form, Row } from "react-bootstrap";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { saveProfile } from "../api/client";
import { applyFieldErrors, readProblem, type ApiProblem } from "../api/errors";
import { useMe } from "../api/hooks";
import { useProblem } from "../api/useProblem";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { PageHeader } from "../components/PageChrome";
import { ProfileDocumentLibrary } from "../components/ProfileDocumentLibrary";
import type { ClientProfileDto, MeDto } from "../api/generated";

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
    .regex(/^\+7\d{10}$/, "Телефон в формате +7XXXXXXXXXX"),
  passportSeries: z
    .string()
    .trim()
    .regex(/^\d{4}$/, "Серия паспорта — 4 цифры"),
  passportNumber: z
    .string()
    .trim()
    .regex(/^\d{6}$/, "Номер паспорта — 6 цифр"),
});

type ProfileFormValues = z.infer<typeof profileSchema>;

const EMPTY_FORM: ProfileFormValues = {
  lastName: "",
  firstName: "",
  middleName: "",
  birthDate: "",
  phone: "+7",
  passportSeries: "",
  passportNumber: "",
};

function toFormValues(profile: ClientProfileDto): ProfileFormValues {
  return {
    lastName: profile.lastName,
    firstName: profile.firstName,
    middleName: profile.middleName ?? "",
    birthDate: profile.birthDate.toISOString().slice(0, 10),
    phone: profile.phone,
    passportSeries: profile.passportSeries,
    passportNumber: profile.passportNumber,
  };
}

function isoDateYearsAgo(years: number): string {
  const date = new Date();
  date.setFullYear(date.getFullYear() - years);
  return date.toISOString().slice(0, 10);
}

const dateFormatter = new Intl.DateTimeFormat("ru-RU");

export function ProfilePage() {
  const { data: me, isPending, error, refetch } = useMe();
  const loadProblem = useProblem(error);
  const queryClient = useQueryClient();
  const [problem, setProblem] = useState<ApiProblem | null>(null);
  const [saved, setSaved] = useState(false);

  const {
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

  useEffect(() => {
    reset(profile ? toFormValues(profile) : EMPTY_FORM);
  }, [profile, reset]);

  const mutation = useMutation({
    mutationFn: (values: ProfileFormValues) => {
      const payload: ClientProfileDto = {
        ...values,
        birthDate: new Date(`${values.birthDate}T00:00:00Z`),
        middleName: values.middleName?.trim() ? values.middleName.trim() : undefined,
      };
      return saveProfile(payload);
    },
    onSuccess: (updated) => {
      setProblem(null);
      setSaved(true);
      queryClient.setQueryData<MeDto>(["me"], (current) =>
        current ? { ...current, clientProfile: updated } : current,
      );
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

  return (
    <>
      <PageHeader
        eyebrow="Профиль клиента"
        title={profile ? "Личные данные" : "Заполните профиль"}
        description={
          profile
            ? "Данные нужны для заявки и подтверждения личности перед подписанием."
            : "Профиль создаётся один раз. После этого можно подавать заявки."
        }
      />

      {profile?.documentsVerifiedAt ? (
        <Alert variant="success">
          Документы проверены: {dateFormatter.format(new Date(profile.documentsVerifiedAt))}
        </Alert>
      ) : null}

      {!profile ? (
        <Alert variant="info">
          Профиль ещё не заполнен. Заполните данные паспорта и телефон — после этого станут доступны
          заявки.
        </Alert>
      ) : null}

      {saved ? (
        <Alert variant="success" onClose={() => setSaved(false)} dismissible>
          Профиль сохранён.
        </Alert>
      ) : null}

      {problem && problem.type !== "/errors/validation-failed" ? (
        <Alert variant="danger">
          <strong>{problem.title}.</strong> {problem.detail}
        </Alert>
      ) : null}

      <Card className="form-card">
        <Card.Body>
          <Form noValidate onSubmit={handleSubmit((values) => mutation.mutate(values))}>
            <Row className="g-3">
              <Col md={4}>
                <Form.Group controlId="lastName">
                  <Form.Label>Фамилия</Form.Label>
                  <Form.Control
                    isInvalid={Boolean(errors.lastName)}
                    autoComplete="family-name"
                    {...register("lastName")}
                  />
                  <Form.Control.Feedback type="invalid">
                    {errors.lastName?.message}
                  </Form.Control.Feedback>
                </Form.Group>
              </Col>
              <Col md={4}>
                <Form.Group controlId="firstName">
                  <Form.Label>Имя</Form.Label>
                  <Form.Control
                    isInvalid={Boolean(errors.firstName)}
                    autoComplete="given-name"
                    {...register("firstName")}
                  />
                  <Form.Control.Feedback type="invalid">
                    {errors.firstName?.message}
                  </Form.Control.Feedback>
                </Form.Group>
              </Col>
              <Col md={4}>
                <Form.Group controlId="middleName">
                  <Form.Label>Отчество</Form.Label>
                  <Form.Control
                    isInvalid={Boolean(errors.middleName)}
                    autoComplete="additional-name"
                    {...register("middleName")}
                  />
                  <Form.Control.Feedback type="invalid">
                    {errors.middleName?.message}
                  </Form.Control.Feedback>
                </Form.Group>
              </Col>

              <Col md={6}>
                <Form.Group controlId="birthDate">
                  <Form.Label>Дата рождения</Form.Label>
                  <Form.Control
                    type="date"
                    min={isoDateYearsAgo(70)}
                    max={isoDateYearsAgo(18)}
                    isInvalid={Boolean(errors.birthDate)}
                    {...register("birthDate")}
                  />
                  <Form.Control.Feedback type="invalid">
                    {errors.birthDate?.message}
                  </Form.Control.Feedback>
                </Form.Group>
              </Col>
              <Col md={6}>
                <Form.Group controlId="phone">
                  <Form.Label>Телефон</Form.Label>
                  <Form.Control
                    isInvalid={Boolean(errors.phone)}
                    autoComplete="tel"
                    placeholder="+79001234567"
                    {...register("phone")}
                  />
                  <Form.Control.Feedback type="invalid">
                    {errors.phone?.message}
                  </Form.Control.Feedback>
                  <Form.Text>На этот номер придёт код подтверждения при подписании.</Form.Text>
                </Form.Group>
              </Col>

              <Col md={6}>
                <Form.Group controlId="passportSeries">
                  <Form.Label>Серия паспорта</Form.Label>
                  <Form.Control
                    inputMode="numeric"
                    maxLength={4}
                    isInvalid={Boolean(errors.passportSeries)}
                    {...register("passportSeries")}
                  />
                  <Form.Control.Feedback type="invalid">
                    {errors.passportSeries?.message}
                  </Form.Control.Feedback>
                </Form.Group>
              </Col>
              <Col md={6}>
                <Form.Group controlId="passportNumber">
                  <Form.Label>Номер паспорта</Form.Label>
                  <Form.Control
                    inputMode="numeric"
                    maxLength={6}
                    isInvalid={Boolean(errors.passportNumber)}
                    {...register("passportNumber")}
                  />
                  <Form.Control.Feedback type="invalid">
                    {errors.passportNumber?.message}
                  </Form.Control.Feedback>
                </Form.Group>
              </Col>
            </Row>

            <div className="form-actions">
              <Button type="submit" disabled={isSubmitting || mutation.isPending}>
                {mutation.isPending ? "Сохраняем…" : "Сохранить профиль"}
              </Button>
            </div>
          </Form>
        </Card.Body>
      </Card>

      {profile ? (
        <Card className="form-card mt-4">
          <Card.Body>
            <div className="ds-row ds-row--between ds-row--top">
              <div>
                <h2 className="h4">Документы профиля</h2>
                <p className="meta mb-0">
                  Загрузите паспорт, подтверждение дохода и занятости один раз. В новой заявке они
                  подтянутся автоматически — повторно загружать не нужно.
                </p>
              </div>
            </div>
            <div className="mt-4">
              <ProfileDocumentLibrary />
            </div>
          </Card.Body>
        </Card>
      ) : null}
    </>
  );
}
