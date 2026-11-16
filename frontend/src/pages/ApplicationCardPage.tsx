import { useQueryClient } from "@tanstack/react-query";
import { useEffect, useRef, useState, type FormEvent } from "react";
import { Modal } from "react-bootstrap";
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
import { ConfirmDialog } from "../components/ConfirmDialog";
import { DocumentChecklist } from "../components/DocumentChecklist";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { Field } from "../components/Field";
import { Icon } from "../components/Icon";
import { Notice } from "../components/Notice";
import { StatusBadge } from "../components/StatusBadge";
import {
  DOCUMENT_ACCEPT,
  DOCUMENT_TYPES,
  DOCUMENT_UPLOAD_HINT,
  MAX_DOCUMENT_BYTES,
  REQUIRED_DOCUMENT_TYPES,
  guessDocumentType,
  missingRequiredTypes,
} from "../documents";
import {
  formatBytes,
  formatDate,
  formatDateTime,
  formatMoney,
  formatPercent,
  formatPlural,
} from "../format";
import { annuityPayment } from "../loan";
import { useClientCrumb } from "../layouts/ClientCrumbContext";
import { useNotificationsRealtime } from "../notifications/notificationsContext";
import { DOCUMENT_TYPE_LABELS, EVENT_LABELS } from "../status";

const DAY_MS = 24 * 60 * 60 * 1000;

function formatSeconds(totalSeconds: number): string {
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  return `${String(minutes).padStart(2, "0")}:${String(seconds).padStart(2, "0")}`;
}

interface OtpInputProps {
  digits: string[];
  onChange: (digits: string[]) => void;
  disabled?: boolean;
  invalid?: boolean;
}

function OtpInput({ digits, onChange, disabled, invalid }: OtpInputProps) {
  const refs = useRef<Array<HTMLInputElement | null>>([]);

  const setDigit = (index: number, value: string) => {
    const next = [...digits];
    next[index] = value;
    onChange(next);
  };

  return (
    <div className={`otp${invalid ? " is-invalid" : ""}`} role="group" aria-label="Шесть цифр кода">
      {digits.map((digit, index) => (
        <input
          key={index}
          ref={(element) => {
            refs.current[index] = element;
          }}
          inputMode="numeric"
          maxLength={1}
          autoComplete="one-time-code"
          aria-label={`Цифра ${index + 1}`}
          value={digit}
          disabled={disabled}
          onChange={(event) => {
            const value = event.target.value.replace(/\D/g, "").slice(-1);
            setDigit(index, value);
            if (value && index < digits.length - 1) {
              refs.current[index + 1]?.focus();
            }
          }}
          onKeyDown={(event) => {
            if (event.key === "Backspace" && !digit && index > 0) {
              refs.current[index - 1]?.focus();
            }
          }}
          onPaste={(event) => {
            const text = event.clipboardData.getData("text").replace(/\D/g, "").slice(0, 6);
            if (!text) {
              return;
            }
            event.preventDefault();
            const next = ["", "", "", "", "", ""];
            text.split("").forEach((value, position) => {
              next[position] = value;
            });
            onChange(next);
            refs.current[Math.min(text.length, 5)]?.focus();
          }}
        />
      ))}
    </div>
  );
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
  useClientCrumb(application?.number);

  const [editing, setEditing] = useState(false);
  const [actionProblem, setActionProblem] = useState<ApiProblem | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [docType, setDocType] = useState<DocumentType>("PASSPORT");
  const [draggingDocument, setDraggingDocument] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [deletingDocumentId, setDeletingDocumentId] = useState<number | null>(null);
  const [pendingDeleteId, setPendingDeleteId] = useState<number | null>(null);
  const [attachingProfile, setAttachingProfile] = useState(false);
  const [showPickerDialog, setShowPickerDialog] = useState(false);
  const [pickerIds, setPickerIds] = useState<number[]>([]);

  const [challenge, setChallenge] = useState<IdentityChallengeDto | null>(null);
  const [otpDigits, setOtpDigits] = useState(["", "", "", "", "", ""]);
  const [otpError, setOtpError] = useState<string | null>(null);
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
  const borrowerPanel = useRef<HTMLDivElement | null>(null);
  const documentsPanel = useRef<HTMLDivElement | null>(null);

  const otpCode = otpDigits.join("");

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
    setOtpError(null);
    try {
      setChallenge(await startIdentityVerification(id));
      setOtpDigits(["", "", "", "", "", ""]);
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
        <Link className="back-link" to="/my/applications">
          <Icon name="arrow-left" size="sm" />
          Мои заявки
        </Link>
        <div className="state-page">
          <div className="state-page__code">404</div>
          <div className="page-head__title">Заявка не найдена</div>
          <p className="muted">Проверьте адрес или вернитесь к списку заявок.</p>
          <Link className="btn btn--primary" to="/my/applications">
            К моим заявкам
          </Link>
        </div>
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
  const decision = application.decision;
  const offerExpired =
    application.status === "APPROVED" &&
    !!application.approvalExpiresAt &&
    new Date(application.approvalExpiresAt).getTime() <= now;
  const showSign = canSign && !offerExpired;
  const showDecline = canDecline && !offerExpired;
  const canPickDocuments =
    (isDraft || application.status === "NEEDS_DOCUMENTS") &&
    (profileDocuments.data?.length ?? 0) > 0;
  const resendIn = challenge
    ? Math.max(0, Math.ceil((new Date(challenge.resendAvailableAt).getTime() - otpNow) / 1000))
    : 0;
  const codeIn = challenge
    ? Math.max(0, Math.ceil((new Date(challenge.expiresAt).getTime() - otpNow) / 1000))
    : 0;
  const daysLeft = application.approvalExpiresAt
    ? Math.ceil((new Date(application.approvalExpiresAt).getTime() - now) / DAY_MS)
    : null;
  const firstChange = application.history[0];
  const submittedChange = application.history.find((change) => change.event === "submit");
  const decisionPayment =
    decision?.decision === "APPROVED" &&
    decision.approvedAmount &&
    decision.approvedTermMonths &&
    decision.interestRate
      ? annuityPayment(decision.approvedAmount, decision.approvedTermMonths, decision.interestRate)
      : undefined;
  const timelineLast = application.history.length - 1;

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
      // Документы, загруженные сразу в заявку, при подаче попадают в личную библиотеку.
      const savedToProfile = application.documents.some(
        (document) => !document.sourceProfileDocumentId,
      );
      await submitApplication(id);
      setNotice(
        savedToProfile
          ? "Заявка отправлена. Документы сохранены в профиле — их можно использовать в следующих заявках."
          : "Заявка отправлена. Дальше её ведёт конвейер банка.",
      );
      refresh();
    } catch (mutationError) {
      setActionProblem(await readProblem(mutationError));
    } finally {
      setSubmitting(false);
    }
  };

  const handleSubmitAction = () => {
    if (missingDocuments.length > 0) {
      setActionProblem({
        type: "/errors/documents-required",
        title: "Не хватает документов",
        status: 0,
        detail: `Приложите: ${missingDocuments
          .map((type) => DOCUMENT_TYPE_LABELS[type])
          .join(", ")}. Документы собираются до отправки заявки.`,
      });
      documentsPanel.current?.scrollIntoView({ behavior: "smooth", block: "center" });
      return;
    }
    void handleSubmit();
  };

  const handleConfirmCode = async () => {
    setConfirmingCode(true);
    setActionProblem(null);
    setOtpError(null);
    try {
      await confirmIdentityVerification(id, otpCode);
      setChallenge(null);
      setOtpDigits(["", "", "", "", "", ""]);
      setNotice("Личность подтверждена. Подтверждение действует 15 минут.");
      refresh();
      setShowSignDialog(true);
    } catch (mutationError) {
      const parsed = await readProblem(mutationError);
      setActionProblem(parsed);
      setOtpError(
        parsed.type === "/errors/otp-invalid"
          ? (parsed.detail ?? "Неверный код подтверждения.")
          : parsed.title,
      );
      setOtpDigits(["", "", "", "", "", ""]);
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

  const uploadFiles = async (files: File[]) => {
    const tooLarge = files.find((file) => file.size > MAX_DOCUMENT_BYTES);
    if (tooLarge) {
      setActionProblem({
        type: "/errors/document-too-large",
        title: "Файл слишком большой",
        status: 413,
        detail: `«${tooLarge.name}» больше 10 МБ.`,
      });
      return;
    }
    if (files.length === 0) {
      return;
    }
    setUploading(true);
    setActionProblem(null);
    try {
      const uploaded = await Promise.all(
        files.map((file) => uploadDocument(id, file, guessDocumentType(file.name, docType))),
      );
      // Пока банк ждёт документы, загруженный файл сразу попадает и в профиль (ADR 0024).
      const savedToProfile = uploaded.some((document) => document.sourceProfileDocumentId != null);
      const savedText =
        files.length === 1
          ? "Документ сохранён в профиле — его можно использовать в следующих заявках."
          : "Документы сохранены в профиле — их можно использовать в следующих заявках.";
      setNotice(
        savedToProfile
          ? `${files.length === 1 ? "Документ загружен." : `Загружено файлов: ${files.length}.`} ${savedText} ` +
              "Если пакет стал полным, заявка продолжится автоматически."
          : `${files.length === 1 ? "Документ загружен." : `Загружено файлов: ${files.length}.`} ` +
              "Если пакет стал полным, заявка продолжится автоматически.",
      );
      refresh();
    } catch (mutationError) {
      setActionProblem(await readProblem(mutationError));
    } finally {
      setUploading(false);
    }
  };

  const handleUploadDocument = (event: FormEvent<HTMLInputElement>) => {
    const files = Array.from(event.currentTarget.files ?? []);
    event.currentTarget.value = "";
    if (files.length > 0) {
      void uploadFiles(files);
    }
  };

  const handleDeleteDocument = async (documentId: number) => {
    setPendingDeleteId(null);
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

  const openProfilePicker = () => {
    const library = profileDocuments.data ?? [];
    if (library.length === 0) {
      return;
    }
    const sourceIds = new Set(
      application.documents
        .map((document) => document.sourceProfileDocumentId)
        .filter((value): value is number => value !== undefined),
    );
    setPickerIds(
      sourceIds.size > 0
        ? library.filter((document) => sourceIds.has(document.id)).map((document) => document.id)
        : library.map((document) => document.id),
    );
    setShowPickerDialog(true);
  };

  const handleAttachSelected = async () => {
    setAttachingProfile(true);
    setActionProblem(null);
    try {
      const attached = await attachProfileDocuments(id, pickerIds);
      setShowPickerDialog(false);
      setNotice(
        attached.length > 0
          ? "Документы из профиля приложены к заявке."
          : "Выбранные документы уже приложены к заявке.",
      );
      refresh();
    } catch (mutationError) {
      setActionProblem(await readProblem(mutationError));
    } finally {
      setAttachingProfile(false);
    }
  };

  const focusBorrower = () => {
    setEditing(true);
    window.setTimeout(() => {
      borrowerPanel.current?.scrollIntoView({ behavior: "smooth", block: "center" });
    }, 0);
  };

  const contractBadge = contract
    ? contract.signedAt
      ? { variant: "ok", label: `Подписан ${formatDate(contract.signedAt)}` }
      : application.status === "CANCELLED"
        ? { variant: "neutral", label: "Отказ клиента" }
        : application.status === "EXPIRED"
          ? { variant: "neutral", label: "Срок истёк" }
          : { variant: "warn", label: "Ждёт подписания" }
    : null;

  return (
    <>
      <Link className="back-link" to="/my/applications">
        <Icon name="arrow-left" size="sm" />
        Мои заявки
      </Link>

      <div className="app-hero">
        <div className="app-hero__top">
          <div>
            <div className="app-hero__status">
              <StatusBadge status={application.status} />
              <span className="app-hero__number">{application.number}</span>
            </div>
            <div className="app-hero__amount">{formatMoney(application.amount)}</div>
            <div className="app-hero__meta">
              <span>
                Срок <b>{application.termMonths} мес.</b>
              </span>
              <span>
                Цель <b>{application.purpose}</b>
              </span>
              <span>
                Создана <b>{formatDate(firstChange?.changedAt)}</b>
              </span>
            </div>
          </div>
          <div className="app-hero__actions">
            {isDraft && canEditProfile ? (
              <button type="button" className="btn btn--secondary" onClick={focusBorrower}>
                {application.profile ? "Изменить анкету" : "Заполнить анкету"}
              </button>
            ) : null}
            {isDraft && canSubmit ? (
              <button
                type="button"
                className="btn btn--primary"
                onClick={handleSubmitAction}
                disabled={submitting}
              >
                {submitting ? "Отправляем…" : "Отправить заявку"}
              </button>
            ) : null}
            {application.status === "NEEDS_DOCUMENTS" && canUploadDocuments ? (
              <button
                type="button"
                className="btn btn--primary"
                onClick={() =>
                  documentsPanel.current?.scrollIntoView({ behavior: "smooth", block: "center" })
                }
              >
                Загрузить документы
              </button>
            ) : null}
            {showDecline ? (
              <button
                type="button"
                className="btn btn--secondary"
                onClick={() => setShowDeclineDialog(true)}
              >
                Отказаться
              </button>
            ) : null}
            {showSign ? (
              <button
                type="button"
                className="btn btn--primary"
                onClick={() => setShowSignDialog(true)}
              >
                Подписать договор
              </button>
            ) : null}
            {canVerifyIdentity && !showSign ? (
              <button
                type="button"
                className="btn btn--primary"
                onClick={() => void startVerification()}
                disabled={startingVerification}
              >
                {startingVerification ? "Отправляем код…" : "Подтвердить личность и подписать"}
              </button>
            ) : null}
          </div>
        </div>

        {["SUBMITTED", "DOCUMENT_CHECK", "SCORING"].includes(application.status) ? (
          <div className="deadline deadline--calm" role="status">
            <Icon name="refresh" />
            <div>Заявка обрабатывается. Статус обновится сам.</div>
          </div>
        ) : null}
      </div>

      {notice ? (
        <div style={{ marginTop: "var(--space-4)" }}>
          <Notice variant="ok">
            <p>{notice}</p>
          </Notice>
        </div>
      ) : null}

      {actionProblem ? (
        <div style={{ marginTop: "var(--space-4)" }}>
          <Notice variant="danger" title={actionProblem.title}>
            <p>{actionProblem.detail}</p>
            {actionProblem.attemptsLeft !== undefined ? (
              <p>Осталось попыток: {actionProblem.attemptsLeft}.</p>
            ) : null}
          </Notice>
        </div>
      ) : null}

      <div className="split" style={{ marginTop: "var(--space-6)" }}>
        <div className="stack stack--loose">
          <section className="panel timeline-panel">
            <div className="panel__head">
              <div className="panel__title">Хронология</div>
              <span className="meta">
                {application.history.length}{" "}
                {formatPlural(application.history.length, ["событие", "события", "событий"])}
              </span>
            </div>
            <div className="panel__body">
              {application.history.length === 0 ? (
                <p className="muted body-sm">Событий пока нет.</p>
              ) : (
                <ol className="timeline">
                  {application.history.map((change, index) => {
                    const tone =
                      change.to === "REJECTED"
                        ? " timeline__item--danger"
                        : ["ISSUED", "APPROVED", "CONTRACT_SIGNED"].includes(change.to)
                          ? " timeline__item--ok"
                          : index === timelineLast
                            ? " timeline__item--current"
                            : "";
                    return (
                      <li className={`timeline__item${tone}`} key={`${change.event}-${index}`}>
                        <div className="timeline__head">
                          <span className="timeline__title">
                            {EVENT_LABELS[change.event] ?? change.event}
                          </span>
                          <span className="timeline__time">{formatDateTime(change.changedAt)}</span>
                          {!change.changedBy ? (
                            <span className="tag tag--system">система</span>
                          ) : null}
                        </div>
                        {change.changedBy ? <div className="meta">{change.changedBy}</div> : null}
                        {change.comment && change.changedBy ? (
                          <div className="timeline__comment">{change.comment}</div>
                        ) : null}
                      </li>
                    );
                  })}
                </ol>
              )}
            </div>
          </section>

          <section className="panel" ref={borrowerPanel}>
            <div className="panel__head">
              <div>
                <div className="panel__title">Анкета заёмщика</div>
                <div className="panel__sub">Доход и занятость заёмщика</div>
              </div>
              {canEditProfile && !editing ? (
                <button
                  type="button"
                  className="btn btn--secondary btn--sm"
                  onClick={() => setEditing(true)}
                >
                  {application.profile ? "Изменить" : "Заполнить"}
                </button>
              ) : null}
            </div>
            <div className="panel__body">
              {editing ? (
                <form noValidate onSubmit={borrowerForm.handleSubmit(saveProfile)}>
                  <BorrowerProfileFields form={borrowerForm} />
                  <div className="form-actions">
                    <button
                      type="button"
                      className="btn btn--secondary"
                      onClick={() => {
                        borrowerForm.reset(borrowerProfileFormValues(application.profile));
                        setEditing(false);
                      }}
                    >
                      Отмена
                    </button>
                    <button type="submit" className="btn btn--primary" disabled={saving}>
                      {saving ? "Сохраняем…" : "Сохранить анкету"}
                    </button>
                  </div>
                </form>
              ) : !application.profile ? (
                <p className="muted body-sm">Анкета не заполнена.</p>
              ) : (
                <dl className="dl">
                  <dt>Доход</dt>
                  <dd>{formatMoney(application.profile.monthlyIncome)}</dd>
                  <dt>Подтверждение</dt>
                  <dd>{INCOME_CONFIRMATION_LABELS[application.profile.incomeConfirmation]}</dd>
                  <dt>Занятость</dt>
                  <dd>{EMPLOYMENT_LABELS[application.profile.employmentType]}</dd>
                  <dt>Начало занятости</dt>
                  <dd>
                    {application.profile.employmentStartDate
                      ? formatDate(application.profile.employmentStartDate)
                      : "не работает"}
                  </dd>
                  <dt>Платежи по кредитам</dt>
                  <dd>{formatMoney(application.profile.existingMonthlyPayments)}</dd>
                </dl>
              )}
            </div>
          </section>

          <section className="panel" ref={documentsPanel}>
            <div className="panel__head">
              <div>
                <div className="panel__title">Документы</div>
                <div className="panel__sub">Файлы, приложенные к заявке</div>
              </div>
              <div className="ds-row" style={{ gap: "var(--space-2)", flexWrap: "wrap" }}>
                {canPickDocuments ? (
                  <button
                    type="button"
                    className="btn btn--secondary btn--sm"
                    onClick={openProfilePicker}
                    disabled={attachingProfile}
                  >
                    <Icon name="file" size="sm" />
                    {attachingProfile ? "Прикладываем…" : "Выбрать из загруженных"}
                  </button>
                ) : null}
                <span className="meta">
                  {application.documents.length}{" "}
                  {formatPlural(application.documents.length, ["файл", "файла", "файлов"])}
                </span>
              </div>
            </div>
            <div className="panel__body">
              {application.documents.length === 0 ? (
                <p className="muted body-sm">Документы не загружены.</p>
              ) : (
                <div className="doc-list">
                  {application.documents.map((document) => (
                    <div className="doc-item" key={document.id}>
                      <span className="doc-item__icon" aria-hidden="true">
                        <Icon name="file" />
                      </span>
                      <span className="grow">
                        <span className="doc-item__name">
                          {DOCUMENT_TYPE_LABELS[document.docType] ?? document.docType}
                        </span>
                        <span className="doc-item__meta">
                          <a href={document.downloadUrl} target="_blank" rel="noreferrer">
                            {document.fileName}
                          </a>{" "}
                          · {formatBytes(document.sizeBytes)} · {formatDate(document.uploadedAt)}
                        </span>
                      </span>
                      {canDeleteDocuments ? (
                        <span className="doc-item__actions">
                          <button
                            type="button"
                            className="btn btn--ghost btn--sm"
                            disabled={deletingDocumentId === document.id}
                            onClick={() => setPendingDeleteId(document.id)}
                          >
                            <Icon name="trash" size="sm" />
                            {deletingDocumentId === document.id ? "Удаляем…" : "Удалить"}
                          </button>
                        </span>
                      ) : null}
                    </div>
                  ))}
                </div>
              )}

              {missingDocuments.length > 0 && !isTerminal ? (
                <div style={{ marginTop: "var(--space-3)" }}>
                  <Notice variant="warn" title="Не хватает документов">
                    <p>{missingDocuments.map((type) => DOCUMENT_TYPE_LABELS[type]).join(", ")}</p>
                    {!isDraft && application.status !== "NEEDS_DOCUMENTS" ? (
                      <p>Документы собираются до отправки заявки.</p>
                    ) : null}
                    <div className="ds-row ds-row--wrap" style={{ marginTop: "var(--space-2)" }}>
                      {(profileDocuments.data?.length ?? 0) > 0 ? (
                        <button
                          type="button"
                          className="btn btn--ghost btn--sm"
                          onClick={openProfilePicker}
                          disabled={attachingProfile}
                        >
                          Подтянуть из профиля
                        </button>
                      ) : null}
                      <Link className="link-btn" to="/profile">
                        Управлять документами профиля
                      </Link>
                    </div>
                  </Notice>
                </div>
              ) : null}

              {application.status === "NEEDS_DOCUMENTS" ? (
                <div style={{ marginTop: "var(--space-3)" }}>
                  <Notice variant="warn" title="Банк запросил документы">
                    <p>
                      Загрузите подтверждение дохода и занятости — после последнего файла заявка
                      продолжится автоматически.
                    </p>
                  </Notice>
                </div>
              ) : null}

              {canUploadDocuments ? (
                <div className="stack stack--tight" style={{ marginTop: "var(--space-4)" }}>
                  <Field id="docType" label="Тип документа">
                    <select
                      id="docType"
                      className="select"
                      value={docType}
                      onChange={(event) => setDocType(event.target.value as DocumentType)}
                    >
                      {DOCUMENT_TYPES.map((type) => (
                        <option key={type} value={type}>
                          {DOCUMENT_TYPE_LABELS[type]}
                        </option>
                      ))}
                    </select>
                  </Field>
                  <label
                    className={`dropzone${draggingDocument ? " is-over" : ""}`}
                    htmlFor="fileInput"
                    onDragOver={(event) => {
                      event.preventDefault();
                      setDraggingDocument(true);
                    }}
                    onDragLeave={() => setDraggingDocument(false)}
                    onDrop={(event) => {
                      event.preventDefault();
                      setDraggingDocument(false);
                      void uploadFiles(Array.from(event.dataTransfer.files ?? []));
                    }}
                  >
                    <Icon name="upload" size="lg" />
                    <span className="dropzone__title">
                      {uploading
                        ? "Загружаем файлы…"
                        : "Перетащите файл или нажмите, чтобы выбрать"}
                    </span>
                    <span className="dropzone__hint">{DOCUMENT_UPLOAD_HINT}</span>
                    <input
                      type="file"
                      id="fileInput"
                      accept={DOCUMENT_ACCEPT}
                      multiple
                      disabled={uploading}
                      onChange={handleUploadDocument}
                    />
                  </label>
                </div>
              ) : null}
            </div>
          </section>

          {decision ? (
            <section className="section">
              <div className="section__head">
                <h2 className="section__title">Кредитное решение</h2>
                <span className="meta">
                  {decision.mode === "AUTO" ? "автоматически" : "специалистом"} ·{" "}
                  {formatDateTime(decision.createdAt)}
                </span>
              </div>
              <div
                className={`decision-card ${
                  decision.decision === "APPROVED" ? "decision-card--ok" : "decision-card--danger"
                }`}
              >
                <div className="decision-card__head">
                  <StatusBadge
                    status={decision.decision === "APPROVED" ? "APPROVED" : "REJECTED"}
                  />
                </div>
                {decision.mode === "MANUAL" && decision.reason ? (
                  <p className="body-sm" style={{ marginTop: "var(--space-2)" }}>
                    {decision.reason}
                  </p>
                ) : null}
                {decision.decision === "APPROVED" ? (
                  <div className="summary-rows">
                    <div className="summary-row">
                      <span className="summary-row__label">Сумма</span>
                      <span className="summary-row__value">
                        {formatMoney(decision.approvedAmount ?? application.amount)}
                      </span>
                    </div>
                    <div className="summary-row">
                      <span className="summary-row__label">Срок</span>
                      <span className="summary-row__value">
                        {decision.approvedTermMonths ?? application.termMonths} мес.
                      </span>
                    </div>
                    {decision.interestRate ? (
                      <div className="summary-row">
                        <span className="summary-row__label">Ставка</span>
                        <span className="summary-row__value">
                          {formatPercent(decision.interestRate)}
                        </span>
                      </div>
                    ) : null}
                    {decisionPayment ? (
                      <div className="summary-row">
                        <span className="summary-row__label">Платёж</span>
                        <span className="summary-row__value">{formatMoney(decisionPayment)}</span>
                      </div>
                    ) : null}
                  </div>
                ) : null}
              </div>
            </section>
          ) : null}

          {contract ? (
            <section className="section">
              <div className="section__head">
                <h2 className="section__title">Договор</h2>
                <button
                  type="button"
                  className="btn btn--secondary btn--sm"
                  onClick={() => void handleDownloadContract()}
                  disabled={downloading}
                >
                  <Icon name="download" size="sm" />
                  {downloading ? "Готовим PDF…" : "Скачать PDF"}
                </button>
              </div>
              <div className="contract-preview">
                <div className="ds-row ds-row--between ds-row--wrap">
                  <div>
                    <div className="mono body-sm muted">{contract.contractNumber}</div>
                    <div className="title-md" style={{ marginTop: 2 }}>
                      Договор потребительского кредита
                    </div>
                    <div className="meta">от {formatDate(contract.createdAt)}</div>
                  </div>
                  {contractBadge ? (
                    <span className={`badge badge--${contractBadge.variant}`}>
                      <span className="badge__dot" aria-hidden="true" />
                      {contractBadge.label}
                    </span>
                  ) : null}
                </div>
                <div className="summary-rows">
                  <div className="summary-row">
                    <span className="summary-row__label">Сумма</span>
                    <span className="summary-row__value">{formatMoney(contract.amount)}</span>
                  </div>
                  <div className="summary-row">
                    <span className="summary-row__label">Срок</span>
                    <span className="summary-row__value">{contract.termMonths} мес.</span>
                  </div>
                  <div className="summary-row">
                    <span className="summary-row__label">Ставка</span>
                    <span className="summary-row__value">
                      {formatPercent(contract.interestRate)}
                    </span>
                  </div>
                  <div className="summary-row">
                    <span className="summary-row__label">Ежемесячный платёж</span>
                    <span className="summary-row__value">
                      {formatMoney(contract.monthlyPayment)}
                    </span>
                  </div>
                </div>
              </div>
            </section>
          ) : null}
        </div>

        <aside className="stack">
          <div className="panel">
            <div className="panel__head">
              <div className="panel__title">Сводка</div>
              <StatusBadge status={application.status} />
            </div>
            <div className="panel__body">
              <div className="summary-rows" style={{ marginTop: 0, paddingTop: 0, borderTop: 0 }}>
                <div className="summary-row">
                  <span className="summary-row__label">Номер заявки</span>
                  <span className="summary-row__value">
                    <span className="mono">{application.number}</span>
                  </span>
                </div>
                <div className="summary-row">
                  <span className="summary-row__label">Создана</span>
                  <span className="summary-row__value">
                    {formatDateTime(firstChange?.changedAt)}
                  </span>
                </div>
                {submittedChange ? (
                  <div className="summary-row">
                    <span className="summary-row__label">Отправлена</span>
                    <span className="summary-row__value">
                      {formatDateTime(submittedChange.changedAt)}
                    </span>
                  </div>
                ) : null}
                <div className="summary-row">
                  <span className="summary-row__label">Срок</span>
                  <span className="summary-row__value">{application.termMonths} мес.</span>
                </div>
                {decision?.interestRate ? (
                  <div className="summary-row">
                    <span className="summary-row__label">Ставка</span>
                    <span className="summary-row__value">
                      {formatPercent(decision.interestRate)}
                    </span>
                  </div>
                ) : null}
                {(contract?.monthlyPayment ?? decisionPayment) ? (
                  <div className="summary-row">
                    <span className="summary-row__label">Платёж</span>
                    <span className="summary-row__value">
                      {formatMoney(contract?.monthlyPayment ?? decisionPayment)}
                    </span>
                  </div>
                ) : null}
              </div>
            </div>
          </div>

          {application.status === "APPROVED" && application.approvalExpiresAt ? (
            <div className="panel">
              <div className="panel__body">
                <div className="deadline" style={{ marginTop: 0 }}>
                  <Icon name="clock" />
                  <div>
                    Одобрено до <b>{formatDate(application.approvalExpiresAt)}</b>
                    <br />
                    <span className="meta">
                      {daysLeft !== null && daysLeft > 0
                        ? `осталось ${daysLeft} ${formatPlural(daysLeft, ["день", "дня", "дней"])}`
                        : "срок истёк"}
                    </span>
                  </div>
                </div>
              </div>
            </div>
          ) : null}

          {application.status === "EXPIRED" ? (
            <Notice variant="warn" title="Срок одобрения истёк">
              <p>Подайте новую заявку — условия будут пересчитаны.</p>
            </Notice>
          ) : null}

          {application.status === "NEEDS_DOCUMENTS" ? (
            <Notice variant="warn" title="Нужны документы">
              <p>Загрузите недостающие файлы — заявка вернётся в конвейер автоматически.</p>
            </Notice>
          ) : null}

          {application.status === "CANCELLED" ? (
            <Notice title="Заявка закрыта">
              <p>Отказ клиента. Для новой попытки подайте новую заявку.</p>
            </Notice>
          ) : null}

          {application.status === "ISSUED" ? (
            <Notice variant="ok" title="Кредит выдан">
              <p>Договор подписан, деньги перечислены на счёт клиента.</p>
            </Notice>
          ) : null}
        </aside>
      </div>

      <ConfirmDialog
        open={pendingDeleteId !== null}
        title="Удалить документ?"
        text="Документ будет удалён из пакета. При необходимости его можно загрузить снова."
        confirmLabel="Удалить"
        danger
        busy={deletingDocumentId !== null}
        onCancel={() => setPendingDeleteId(null)}
        onConfirm={() => {
          if (pendingDeleteId !== null) {
            void handleDeleteDocument(pendingDeleteId);
          }
        }}
      />

      <Modal show={showPickerDialog} onHide={() => setShowPickerDialog(false)} centered size="lg">
        <Modal.Header closeButton>
          <Modal.Title>Документы из профиля</Modal.Title>
        </Modal.Header>
        <Modal.Body>
          <p className="meta" style={{ marginBottom: "var(--space-4)" }}>
            Отметьте документы, которые войдут в заявку. Новые файлы можно загрузить в профиле или в
            карточке заявки.
          </p>
          <DocumentChecklist
            documents={profileDocuments.data ?? []}
            selectedIds={pickerIds}
            onToggle={(documentId) =>
              setPickerIds((current) =>
                current.includes(documentId)
                  ? current.filter((value) => value !== documentId)
                  : [...current, documentId],
              )
            }
            idPrefix="card-picker"
          />
        </Modal.Body>
        <Modal.Footer>
          <button
            type="button"
            className="btn btn--secondary"
            onClick={() => setShowPickerDialog(false)}
          >
            Отмена
          </button>
          <button
            type="button"
            className="btn btn--primary"
            onClick={() => void handleAttachSelected()}
            disabled={attachingProfile || pickerIds.length === 0}
          >
            {attachingProfile ? "Прикладываем…" : "Применить"}
          </button>
        </Modal.Footer>
      </Modal>

      <Modal show={challenge !== null} onHide={() => setChallenge(null)} centered>
        <Modal.Header closeButton>
          <Modal.Title>Подтверждение личности</Modal.Title>
        </Modal.Header>
        <Modal.Body>
          <div className="stack stack--tight">
            <div className="field">
              <span className="field__label">Телефон из профиля</span>
              <div className="body mono">{challenge?.phoneMasked}</div>
            </div>
            <p className="body-sm muted">
              Код отправлен на этот номер. Он действует 5 минут, ввести можно{" "}
              {challenge?.attemptsLeft ?? 5} раз.
            </p>
            <OtpInput
              digits={otpDigits}
              onChange={setOtpDigits}
              disabled={confirmingCode}
              invalid={Boolean(otpError)}
            />
            <div className="otp-timer">Код действует {formatSeconds(codeIn)}</div>
            {otpError ? (
              <div className="field__error" style={{ display: "block", textAlign: "center" }}>
                {otpError}
              </div>
            ) : null}
            {challenge?.debugCode ? (
              <div className="demo-code">
                Демо-режим: код <b>{challenge.debugCode}</b>
              </div>
            ) : null}
            <div style={{ textAlign: "center", marginTop: "var(--space-3)" }}>
              <button
                type="button"
                className="link-btn"
                disabled={resendIn > 0 || startingVerification}
                onClick={() => void startVerification()}
              >
                {startingVerification
                  ? "Отправляем…"
                  : resendIn > 0
                    ? `Отправить повторно через ${formatSeconds(resendIn)}`
                    : "Отправить повторно"}
              </button>
            </div>
          </div>
        </Modal.Body>
        <Modal.Footer>
          <button type="button" className="btn btn--secondary" onClick={() => setChallenge(null)}>
            Отмена
          </button>
          <button
            type="button"
            className="btn btn--primary"
            onClick={() => void handleConfirmCode()}
            disabled={otpCode.length !== 6 || confirmingCode}
          >
            {confirmingCode ? "Проверяем…" : "Подтвердить"}
          </button>
        </Modal.Footer>
      </Modal>

      <Modal show={showSignDialog} onHide={() => setShowSignDialog(false)} centered>
        <Modal.Header closeButton>
          <Modal.Title>Подписать договор?</Modal.Title>
        </Modal.Header>
        <Modal.Body>
          {contract ? (
            <>
              <p className="body">
                Подписать договор <b className="mono">{contract.contractNumber}</b> на{" "}
                <b>{formatMoney(contract.amount)}</b> под{" "}
                <b>{formatPercent(contract.interestRate)}</b>?
              </p>
              <div className="summary-rows">
                <div className="summary-row">
                  <span className="summary-row__label">Срок</span>
                  <span className="summary-row__value">{contract.termMonths} мес.</span>
                </div>
                <div className="summary-row">
                  <span className="summary-row__label">Ежемесячный платёж</span>
                  <span className="summary-row__value">{formatMoney(contract.monthlyPayment)}</span>
                </div>
              </div>
              <div style={{ marginTop: "var(--space-4)" }}>
                <Notice>
                  Подпись подтверждается одноразовым кодом. После подписания кредит будет выдан
                  автоматически.
                </Notice>
              </div>
            </>
          ) : (
            <p className="body">Подписать договор по одобренным условиям?</p>
          )}
        </Modal.Body>
        <Modal.Footer>
          <button
            type="button"
            className="btn btn--secondary"
            onClick={() => setShowSignDialog(false)}
          >
            Отмена
          </button>
          <button
            type="button"
            className="btn btn--primary"
            onClick={() => void handleSign()}
            disabled={signing}
          >
            {signing ? "Подписываем…" : "Подписать"}
          </button>
        </Modal.Footer>
      </Modal>

      <Modal show={showDeclineDialog} onHide={() => setShowDeclineDialog(false)} centered>
        <Modal.Header closeButton>
          <Modal.Title>Отказаться от предложения?</Modal.Title>
        </Modal.Header>
        <Modal.Body>
          <p className="body-sm muted">Заявка перейдёт в статус «Отказ клиента» и закроется.</p>
          <Field
            id="declineReason"
            label="Причина отказа"
            hint="Необязательно: например, выбрал другое предложение"
          >
            <textarea
              className="textarea"
              id="declineReason"
              rows={3}
              maxLength={500}
              value={declineReason}
              onChange={(event) => setDeclineReason(event.target.value)}
              placeholder="Например, не устраивает ставка"
            />
          </Field>
        </Modal.Body>
        <Modal.Footer>
          <button
            type="button"
            className="btn btn--secondary"
            onClick={() => setShowDeclineDialog(false)}
          >
            Вернуться
          </button>
          <button
            type="button"
            className="btn btn--danger"
            onClick={() => void handleDecline()}
            disabled={declining}
          >
            {declining ? "Закрываем…" : "Отказаться"}
          </button>
        </Modal.Footer>
      </Modal>
    </>
  );
}
