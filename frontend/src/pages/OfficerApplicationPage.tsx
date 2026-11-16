import { useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Link, useParams } from "react-router-dom";
import {
  downloadContract,
  issueApplication,
  makeDecision,
  requestDocuments,
  rerunScoring,
} from "../api/client";
import { readProblem, type ApiProblem } from "../api/errors";
import type {
  ApplicationCardDto,
  ApplicationStatus,
  DocumentType,
  ScoringFactors,
} from "../api/generated";
import { useApplication } from "../api/hooks";
import { useProblem } from "../api/useProblem";
import { MAX_AMOUNT, MAX_TERM_MONTHS, MIN_TERM_MONTHS } from "../applicationLimits";
import { AmountInput } from "../components/AmountInput";
import { Dialog } from "../components/Dialog";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { Field } from "../components/Field";
import { Icon } from "../components/Icon";
import { Notice } from "../components/Notice";
import { StatusBadge } from "../components/StatusBadge";
import { DOCUMENT_TYPES, missingRequiredTypes } from "../documents";
import {
  formatAmountInput,
  formatBytes,
  formatDate,
  formatDateTime,
  formatInitials,
  formatMoney,
  formatPercent,
  formatPlural,
  parseAmount,
} from "../format";
import { useOfficerCrumb } from "../layouts/OfficerCrumbContext";
import { annuityPayment } from "../loan";
import { DOCUMENT_TYPE_LABELS, RECOMMENDATION_LABELS } from "../status";

const TERMINAL_STATUSES: ApplicationStatus[] = ["ISSUED", "REJECTED", "CANCELLED", "EXPIRED"];

/** Типы, которые специалист может запросить: «прочие» клиент добавляет сам. */
const REQUESTABLE_DOCUMENTS = DOCUMENT_TYPES.filter((type) => type !== "OTHER");

/** Веса факторов аддитивно-весовой модели из прототипа; значения приходят 0–1. */
const FACTORS: Array<{ key: keyof ScoringFactors; label: string; weight: number }> = [
  { key: "creditHistory", label: "Кредитная история", weight: 0.4 },
  { key: "income", label: "Доход и ПДН", weight: 0.3 },
  { key: "employment", label: "Занятость и стаж", weight: 0.2 },
  { key: "other", label: "Прочие факторы", weight: 0.1 },
];

const DOCUMENT_PLURAL = ["документ", "документа", "документов"] as const;
const YEAR_PLURAL = ["год", "года", "лет"] as const;

/** Полных лет на сегодня — для карточки клиента. */
function ageAt(birthDate: Date | undefined): number | null {
  if (!birthDate) {
    return null;
  }
  const birth = new Date(birthDate);
  if (Number.isNaN(birth.getTime())) {
    return null;
  }
  const now = new Date();
  let age = now.getFullYear() - birth.getFullYear();
  const monthDiff = now.getMonth() - birth.getMonth();
  if (monthDiff < 0 || (monthDiff === 0 && now.getDate() < birth.getDate())) {
    age -= 1;
  }
  return age >= 0 ? age : null;
}

/** Рабочее место специалиста (спека 04 §3.6): заявка, скоринг и решение. */
export function OfficerApplicationPage() {
  const { id: idParam } = useParams();
  const id = Number(idParam);
  const application = useApplication(id);
  const problem = useProblem(application.error);
  useOfficerCrumb(application.data ? `Рабочее место · ${application.data.number}` : undefined);

  if (!Number.isFinite(id)) {
    return (
      <>
        <Link className="back-link" to="/officer/applications">
          <Icon name="arrow-left" size="sm" />
          Реестр заявок
        </Link>
        <div className="state-page">
          <div className="state-page__code">404</div>
          <div className="page-head__title">Заявка не найдена</div>
          <p className="muted">Проверьте адрес или вернитесь к реестру заявок.</p>
          <Link className="btn btn--primary" to="/officer/applications">
            В реестр
          </Link>
        </div>
      </>
    );
  }

  if (application.isPending) {
    return <LoadingBlock label="Загружаем заявку…" />;
  }

  if (application.error || !application.data) {
    return problem ? (
      <ErrorPanel problem={problem} onRetry={() => void application.refetch()} />
    ) : (
      <LoadingBlock label="Загружаем заявку…" />
    );
  }

  return <Workplace key={application.data.id} application={application.data} />;
}

function Workplace({ application }: { application: ApplicationCardDto }) {
  const id = application.id;
  const queryClient = useQueryClient();
  const [notice, setNotice] = useState<string | null>(null);
  const [actionProblem, setActionProblem] = useState<ApiProblem | null>(null);

  const [showRequestDialog, setShowRequestDialog] = useState(false);
  const [requestComment, setRequestComment] = useState("");
  const [requestCommentError, setRequestCommentError] = useState<string | undefined>(undefined);
  const [requestTypesError, setRequestTypesError] = useState<string | undefined>(undefined);
  const [requestedTypes, setRequestedTypes] = useState<DocumentType[]>([]);
  const [requesting, setRequesting] = useState(false);

  const [rerunning, setRerunning] = useState(false);

  const [showApproveDialog, setShowApproveDialog] = useState(false);
  const [approvedAmount, setApprovedAmount] = useState("");
  const [approvedTermMonths, setApprovedTermMonths] = useState("");
  const [approveComment, setApproveComment] = useState("");
  const [approveAmountError, setApproveAmountError] = useState<string | undefined>(undefined);
  const [approveTermError, setApproveTermError] = useState<string | undefined>(undefined);
  const [approving, setApproving] = useState(false);

  const [showRejectDialog, setShowRejectDialog] = useState(false);
  const [rejectReason, setRejectReason] = useState("");
  const [rejectError, setRejectError] = useState<string | undefined>(undefined);
  const [rejecting, setRejecting] = useState(false);

  const [issuing, setIssuing] = useState(false);
  const [downloading, setDownloading] = useState(false);
  const [showIssueDialog, setShowIssueDialog] = useState(false);

  const refresh = () => {
    queryClient.invalidateQueries({ queryKey: ["application", id] });
    queryClient.invalidateQueries({ queryKey: ["officer-applications"] });
    queryClient.invalidateQueries({ queryKey: ["applications"] });
    queryClient.invalidateQueries({ queryKey: ["dashboard"] });
  };

  const canRequestDocuments = application.allowedOperations.includes("requestDocuments");
  const canRerunScoring = application.allowedOperations.includes("scoring");
  const canDecide = application.allowedOperations.includes("decision");
  const canIssue = application.allowedOperations.includes("issue");
  const canDownloadContract = application.allowedOperations.includes("downloadContract");

  const scoring = application.latestScoring;
  const decision = application.decision;
  const contract = application.contract;
  const client = application.client;
  const isException = application.status === "UNDER_REVIEW";
  const isTerminal = TERMINAL_STATUSES.includes(application.status);
  const missing = missingRequiredTypes(application.documents);
  const firstChange = application.history[0];
  // Повторная подача после запроса документов — тоже «отправлена», берём последнюю.
  const submittedChange = [...application.history]
    .reverse()
    .find((change) => change.event === "submit" || change.event === "resubmit");
  const age = ageAt(client.birthDate);

  const referralReason =
    scoring?.recommendationReason ??
    [...application.history]
      .reverse()
      .find((change) => change.event === "referToOfficer" || change.event === "escalate")?.comment;

  const rate = scoring?.interestRate;
  const amountValue = parseAmount(approvedAmount);
  const termValue = Number(approvedTermMonths);
  const projectedPayment =
    rate !== undefined && amountValue > 0 && termValue > 0
      ? annuityPayment(amountValue, termValue, rate)
      : undefined;

  const decisionPayment =
    decision?.decision === "APPROVED"
      ? (contract?.monthlyPayment ??
        (rate !== undefined &&
        decision.approvedAmount !== undefined &&
        decision.approvedTermMonths !== undefined
          ? annuityPayment(decision.approvedAmount, decision.approvedTermMonths, rate)
          : undefined))
      : undefined;

  // Документы актуальны, если проверены, не менялись после проверки и не старше 12 месяцев.
  const documentsBadge = client.documentsCurrent ? (
    <span className="badge badge--ok">
      <span className="badge__dot" aria-hidden="true" />
      документы проверены {formatDate(client.documentsVerifiedAt)}
    </span>
  ) : (
    <span className="badge badge--warn">
      <span className="badge__dot" aria-hidden="true" />
      документы не проверены
    </span>
  );

  // Замок профиля и проверенность документов — независимые отметки (ADR 0022, 0024).
  // На карточке специалиста замок показываем как подтверждение профиля: клиенту он
  // запрещает менять ФИО, дату рождения и паспорт, а специалисту важен сам факт проверки.
  const profileBadge = client.profileLockedAt ? (
    <span className="badge badge--ok">
      <span className="badge__dot" aria-hidden="true" />
      профиль подтверждён {formatDate(client.profileLockedAt)}
    </span>
  ) : (
    <span className="badge badge--neutral">
      <span className="badge__dot" aria-hidden="true" />
      профиль не подтверждён
    </span>
  );

  const contractBadge = contract ? (
    contract.signedAt ? (
      <span className="badge badge--ok">
        <span className="badge__dot" aria-hidden="true" />
        подписан {formatDate(contract.signedAt)}
      </span>
    ) : application.status === "CANCELLED" ? (
      <span className="badge badge--neutral">
        <span className="badge__dot" aria-hidden="true" />
        отказ клиента
      </span>
    ) : application.status === "EXPIRED" ? (
      <span className="badge badge--neutral">
        <span className="badge__dot" aria-hidden="true" />
        срок истёк
      </span>
    ) : (
      <span className="badge badge--warn">
        <span className="badge__dot" aria-hidden="true" />
        ждёт подписания
      </span>
    )
  ) : null;

  const openRequestDialog = () => {
    setRequestedTypes(missing);
    setRequestComment("");
    setRequestCommentError(undefined);
    setRequestTypesError(undefined);
    setShowRequestDialog(true);
  };

  const toggleRequestedType = (type: DocumentType) => {
    setRequestedTypes((current) =>
      current.includes(type) ? current.filter((value) => value !== type) : [...current, type],
    );
    setRequestTypesError(undefined);
  };

  const handleRequestDocuments = async () => {
    const comment = requestComment.trim();
    const commentError = comment.length === 0 ? "Комментарий обязателен" : undefined;
    const typesError = requestedTypes.length === 0 ? "Выберите хотя бы один тип" : undefined;
    setRequestCommentError(commentError);
    setRequestTypesError(typesError);
    if (commentError || typesError) {
      return;
    }
    setRequesting(true);
    setActionProblem(null);
    try {
      await requestDocuments(id, { comment, documentTypes: requestedTypes });
      setShowRequestDialog(false);
      setNotice("Документы запрошены: клиент получит уведомление, заявка ждёт новый пакет.");
      refresh();
    } catch (mutationError) {
      setActionProblem(await readProblem(mutationError));
      setShowRequestDialog(false);
    } finally {
      setRequesting(false);
    }
  };

  const handleRerunScoring = async () => {
    setRerunning(true);
    setActionProblem(null);
    try {
      const result = await rerunScoring(id);
      setNotice(
        `Скоринг пересчитан: балл ${result.score}. ${
          RECOMMENDATION_LABELS[result.recommendation] ?? result.recommendation
        }.`,
      );
      refresh();
    } catch (mutationError) {
      setActionProblem(await readProblem(mutationError));
    } finally {
      setRerunning(false);
    }
  };

  const openApproveDialog = () => {
    setApprovedAmount(formatAmountInput(application.amount));
    setApprovedTermMonths(String(application.termMonths));
    setApproveComment("");
    setApproveAmountError(undefined);
    setApproveTermError(undefined);
    setShowApproveDialog(true);
  };

  const handleApprove = async () => {
    const amount = parseAmount(approvedAmount);
    const term = Number(approvedTermMonths);
    const amountError =
      !Number.isFinite(amount) || amount < 1 || amount > MAX_AMOUNT
        ? `Сумма от 1 до ${MAX_AMOUNT.toLocaleString("ru-RU")} ₽`
        : undefined;
    const termError =
      !Number.isInteger(term) || term < MIN_TERM_MONTHS || term > MAX_TERM_MONTHS
        ? `Срок от ${MIN_TERM_MONTHS} до ${MAX_TERM_MONTHS} месяцев`
        : undefined;
    setApproveAmountError(amountError);
    setApproveTermError(termError);
    if (amountError || termError) {
      return;
    }
    setApproving(true);
    setActionProblem(null);
    try {
      await makeDecision(id, {
        decision: "APPROVED",
        reason: approveComment.trim() || "Одобрено кредитным специалистом",
        approvedAmount: amount,
        approvedTermMonths: term,
      });
      setShowApproveDialog(false);
      setNotice("Кредит одобрен. Договор сформирован.");
      refresh();
    } catch (mutationError) {
      setActionProblem(await readProblem(mutationError));
      setShowApproveDialog(false);
    } finally {
      setApproving(false);
    }
  };

  const openRejectDialog = () => {
    setRejectReason("");
    setRejectError(undefined);
    setShowRejectDialog(true);
  };

  const handleReject = async () => {
    const reason = rejectReason.trim();
    if (reason.length < 5) {
      setRejectError("Укажите причину не короче 5 символов");
      return;
    }
    setRejecting(true);
    setActionProblem(null);
    try {
      await makeDecision(id, { decision: "REJECTED", reason });
      setShowRejectDialog(false);
      setNotice("Заявка отклонена.");
      refresh();
    } catch (mutationError) {
      setActionProblem(await readProblem(mutationError));
      setShowRejectDialog(false);
    } finally {
      setRejecting(false);
    }
  };

  const handleIssue = async () => {
    setIssuing(true);
    setActionProblem(null);
    try {
      await issueApplication(id);
      setNotice("Кредит выдан.");
      refresh();
    } catch (mutationError) {
      setActionProblem(await readProblem(mutationError));
    } finally {
      setIssuing(false);
      setShowIssueDialog(false);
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

  const actionBlock = (() => {
    if (isException) {
      return (
        <>
          <div
            className="ds-row ds-row--wrap"
            style={{ marginTop: decision || contract ? "var(--space-4)" : 0 }}
          >
            <button
              type="button"
              className="btn btn--primary"
              onClick={openApproveDialog}
              disabled={!canDecide}
            >
              <Icon name="check" size="sm" />
              Одобрить
            </button>
            <button
              type="button"
              className="btn btn--danger"
              onClick={openRejectDialog}
              disabled={!canDecide}
            >
              Отказать
            </button>
          </div>
          <p className="meta" style={{ marginTop: "var(--space-3)" }}>
            Ставка определяется баллом и не редактируется. Сумму и срок можно изменить в пределах
            продуктовых лимитов.
          </p>
        </>
      );
    }
    if (application.status === "NEEDS_DOCUMENTS") {
      return (
        <div style={{ marginTop: "var(--space-4)" }}>
          <Notice variant="warn" title="Ждём документы от клиента">
            <p>После загрузки полного пакета заявка вернётся в конвейер автоматически.</p>
          </Notice>
        </div>
      );
    }
    if (["SUBMITTED", "DOCUMENT_CHECK", "SCORING"].includes(application.status)) {
      return (
        <div style={{ marginTop: "var(--space-4)" }}>
          <Notice variant="info" title="Автоматическая обработка">
            <p>Заявка проходит шаги конвейера. Вмешательство не требуется.</p>
          </Notice>
        </div>
      );
    }
    if (application.status === "CONTRACT_SIGNED") {
      return (
        <div style={{ marginTop: "var(--space-4)" }}>
          <Notice variant="ok" title="Договор подписан">
            <p>
              Выдача выполнится автоматически. Кнопка выше — аварийный путь, если автоматическая
              выдача не прошла.
            </p>
          </Notice>
        </div>
      );
    }
    if (application.status === "APPROVED") {
      return (
        <div style={{ marginTop: "var(--space-4)" }}>
          <Notice variant="info" title="Ждём подписания клиентом">
            <p>Клиент может подписать договор в течение 14 дней с момента одобрения.</p>
          </Notice>
        </div>
      );
    }
    return (
      <p className="meta" style={{ marginTop: "var(--space-4)" }}>
        Заявка закрыта. Действия недоступны.
      </p>
    );
  })();

  return (
    <>
      <Link className="back-link" to="/officer/applications">
        <Icon name="arrow-left" size="sm" />
        Реестр заявок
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
                Клиент <b>{client.fullName}</b>
              </span>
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
            {canRequestDocuments ? (
              <button type="button" className="btn btn--secondary" onClick={openRequestDialog}>
                <Icon name="file" size="sm" />
                Запросить документы
              </button>
            ) : null}
            {contract && canDownloadContract ? (
              <button
                type="button"
                className="btn btn--secondary"
                onClick={() => void handleDownloadContract()}
                disabled={downloading}
              >
                <Icon name="download" size="sm" />
                {downloading ? "Готовим PDF…" : "Договор"}
              </button>
            ) : null}
            {canIssue ? (
              <button
                type="button"
                className="btn btn--primary"
                onClick={() => setShowIssueDialog(true)}
                disabled={issuing}
              >
                Подтвердить выдачу
              </button>
            ) : null}
          </div>
        </div>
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
          </Notice>
        </div>
      ) : null}

      <div className="workspace" style={{ marginTop: "var(--space-6)" }}>
        <section className="panel">
          <div className="panel__head">
            <div className="panel__title">Заявка и клиент</div>
            <span className="tag">
              {application.documents.length}{" "}
              {formatPlural(application.documents.length, DOCUMENT_PLURAL)}
            </span>
          </div>
          <div className="panel__body">
            <dl className="dl">
              <dt>Сумма</dt>
              <dd className="mono">{formatMoney(application.amount)}</dd>
              <dt>Срок</dt>
              <dd className="mono">{application.termMonths} мес.</dd>
              <dt>Цель</dt>
              <dd>{application.purpose}</dd>
              <dt>Отправлена</dt>
              <dd>{submittedChange ? formatDateTime(submittedChange.changedAt) : "—"}</dd>
            </dl>

            <hr className="divider" style={{ margin: "var(--space-4) 0" }} />

            <div className="ds-row" style={{ gap: "var(--space-3)" }}>
              <span className="avatar avatar--light">{formatInitials(client.fullName)}</span>
              <div>
                <div className="title-sm">{client.fullName}</div>
                <div className="meta">
                  {age !== null ? `${age} ${formatPlural(age, YEAR_PLURAL)} · ` : ""}в системе с{" "}
                  {formatDate(firstChange?.changedAt)}
                </div>
              </div>
            </div>

            <dl className="dl" style={{ marginTop: "var(--space-3)" }}>
              <dt>Телефон</dt>
              <dd>{client.phone}</dd>
              <dt>Паспорт</dt>
              <dd className="mono">{client.passportMasked}</dd>
              <dt>Документы</dt>
              <dd>{documentsBadge}</dd>
              <dt>Профиль</dt>
              <dd>{profileBadge}</dd>
            </dl>

            <div className="section-label" style={{ marginTop: "var(--space-5)" }}>
              Документы
            </div>
            {application.documents.length === 0 ? (
              <p className="muted body-sm">Документов нет.</p>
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
                        · {formatBytes(document.sizeBytes)}
                      </span>
                    </span>
                  </div>
                ))}
              </div>
            )}

            {missing.length > 0 && application.status !== "APPROVED" && !isTerminal ? (
              <div style={{ marginTop: "var(--space-3)" }}>
                <Notice variant="warn" title="Пакет неполный">
                  <p>{missing.map((type) => DOCUMENT_TYPE_LABELS[type]).join(", ")}</p>
                </Notice>
              </div>
            ) : null}
          </div>
        </section>

        <section className="panel">
          <div className="panel__head">
            <div>
              <div className="panel__title">Скоринг</div>
              <div className="panel__sub">Аддитивно-весовая модель, шкала 0–1000</div>
            </div>
            {scoring && isException && canRerunScoring ? (
              <button
                type="button"
                className="btn btn--ghost btn--sm"
                onClick={() => void handleRerunScoring()}
                disabled={rerunning}
              >
                <Icon name="refresh" size="sm" />
                {rerunning ? "Считаем…" : "Пересчитать"}
              </button>
            ) : null}
          </div>
          <div className="panel__body">
            {!scoring ? (
              <p className="muted body-sm">Скоринг ещё не выполнен.</p>
            ) : (
              <>
                <div className="score-hero">
                  <div>
                    <div className="score-hero__value">{scoring.score}</div>
                    <div className="score-hero__scale">из 1000</div>
                  </div>
                  <div style={{ marginLeft: "auto", textAlign: "right" }}>
                    <div className="pdn-badge">
                      {formatPercent(scoring.pdn, 1)} <small>ПДН</small>
                    </div>
                    <div className="meta" style={{ marginTop: "var(--space-2)" }}>
                      ставка {formatPercent(scoring.interestRate)} · платёж{" "}
                      {formatMoney(scoring.monthlyPayment)}
                    </div>
                  </div>
                </div>

                <div className="factor-list">
                  {FACTORS.map((factor) => {
                    const value = scoring.factors[factor.key];
                    const percent = Math.round(value * 100);
                    return (
                      <div className="factor" key={factor.key}>
                        <div className="factor__head">
                          <span className="factor__name">{factor.label}</span>
                          <span className="factor__weight">
                            вес {Math.round(factor.weight * 100)} % · {percent}
                          </span>
                        </div>
                        <div className="factor__bar">
                          <div className="factor__fill" style={{ width: `${percent}%` }} />
                        </div>
                      </div>
                    );
                  })}
                </div>

                {isException && referralReason ? (
                  <div className="reason-box">
                    <b>Почему у специалиста:</b> {referralReason}
                  </div>
                ) : null}
              </>
            )}
          </div>
        </section>

        <section className="panel">
          <div className="panel__head">
            <div className="panel__title">Решение</div>
          </div>
          <div className="panel__body">
            {decision ? (
              <div
                className={`decision-card ${
                  decision.decision === "APPROVED" ? "decision-card--ok" : "decision-card--danger"
                }`}
              >
                <div className="decision-card__head">
                  <StatusBadge
                    status={decision.decision === "APPROVED" ? "APPROVED" : "REJECTED"}
                  />
                  <span className="meta">
                    {decision.mode === "AUTO" ? "автоматически" : "специалистом"} ·{" "}
                    {formatDateTime(decision.createdAt)}
                  </span>
                </div>
                <p className="body-sm" style={{ marginTop: "var(--space-2)" }}>
                  {decision.reason}
                </p>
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
                    <div className="summary-row">
                      <span className="summary-row__label">Ставка</span>
                      <span className="summary-row__value">
                        {formatPercent(decision.interestRate ?? rate)}
                      </span>
                    </div>
                    <div className="summary-row">
                      <span className="summary-row__label">Платёж</span>
                      <span className="summary-row__value">{formatMoney(decisionPayment)}</span>
                    </div>
                  </div>
                ) : null}
              </div>
            ) : null}

            {contract ? (
              <div
                className="contract-preview"
                style={{ marginTop: decision ? "var(--space-4)" : 0 }}
              >
                <div className="ds-row ds-row--between ds-row--wrap">
                  <div>
                    <div className="mono body-sm muted">{contract.contractNumber}</div>
                    <div className="title-sm" style={{ marginTop: 2 }}>
                      Договор потребительского кредита
                    </div>
                  </div>
                  {contractBadge}
                </div>
                {application.approvalExpiresAt && application.status === "APPROVED" ? (
                  <div className="deadline" style={{ marginTop: "var(--space-3)" }}>
                    <Icon name="clock" size="sm" />
                    <div>
                      Одобрено до <b>{formatDate(application.approvalExpiresAt)}</b>
                    </div>
                  </div>
                ) : null}
              </div>
            ) : null}

            {actionBlock}
          </div>
        </section>
      </div>

      <Dialog
        open={showApproveDialog}
        title="Одобрить заявку"
        subtitle={`${application.number} · ${client.fullName}`}
        onClose={() => setShowApproveDialog(false)}
        footer={
          <>
            <button
              type="button"
              className="btn btn--secondary"
              onClick={() => setShowApproveDialog(false)}
            >
              Отмена
            </button>
            <button
              type="button"
              className="btn btn--primary"
              onClick={() => void handleApprove()}
              disabled={approving}
            >
              {approving ? "Одобряем…" : "Одобрить"}
            </button>
          </>
        }
      >
        <div className="form-grid">
          <Field
            id="approveAmount"
            label="Сумма одобрения"
            hint="Копейки через запятую"
            error={approveAmountError}
          >
            <div className="input-affix">
              <AmountInput
                id="approveAmount"
                value={approvedAmount}
                onChange={(value) => {
                  setApprovedAmount(value);
                  setApproveAmountError(undefined);
                }}
                placeholder="600 000,00"
              />
              <span className="input-affix__unit">₽</span>
            </div>
          </Field>
          <Field id="approveTerm" label="Срок" error={approveTermError}>
            <div className="input-affix">
              <input
                className="input"
                id="approveTerm"
                type="number"
                min={MIN_TERM_MONTHS}
                max={MAX_TERM_MONTHS}
                step={1}
                value={approvedTermMonths}
                onChange={(event) => {
                  setApprovedTermMonths(event.target.value);
                  setApproveTermError(undefined);
                }}
              />
              <span className="input-affix__unit">мес.</span>
            </div>
          </Field>
          <Field id="approveComment" label="Комментарий (необязательно)" className="span-2">
            <textarea
              className="textarea"
              id="approveComment"
              rows={2}
              value={approveComment}
              onChange={(event) => setApproveComment(event.target.value)}
              placeholder="Например: пакет проверен, замечаний нет"
            />
          </Field>
        </div>

        <div className="summary-rows">
          <div className="summary-row">
            <span className="summary-row__label">Ставка по баллу</span>
            <span className="summary-row__value">{formatPercent(rate)}</span>
          </div>
          <div className="summary-row">
            <span className="summary-row__label">Ежемесячный платёж</span>
            <span className="summary-row__value">{formatMoney(projectedPayment)}</span>
          </div>
        </div>

        <div style={{ marginTop: "var(--space-4)" }}>
          <Notice>
            <p>
              Ставка не редактируется. После одобрения договор сформируется сразу, а пакет
              документов будет отмечен проверенным.
            </p>
          </Notice>
        </div>
      </Dialog>

      <Dialog
        open={showRejectDialog}
        title="Отказать по заявке"
        subtitle={`${application.number} · ${client.fullName}`}
        onClose={() => setShowRejectDialog(false)}
        footer={
          <>
            <button
              type="button"
              className="btn btn--secondary"
              onClick={() => setShowRejectDialog(false)}
            >
              Отмена
            </button>
            <button
              type="button"
              className="btn btn--danger-solid"
              onClick={() => void handleReject()}
              disabled={rejecting}
            >
              {rejecting ? "Отказываем…" : "Отказать"}
            </button>
          </>
        }
      >
        <Field
          id="rejectReason"
          label="Причина отказа"
          required
          hint="Формулируйте причину так, чтобы она была понятна клиенту."
          error={rejectError}
        >
          <textarea
            className="textarea"
            id="rejectReason"
            rows={4}
            value={rejectReason}
            onChange={(event) => {
              setRejectReason(event.target.value);
              setRejectError(undefined);
            }}
            placeholder="Причина попадёт в кредитное решение и уведомление клиенту"
          />
        </Field>
      </Dialog>

      <Dialog
        open={showRequestDialog}
        title="Запросить документы"
        subtitle="Клиент получит уведомление и письмо со списком документов."
        onClose={() => setShowRequestDialog(false)}
        footer={
          <>
            <button
              type="button"
              className="btn btn--secondary"
              onClick={() => setShowRequestDialog(false)}
            >
              Отмена
            </button>
            <button
              type="button"
              className="btn btn--primary"
              onClick={() => void handleRequestDocuments()}
              disabled={
                requesting || requestComment.trim().length === 0 || requestedTypes.length === 0
              }
            >
              {requesting ? "Отправляем…" : "Запросить"}
            </button>
          </>
        }
      >
        <div className="stack">
          <div className={`field${requestTypesError ? " is-invalid" : ""}`}>
            <span className="field__label">Что нужно запросить</span>
            <div className="stack stack--tight">
              {REQUESTABLE_DOCUMENTS.map((type) => (
                <label className="check" key={type}>
                  <input
                    type="checkbox"
                    value={type}
                    checked={requestedTypes.includes(type)}
                    onChange={() => toggleRequestedType(type)}
                  />
                  <span>{DOCUMENT_TYPE_LABELS[type]}</span>
                </label>
              ))}
            </div>
            <div className="field__error">{requestTypesError}</div>
          </div>
          <Field
            id="requestComment"
            label="Комментарий клиенту"
            required
            error={requestCommentError}
          >
            <textarea
              className="textarea"
              id="requestComment"
              rows={3}
              value={requestComment}
              onChange={(event) => {
                setRequestComment(event.target.value);
                setRequestCommentError(undefined);
              }}
              placeholder="Например: не читается страница с пропиской"
            />
          </Field>
        </div>
      </Dialog>

      <Dialog
        open={showIssueDialog}
        title="Подтвердить выдачу?"
        onClose={() => setShowIssueDialog(false)}
        footer={
          <>
            <button
              type="button"
              className="btn btn--secondary"
              onClick={() => setShowIssueDialog(false)}
            >
              Отмена
            </button>
            <button
              type="button"
              className="btn btn--primary"
              onClick={() => void handleIssue()}
              disabled={issuing}
            >
              {issuing ? "Выдаём…" : "Выдать кредит"}
            </button>
          </>
        }
      >
        <p className="body">
          Аварийный путь: кредит по заявке <strong>{application.number}</strong> будет выдан без
          ожидания автоматической выдачи. Действие фиксируется в журнале аудита.
        </p>
      </Dialog>
    </>
  );
}
