import { useQueryClient } from "@tanstack/react-query";
import { useState, type FormEvent } from "react";
import { Alert, Button, Card, Col, Form, Row, Table } from "react-bootstrap";
import { Link, useParams } from "react-router-dom";
import {
  deleteDocument,
  saveBorrowerProfile,
  submitApplication,
  uploadDocument,
} from "../api/client";
import { applyFieldErrors, readProblem, type ApiProblem } from "../api/errors";
import type { DocumentType } from "../api/generated";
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
import { formatDate, formatDateTime, formatBytes, formatMoney } from "../format";
import { DOCUMENT_TYPE_LABELS, EVENT_LABELS, STATUS_LABELS } from "../status";

const MAX_DOCUMENT_BYTES = 10 * 1024 * 1024;
const DOCUMENT_TYPES: DocumentType[] = ["PASSPORT", "INCOME_PROOF", "EMPLOYMENT_PROOF", "OTHER"];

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
  const [docType, setDocType] = useState<DocumentType>("PASSPORT");
  const [documentFile, setDocumentFile] = useState<File | null>(null);
  const [draggingDocument, setDraggingDocument] = useState(false);
  const [fileInputKey, setFileInputKey] = useState(0);
  const [uploading, setUploading] = useState(false);
  const [deletingDocumentId, setDeletingDocumentId] = useState<number | null>(null);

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
  const canUploadDocuments = application.allowedOperations.includes("uploadDocuments");
  const canDeleteDocuments = application.allowedOperations.includes("deleteDocument");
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

  const handleUploadDocument = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!documentFile) {
      return;
    }
    if (documentFile.size > MAX_DOCUMENT_BYTES) {
      setActionProblem({
        type: "/errors/document-too-large",
        title: "Файл слишком большой",
        status: 413,
        detail: "Максимальный размер документа — 10 МБ.",
      });
      return;
    }
    setUploading(true);
    setActionProblem(null);
    try {
      await uploadDocument(id, documentFile, docType);
      setDocumentFile(null);
      setFileInputKey((key) => key + 1);
      setNotice("Документ загружен. Если пакет стал полным, заявка продолжится автоматически.");
      refresh();
    } catch (mutationError) {
      setActionProblem(await readProblem(mutationError));
    } finally {
      setUploading(false);
    }
  };

  const handleDeleteDocument = async (documentId: number) => {
    setDeletingDocumentId(documentId);
    setActionProblem(null);
    try {
      await deleteDocument(id, documentId);
      setNotice("Документ удалён.");
      refresh();
    } catch (mutationError) {
      setActionProblem(await readProblem(mutationError));
    } finally {
      setDeletingDocumentId(null);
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

          <Card className="form-card mb-4">
            <Card.Body>
              <div className="d-flex justify-content-between align-items-start gap-3">
                <h2 className="h4">Документы</h2>
                <span className="text-muted small">{application.documents.length} шт.</span>
              </div>

              {application.status === "NEEDS_DOCUMENTS" ? (
                <Alert variant="warning">
                  Банк запросил документы. Загрузите паспорт, подтверждение дохода и подтверждение
                  занятости — после последнего файла заявка продолжится автоматически.
                </Alert>
              ) : null}

              {application.documents.length === 0 ? (
                <p className="text-muted">
                  Документов пока нет. Пакет полон, когда приложены паспорт, подтверждение дохода и
                  занятости.
                </p>
              ) : (
                <div className="table-responsive">
                  <Table size="sm" className="align-middle mb-3">
                    <thead>
                      <tr>
                        <th>Тип</th>
                        <th>Файл</th>
                        <th>Размер</th>
                        <th>Загружен</th>
                        <th />
                      </tr>
                    </thead>
                    <tbody>
                      {application.documents.map((document) => (
                        <tr key={document.id}>
                          <td>{DOCUMENT_TYPE_LABELS[document.docType] ?? document.docType}</td>
                          <td>
                            <a href={document.downloadUrl} target="_blank" rel="noreferrer">
                              {document.fileName}
                            </a>
                          </td>
                          <td>{formatBytes(document.sizeBytes)}</td>
                          <td>{formatDateTime(document.uploadedAt)}</td>
                          <td className="text-end">
                            {canDeleteDocuments ? (
                              <Button
                                variant="outline-danger"
                                size="sm"
                                disabled={deletingDocumentId === document.id}
                                onClick={() => void handleDeleteDocument(document.id)}
                              >
                                {deletingDocumentId === document.id ? "Удаляем…" : "Удалить"}
                              </Button>
                            ) : null}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </Table>
                </div>
              )}

              {canUploadDocuments ? (
                <form onSubmit={handleUploadDocument}>
                  <Row className="g-2 align-items-end">
                    <Col sm={4}>
                      <Form.Label className="small text-muted mb-1">Тип документа</Form.Label>
                      <Form.Select
                        value={docType}
                        onChange={(event) => setDocType(event.target.value as DocumentType)}
                      >
                        {DOCUMENT_TYPES.map((type) => (
                          <option key={type} value={type}>
                            {DOCUMENT_TYPE_LABELS[type]}
                          </option>
                        ))}
                      </Form.Select>
                    </Col>
                    <Col sm={6}>
                      <Form.Label className="small text-muted mb-1">Файл</Form.Label>
                      <div
                        className={`document-drop${draggingDocument ? " document-drop--active" : ""}`}
                        onDragOver={(event) => {
                          event.preventDefault();
                          setDraggingDocument(true);
                        }}
                        onDragLeave={() => setDraggingDocument(false)}
                        onDrop={(event) => {
                          event.preventDefault();
                          setDraggingDocument(false);
                          const dropped = event.dataTransfer.files?.[0];
                          if (dropped) {
                            setDocumentFile(dropped);
                          }
                        }}
                      >
                        <Form.Control
                          key={fileInputKey}
                          type="file"
                          accept=".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png"
                          onChange={(event) =>
                            setDocumentFile((event.target as HTMLInputElement).files?.[0] ?? null)
                          }
                        />
                        <Form.Text className="text-muted">
                          PDF, JPEG или PNG до 10 МБ. Можно перетащить файл сюда.
                        </Form.Text>
                      </div>
                    </Col>
                    <Col sm={2}>
                      <Button type="submit" className="w-100" disabled={!documentFile || uploading}>
                        {uploading ? "Загружаем…" : "Загрузить"}
                      </Button>
                    </Col>
                  </Row>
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
