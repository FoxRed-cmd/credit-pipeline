import { useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Alert, Button, Card, Col, Row } from "react-bootstrap";
import { Link, useParams } from "react-router-dom";
import { saveBorrowerProfile, submitApplication } from "../api/client";
import { applyFieldErrors, readProblem, type ApiProblem } from "../api/errors";
import { useApplication } from "../api/hooks";
import { useProblem } from "../api/useProblem";
import {
  EMPLOYMENT_LABELS,
  INCOME_CONFIRMATION_LABELS,
  borrowerProfileFormValues,
  toBorrowerRequest,
  useBorrowerProfileForm,
  type BorrowerFormValues,
} from "../borrowerProfile";
import { BorrowerProfileFields } from "../components/BorrowerProfileFields";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { PageHeader } from "../components/PageChrome";
import { StatusBadge } from "../components/StatusBadge";
import { formatDate, formatDateTime, formatMoney } from "../format";
import { EVENT_LABELS, STATUS_LABELS } from "../status";

export function ApplicationCardPage() {
  const { id: idParam } = useParams();
  const id = Number(idParam);
  const { data: application, isPending, error, refetch } = useApplication(id);
  const problem = useProblem(error);
  const queryClient = useQueryClient();
  const borrowerForm = useBorrowerProfileForm(application?.profile);

  const [editing, setEditing] = useState(false);
  const [actionProblem, setActionProblem] = useState<ApiProblem | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  if (!Number.isFinite(id)) {
    return (
      <>
        <PageHeader eyebrow="Моя заявка" title="Заявка не найдена" />
        <Link className="btn btn-outline-secondary" to="/my/applications">
          К моим заявкам
        </Link>
      </>
    );
  }

  if (isPending) {
    return <LoadingBlock label="Загружаем заявку…" />;
  }

  if (error || !application) {
    return problem ? (
      <ErrorPanel problem={problem} onRetry={() => void refetch()} />
    ) : (
      <LoadingBlock label="Загружаем заявку…" />
    );
  }

  const canEditProfile = application.allowedOperations.includes("editProfile");
  const canSubmit = application.allowedOperations.includes("submit");
  const isDraft = application.status === "DRAFT";

  const refresh = () => {
    queryClient.invalidateQueries({ queryKey: ["application", id] });
    queryClient.invalidateQueries({ queryKey: ["applications"] });
  };

  const saveProfile = async (values: BorrowerFormValues) => {
    setSaving(true);
    setActionProblem(null);
    try {
      await saveBorrowerProfile(id, toBorrowerRequest(values));
      setEditing(false);
      setNotice("Анкета сохранена.");
      refresh();
    } catch (mutationError) {
      const parsed = await readProblem(mutationError);
      setActionProblem(parsed);
      applyFieldErrors(parsed, borrowerForm.setError);
    } finally {
      setSaving(false);
    }
  };

  const handleSubmit = async () => {
    setSubmitting(true);
    setActionProblem(null);
    try {
      await submitApplication(id);
      setNotice("Заявка отправлена. Дальше её ведёт конвейер банка.");
      refresh();
    } catch (mutationError) {
      setActionProblem(await readProblem(mutationError));
    } finally {
      setSubmitting(false);
    }
  };

  const firstChange = application.history[0];

  return (
    <>
      <PageHeader
        eyebrow={`Заявка ${application.number}`}
        title={application.purpose}
        description={`Создана ${formatDate(firstChange?.changedAt)} · ${application.termMonths} мес.`}
        actions={
          <div className="d-flex align-items-center gap-2">
            <StatusBadge status={application.status} />
            <Link className="btn btn-outline-secondary" to="/my/applications">
              К списку
            </Link>
          </div>
        }
      />

      {notice ? <Alert variant="success">{notice}</Alert> : null}
      {actionProblem ? (
        <Alert variant="danger">
          <strong>{actionProblem.title}.</strong> {actionProblem.detail}
        </Alert>
      ) : null}

      <Row className="g-4">
        <Col lg={8}>
          <Card className="form-card mb-4">
            <Card.Body>
              <h2 className="h4">Условия</h2>
              <dl className="summary-list">
                <dt>Сумма</dt>
                <dd>{formatMoney(application.amount)}</dd>
                <dt>Срок</dt>
                <dd>{application.termMonths} мес.</dd>
                <dt>Статус</dt>
                <dd>{STATUS_LABELS[application.status]}</dd>
                <dt>Клиент</dt>
                <dd>
                  {application.client.fullName}
                  <span className="text-muted"> · {application.client.phone}</span>
                </dd>
              </dl>
            </Card.Body>
          </Card>

          <Card className="form-card mb-4">
            <Card.Body>
              <div className="d-flex justify-content-between align-items-start gap-3">
                <h2 className="h4">Анкета заёмщика</h2>
                {canEditProfile && !editing ? (
                  <Button variant="outline-primary" size="sm" onClick={() => setEditing(true)}>
                    {application.profile ? "Изменить анкету" : "Заполнить анкету"}
                  </Button>
                ) : null}
              </div>

              {!application.profile ? (
                <p className="text-muted mb-0">
                  Анкета не заполнена. Без неё скоринг и ПДН не считаются, а заявку нельзя
                  отправить.
                </p>
              ) : (
                <dl className="summary-list">
                  <dt>Месячный доход</dt>
                  <dd>{formatMoney(application.profile.monthlyIncome)}</dd>
                  <dt>Подтверждение дохода</dt>
                  <dd>{INCOME_CONFIRMATION_LABELS[application.profile.incomeConfirmation]}</dd>
                  <dt>Занятость</dt>
                  <dd>{EMPLOYMENT_LABELS[application.profile.employmentType]}</dd>
                  <dt>Начало занятости</dt>
                  <dd>{formatDate(application.profile.employmentStartDate)}</dd>
                  <dt>Существующие платежи</dt>
                  <dd>{formatMoney(application.profile.existingMonthlyPayments)}</dd>
                </dl>
              )}

              {editing ? (
                <form className="mt-3" noValidate onSubmit={borrowerForm.handleSubmit(saveProfile)}>
                  <BorrowerProfileFields form={borrowerForm} />
                  <div className="form-actions">
                    <Button type="submit" disabled={saving}>
                      {saving ? "Сохраняем…" : "Сохранить анкету"}
                    </Button>
                    <Button
                      variant="outline-secondary"
                      type="button"
                      onClick={() => {
                        borrowerForm.reset(borrowerProfileFormValues(application.profile));
                        setEditing(false);
                      }}
                    >
                      Отмена
                    </Button>
                  </div>
                </form>
              ) : null}
            </Card.Body>
          </Card>

          <Card className="form-card">
            <Card.Body>
              <h2 className="h4">Хронология</h2>
              <ol className="timeline">
                {application.history.map((change, index) => (
                  <li key={`${change.event}-${index}`} className="timeline__item">
                    <span className="timeline__dot" aria-hidden="true" />
                    <div>
                      <strong>{EVENT_LABELS[change.event] ?? change.event}</strong>
                      <div className="text-muted">
                        {STATUS_LABELS[change.to]} · {formatDateTime(change.changedAt)} ·{" "}
                        {change.changedBy ?? "система"}
                      </div>
                      {change.comment ? <p className="mb-0">{change.comment}</p> : null}
                    </div>
                  </li>
                ))}
              </ol>
            </Card.Body>
          </Card>
        </Col>

        <Col lg={4}>
          <Card className="form-card">
            <Card.Body>
              <h2 className="h4">Действия</h2>
              <div className="d-grid gap-2">
                {canSubmit ? (
                  <Button
                    variant="success"
                    onClick={() => void handleSubmit()}
                    disabled={submitting}
                  >
                    {submitting ? "Отправляем…" : "Отправить заявку"}
                  </Button>
                ) : null}
                {isDraft && !canSubmit ? (
                  <Alert variant="info" className="mb-0">
                    Заполните анкету, чтобы отправить заявку.
                  </Alert>
                ) : null}
                {!isDraft ? (
                  <p className="text-muted mb-0">Дальнейшие шаги выполняет конвейер банка.</p>
                ) : null}
              </div>
            </Card.Body>
          </Card>
        </Col>
      </Row>
    </>
  );
}
