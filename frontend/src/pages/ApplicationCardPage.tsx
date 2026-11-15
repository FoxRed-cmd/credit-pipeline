import { useQueryClient } from "@tanstack/react-query";
import { useEffect, useRef, useState, type FormEvent } from "react";
import { Alert, Button, Card, Col, Form, Modal, Row, Table } from "react-bootstrap";
import { Link, useParams, useSearchParams } from "react-router-dom";
import {
  attachProfileDocuments,
  confirmIdentityVerification,
  declineApplication,
  deleteDocument,
  downloadContract,
  saveBorrowerProfile,
  signContract,
  startIdentityVerification,
  submitApplication,
  uploadDocument,
} from "../api/client";
import { applyFieldErrors, readProblem, type ApiProblem } from "../api/errors";
import type { DocumentType, IdentityChallengeDto } from "../api/generated";
import { useApplication, useProfileDocuments } from "../api/hooks";
import { useProblem } from "../api/useProblem";
import { needsStepUp, stepUp } from "../auth/keycloak";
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
import { REQUIRED_DOCUMENT_TYPES, missingRequiredTypes } from "../documents";
import { formatDate, formatDateTime, formatBytes, formatMoney } from "../format";
import { useNotificationsRealtime } from "../notifications/notificationsContext";
import { DOCUMENT_TYPE_LABELS, EVENT_LABELS, STATUS_LABELS } from "../status";

const MAX_DOCUMENT_BYTES = 10 * 1024 * 1024;
const DOCUMENT_TYPES: DocumentType[] = ["PASSPORT", "INCOME_PROOF", "EMPLOYMENT_PROOF", "OTHER"];

function formatSeconds(totalSeconds: number): string {
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  return `${String(minutes).padStart(2, "0")}:${String(seconds).padStart(2, "0")}`;
}

export function ApplicationCardPage() {
  const { id: idParam } = useParams();
  const id = Number(idParam);
  const { data: application, isPending, error, refetch } = useApplication(id);
  const problem = useProblem(error);
  const queryClient = useQueryClient();
  const { subscribeToApplication } = useNotificationsRealtime();
  const borrowerForm = useBorrowerProfileForm(application?.profile);
  const profileDocuments = useProfileDocuments();
  const [searchParams, setSearchParams] = useSearchParams();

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

  const [challenge, setChallenge] = useState<IdentityChallengeDto | null>(null);
  const [otpCode, setOtpCode] = useState("");
  const [otpNow, setOtpNow] = useState(() => Date.now());
  const [startingVerification, setStartingVerification] = useState(false);
  const [confirmingCode, setConfirmingCode] = useState(false);
  const [showSignDialog, setShowSignDialog] = useState(false);
  const [signing, setSigning] = useState(false);
  const [showDeclineDialog, setShowDeclineDialog] = useState(false);
  const [declineReason, setDeclineReason] = useState("");
  const [declining, setDeclining] = useState(false);
  const [downloading, setDownloading] = useState(false);
  const [now, setNow] = useState(() => Date.now());
  const autoStarted = useRef(false);
  const profileAttached = useRef(false);

  useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), 30_000);
    return () => window.clearInterval(timer);
  }, []);

  useEffect(() => {
    if (!challenge) {
      return;
    }
    const timer = window.setInterval(() => setOtpNow(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, [challenge]);

  // Открытая карточка получает смену статуса по топику и перечитывает себя через REST.
  useEffect(() => {
    if (!Number.isFinite(id)) {
      return;
    }
    return subscribeToApplication(id, () => {
      queryClient.invalidateQueries({ queryKey: ["application", id] });
      queryClient.invalidateQueries({ queryKey: ["applications"] });
      queryClient.invalidateQueries({ queryKey: ["dashboard"] });
    });
  }, [id, queryClient, subscribeToApplication]);

  const refresh = () => {
    queryClient.invalidateQueries({ queryKey: ["application", id] });
    queryClient.invalidateQueries({ queryKey: ["applications"] });
    queryClient.invalidateQueries({ queryKey: ["dashboard"] });
    queryClient.invalidateQueries({ queryKey: ["profile-documents"] });
  };

  // Черновик без документов сам подтягивает библиотеку профиля: клиенту не нужно
  // повторно выбирать файлы, а пакет собирается до отправки.
  useEffect(() => {
    if (!application || profileAttached.current) {
      return;
    }
    if (application.status !== "DRAFT") {
      return;
    }
    const library = profileDocuments.data ?? [];
    if (library.length === 0) {
      return;
    }
    const present = new Set(application.documents.map((document) => document.docType));
    // Подтягиваем только недостающие обязательные типы: дополнительные файлы клиент выбирает сам.
    const toAttach = library.filter(
      (document) =>
        REQUIRED_DOCUMENT_TYPES.includes(document.docType) && !present.has(document.docType),
    );
    if (toAttach.length === 0) {
      return;
    }
    profileAttached.current = true;
    void attachProfileDocuments(
      id,
      toAttach.map((document) => document.id),
    )
      .then(() => {
        queryClient.invalidateQueries({ queryKey: ["application", id] });
        queryClient.invalidateQueries({ queryKey: ["applications"] });
        queryClient.invalidateQueries({ queryKey: ["profile-documents"] });
      })
      .catch(async (mutationError) => setActionProblem(await readProblem(mutationError)));
  }, [application, id, profileDocuments.data, queryClient]);

  const startVerification = async () => {
    if (needsStepUp()) {
      await stepUp(`${window.location.pathname}?action=sign`);
      return;
    }
    setStartingVerification(true);
    setActionProblem(null);
    try {
      setChallenge(await startIdentityVerification(id));
      setOtpCode("");
    } catch (mutationError) {
      setActionProblem(await readProblem(mutationError));
    } finally {
      setStartingVerification(false);
    }
  };

  const requestedAction = searchParams.get("action");

  // Возврат из Keycloak после step-up ведёт на карточку с action=sign: сразу просим код.
  useEffect(() => {
    if (requestedAction !== "sign" || !application || autoStarted.current) {
      return;
    }
    if (!application.allowedOperations.includes("verifyIdentity") || needsStepUp()) {
      return;
    }
    autoStarted.current = true;
    setSearchParams({}, { replace: true });
    // setTimeout выводит установку состояния из тела эффекта: lint справедливо запрещает
    // синхронный setState в эффекте, а возврат из Keycloak должен сам запросить код.
    const timer = window.setTimeout(() => void startVerification(), 0);
    return () => window.clearTimeout(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [requestedAction, application?.id, application?.status]);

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
  const identityValid = application.identityVerification?.validUntil
    ? new Date(application.identityVerification.validUntil).getTime() > now
    : true;
  const canSign = application.allowedOperations.includes("sign") && identityValid;
  const canVerifyIdentity =
    application.allowedOperations.includes("verifyIdentity") ||
    (application.allowedOperations.includes("sign") && !identityValid);
  const canDecline = application.allowedOperations.includes("decline");
  const isDraft = application.status === "DRAFT";
  const isTerminal = ["ISSUED", "REJECTED", "CANCELLED", "EXPIRED"].includes(application.status);
  const missingDocuments = missingRequiredTypes(application.documents);
  const contract = application.contract;
  const offerExpired =
    application.status === "APPROVED" &&
    !!application.approvalExpiresAt &&
    new Date(application.approvalExpiresAt).getTime() <= now;
  const resendIn = challenge
    ? Math.max(0, Math.ceil((new Date(challenge.resendAvailableAt).getTime() - otpNow) / 1000))
    : 0;
  const codeIn = challenge
    ? Math.max(0, Math.ceil((new Date(challenge.expiresAt).getTime() - otpNow) / 1000))
    : 0;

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

  const handleConfirmCode = async () => {
    setConfirmingCode(true);
    setActionProblem(null);
    try {
      await confirmIdentityVerification(id, otpCode);
      setChallenge(null);
      setOtpCode("");
      setNotice("Личность подтверждена. Подтверждение действует 15 минут.");
      refresh();
      setShowSignDialog(true);
    } catch (mutationError) {
      const parsed = await readProblem(mutationError);
      setActionProblem(parsed);
      if (parsed.type !== "/errors/otp-invalid") {
        setChallenge(null);
      }
    } finally {
      setConfirmingCode(false);
    }
  };

  const handleSign = async () => {
    setSigning(true);
    setActionProblem(null);
    try {
      const signed = await signContract(id);
      setShowSignDialog(false);
      setNotice(
        `Договор ${signed.contractNumber} подписан. Кредит выдаётся автоматически, статус обновится в карточке.`,
      );
      refresh();
    } catch (mutationError) {
      const parsed = await readProblem(mutationError);
      setActionProblem(parsed);
      setShowSignDialog(false);
      if (parsed.type === "/errors/identity-verification-required") {
        setNotice("Подтверждение личности истекло — получите новый код.");
        void startVerification();
      }
    } finally {
      setSigning(false);
    }
  };

  const handleDecline = async () => {
    setDeclining(true);
    setActionProblem(null);
    try {
      await declineApplication(id, { reason: declineReason.trim() || undefined });
      setShowDeclineDialog(false);
      setDeclineReason("");
      setNotice("Заявка закрыта. Для новой попытки подайте новую заявку.");
      refresh();
    } catch (mutationError) {
      setActionProblem(await readProblem(mutationError));
      setShowDeclineDialog(false);
    } finally {
      setDeclining(false);
    }
  };

  const handleDownloadContract = async () => {
    setDownloading(true);
    setActionProblem(null);
    try {
      const pdf = await downloadContract(id);
      const url = URL.createObjectURL(pdf);
      const link = document.createElement("a");
      link.href = url;
      link.download = `${contract?.contractNumber ?? "contract"}.pdf`;
      link.click();
      URL.revokeObjectURL(url);
    } catch (mutationError) {
      setActionProblem(await readProblem(mutationError));
    } finally {
      setDownloading(false);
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

  const handleAttachFromProfile = async () => {
    const library = profileDocuments.data ?? [];
    if (library.length === 0) {
      return;
    }
    setActionProblem(null);
    try {
      const attached = await attachProfileDocuments(
        id,
        library.map((document) => document.id),
      );
      setNotice(
        attached.length > 0
          ? "Документы из профиля приложены к заявке."
          : "Все документы профиля уже приложены.",
      );
      refresh();
    } catch (mutationError) {
      setActionProblem(await readProblem(mutationError));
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
          {actionProblem.attemptsLeft !== undefined ? (
            <> Осталось попыток: {actionProblem.attemptsLeft}.</>
          ) : null}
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
              {application.status === "APPROVED" && application.approvalExpiresAt ? (
                <Alert variant={offerExpired ? "warning" : "success"} className="mb-0">
                  {offerExpired
                    ? "Срок действия одобрения истёк. Подайте новую заявку."
                    : `Одобрено до ${formatDate(application.approvalExpiresAt)}. В этот срок можно подписать договор или отказаться.`}
                </Alert>
              ) : null}
              {application.status === "EXPIRED" ? (
                <Alert variant="warning" className="mb-0">
                  Срок действия одобрения истёк. Подайте новую заявку.
                </Alert>
              ) : null}
              {application.status === "CANCELLED" ? (
                <Alert variant="secondary" className="mb-0">
                  Заявка закрыта отказом клиента. Для новой попытки подайте новую заявку.
                </Alert>
              ) : null}
            </Card.Body>
          </Card>

          {contract ? (
            <Card className="form-card mb-4">
              <Card.Body>
                <div className="d-flex justify-content-between align-items-start gap-3">
                  <h2 className="h4">Договор</h2>
                  <Button
                    variant="outline-primary"
                    size="sm"
                    onClick={() => void handleDownloadContract()}
                    disabled={downloading}
                  >
                    {downloading ? "Готовим PDF…" : "Скачать PDF"}
                  </Button>
                </div>
                <dl className="summary-list">
                  <dt>Номер</dt>
                  <dd>{contract.contractNumber}</dd>
                  <dt>Сумма</dt>
                  <dd>{formatMoney(contract.amount)}</dd>
                  <dt>Срок</dt>
                  <dd>{contract.termMonths} мес.</dd>
                  <dt>Ставка</dt>
                  <dd>{contract.interestRate} % годовых</dd>
                  <dt>Ежемесячный платёж</dt>
                  <dd>{formatMoney(contract.monthlyPayment)}</dd>
                  <dt>Первый платёж</dt>
                  <dd>{formatDate(contract.firstPaymentDate)}</dd>
                  <dt>Сформирован</dt>
                  <dd>{formatDateTime(contract.createdAt)}</dd>
                  {contract.signedAt ? (
                    <>
                      <dt>Подписан</dt>
                      <dd>{formatDateTime(contract.signedAt)}</dd>
                    </>
                  ) : null}
                </dl>
                {contract.signedAt ? (
                  <Alert variant="success" className="mb-0">
                    Договор подписан. Кредит выдаётся автоматически, без ожидания сотрудника.
                  </Alert>
                ) : null}
              </Card.Body>
            </Card>
          ) : null}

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

              {!isTerminal &&
              application.status !== "NEEDS_DOCUMENTS" &&
              missingDocuments.length > 0 ? (
                <Alert variant="warning">
                  <div>
                    Для отправки не хватает:{" "}
                    <strong>
                      {missingDocuments.map((type) => DOCUMENT_TYPE_LABELS[type]).join(", ")}
                    </strong>
                    . Документы собираются до отправки заявки.
                  </div>
                  <div className="d-flex flex-wrap gap-2 mt-3">
                    {profileDocuments.data && profileDocuments.data.length > 0 ? (
                      <Button
                        size="sm"
                        variant="outline-primary"
                        onClick={() => void handleAttachFromProfile()}
                      >
                        Подтянуть из профиля
                      </Button>
                    ) : null}
                    <Link className="btn btn-outline-secondary btn-sm" to="/profile">
                      Управлять документами профиля
                    </Link>
                  </div>
                </Alert>
              ) : null}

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
                      <label
                        htmlFor="documentFile"
                        className={`dropzone${draggingDocument ? " is-over" : ""}`}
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
                        <span className="dropzone__title">
                          {documentFile
                            ? documentFile.name
                            : "Перетащите файл или нажмите, чтобы выбрать"}
                        </span>
                        <span className="dropzone__hint">PDF, JPEG или PNG до 10 МБ</span>
                        <Form.Control
                          id="documentFile"
                          key={fileInputKey}
                          className="visually-hidden"
                          type="file"
                          accept=".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png"
                          onChange={(event) =>
                            setDocumentFile((event.target as HTMLInputElement).files?.[0] ?? null)
                          }
                        />
                      </label>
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
                {canSubmit && missingDocuments.length === 0 ? (
                  <Button
                    variant="success"
                    onClick={() => void handleSubmit()}
                    disabled={submitting}
                  >
                    {submitting ? "Отправляем…" : "Отправить заявку"}
                  </Button>
                ) : null}
                {isDraft && canSubmit && missingDocuments.length > 0 ? (
                  <Alert variant="warning" className="mb-0">
                    Приложите полный пакет документов — после этого заявку можно отправить.
                  </Alert>
                ) : null}
                {canVerifyIdentity ? (
                  <Button
                    variant="primary"
                    onClick={() => void startVerification()}
                    disabled={startingVerification}
                  >
                    {startingVerification ? "Отправляем код…" : "Подтвердить личность и подписать"}
                  </Button>
                ) : null}
                {canSign ? (
                  <Button variant="success" onClick={() => setShowSignDialog(true)}>
                    Подписать договор
                  </Button>
                ) : null}
                {requestedAction === "sign" && canSign ? (
                  <Alert variant="info" className="mb-0">
                    Договор готов к подписанию — подтвердите условия в окне.
                  </Alert>
                ) : null}
                {canDecline ? (
                  <Button variant="outline-danger" onClick={() => setShowDeclineDialog(true)}>
                    Отказаться
                  </Button>
                ) : null}
                {offerExpired ? (
                  <Alert variant="warning" className="mb-0">
                    Срок действия одобрения истёк — подписание и отказ недоступны. Подайте новую
                    заявку.
                  </Alert>
                ) : null}
                {isDraft && !canSubmit ? (
                  <Alert variant="info" className="mb-0">
                    Заполните анкету, чтобы отправить заявку.
                  </Alert>
                ) : null}
                {!isDraft &&
                !isTerminal &&
                !canVerifyIdentity &&
                !canSign &&
                !canDecline &&
                !offerExpired &&
                application.status !== "APPROVED" ? (
                  <p className="text-muted mb-0">Дальнейшие шаги выполняет конвейер банка.</p>
                ) : null}
              </div>
            </Card.Body>
          </Card>
        </Col>
      </Row>

      <Modal show={challenge !== null} onHide={() => setChallenge(null)} centered>
        <Modal.Header closeButton>
          <Modal.Title>Подтверждение личности</Modal.Title>
        </Modal.Header>
        <Modal.Body>
          <p>
            Код отправлен на номер <strong>{challenge?.phoneMasked}</strong>. Он действует 5 минут,
            ввести можно 5 раз.
          </p>
          {challenge?.debugCode ? (
            <Alert variant="secondary">
              Демо-режим: код <strong>{challenge.debugCode}</strong>
            </Alert>
          ) : null}
          <Form.Control
            value={otpCode}
            onChange={(event) => setOtpCode(event.target.value.replace(/\D/g, "").slice(0, 6))}
            inputMode="numeric"
            autoComplete="one-time-code"
            placeholder="Шесть цифр"
            maxLength={6}
          />
          <div className="d-flex justify-content-between text-muted small mt-2">
            <span>Код действует {formatSeconds(codeIn)}</span>
            <span>Новый код — через {formatSeconds(resendIn)}</span>
          </div>
        </Modal.Body>
        <Modal.Footer>
          <Button
            variant="outline-secondary"
            onClick={() => void startVerification()}
            disabled={resendIn > 0 || startingVerification}
          >
            {startingVerification ? "Отправляем…" : "Отправить повторно"}
          </Button>
          <Button
            onClick={() => void handleConfirmCode()}
            disabled={otpCode.length !== 6 || confirmingCode}
          >
            {confirmingCode ? "Проверяем…" : "Подтвердить"}
          </Button>
        </Modal.Footer>
      </Modal>

      <Modal show={showSignDialog} onHide={() => setShowSignDialog(false)} centered>
        <Modal.Header closeButton>
          <Modal.Title>Подписать договор</Modal.Title>
        </Modal.Header>
        <Modal.Body>
          {contract ? (
            <p className="mb-0">
              Подписать договор <strong>{contract.contractNumber}</strong> на{" "}
              <strong>{formatMoney(contract.amount)}</strong> под{" "}
              <strong>{contract.interestRate} %</strong> годовых? Ежемесячный платёж —{" "}
              {formatMoney(contract.monthlyPayment)}.
            </p>
          ) : (
            <p className="mb-0">Подписать договор по одобренным условиям?</p>
          )}
        </Modal.Body>
        <Modal.Footer>
          <Button variant="outline-secondary" onClick={() => setShowSignDialog(false)}>
            Отмена
          </Button>
          <Button variant="success" onClick={() => void handleSign()} disabled={signing}>
            {signing ? "Подписываем…" : "Подписать"}
          </Button>
        </Modal.Footer>
      </Modal>

      <Modal show={showDeclineDialog} onHide={() => setShowDeclineDialog(false)} centered>
        <Modal.Header closeButton>
          <Modal.Title>Отказаться от предложения</Modal.Title>
        </Modal.Header>
        <Modal.Body>
          <p>Заявка закроется, выдача не произойдёт. Для новой попытки потребуется новая заявка.</p>
          <Form.Group controlId="declineReason">
            <Form.Label>Причина (необязательно)</Form.Label>
            <Form.Control
              as="textarea"
              rows={3}
              maxLength={500}
              value={declineReason}
              onChange={(event) => setDeclineReason(event.target.value)}
              placeholder="Например, не устраивает ставка"
            />
          </Form.Group>
        </Modal.Body>
        <Modal.Footer>
          <Button variant="outline-secondary" onClick={() => setShowDeclineDialog(false)}>
            Отмена
          </Button>
          <Button variant="danger" onClick={() => void handleDecline()} disabled={declining}>
            {declining ? "Закрываем…" : "Отказаться"}
          </Button>
        </Modal.Footer>
      </Modal>
    </>
  );
}
