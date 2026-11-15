import { useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Alert, Badge, Button, Card, Col, Form, Modal, Row, Table } from "react-bootstrap";
import { Link, useParams } from "react-router-dom";
import {
  downloadContract,
  issueApplication,
  makeDecision,
  requestDocuments,
  rerunScoring,
} from "../api/client";
import { readProblem, type ApiProblem } from "../api/errors";
import type { ApplicationCardDto, DecisionOutcome, DocumentType } from "../api/generated";
import { useApplication } from "../api/hooks";
import { useProblem } from "../api/useProblem";
import { AmountInput } from "../components/AmountInput";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { PageHeader } from "../components/PageChrome";
import { StatusBadge } from "../components/StatusBadge";
import { EMPLOYMENT_LABELS, INCOME_CONFIRMATION_LABELS } from "../borrowerProfile";
import {
  formatAmountTyping,
  formatBytes,
  formatDate,
  formatDateTime,
  formatMoney,
  parseAmount,
} from "../format";
import { MAX_AMOUNT, MAX_TERM_MONTHS, MIN_TERM_MONTHS } from "../applicationLimits";
import {
  DECISION_LABELS,
  DECISION_MODE_LABELS,
  DOCUMENT_TYPE_LABELS,
  EVENT_LABELS,
  RECOMMENDATION_LABELS,
  RECOMMENDATION_VARIANTS,
  STATUS_LABELS,
} from "../status";

const DOCUMENT_TYPES: DocumentType[] = ["PASSPORT", "INCOME_PROOF", "EMPLOYMENT_PROOF", "OTHER"];

/** Рабочее место специалиста (спека 04 §3.6): три колонки — заявка, скоринг, решение. */
export function OfficerApplicationPage() {
  const { id: idParam } = useParams();
  const id = Number(idParam);
  const application = useApplication(id);
  const problem = useProblem(application.error);

  if (!Number.isFinite(id)) {
    return (
      <>
        <PageHeader eyebrow="Рабочее место" title="Заявка не найдена" />
        <Link className="btn btn-outline-secondary" to="/officer/applications">
          К очереди
        </Link>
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

  return <Workplace application={application.data} />;
}

function Workplace({ application }: { application: ApplicationCardDto }) {
  const id = application.id;
  const queryClient = useQueryClient();
  const [notice, setNotice] = useState<string | null>(null);
  const [actionProblem, setActionProblem] = useState<ApiProblem | null>(null);

  const [showRequestDialog, setShowRequestDialog] = useState(false);
  const [requestComment, setRequestComment] = useState("");
  const [requestedTypes, setRequestedTypes] = useState<DocumentType[]>([]);
  const [requesting, setRequesting] = useState(false);

  const [rerunning, setRerunning] = useState(false);

  const [outcome, setOutcome] = useState<DecisionOutcome>("APPROVED");
  const [decisionReason, setDecisionReason] = useState("");
  const [approvedAmount, setApprovedAmount] = useState(
    () => formatAmountTyping(String(application.amount)).value,
  );
  const [approvedTermMonths, setApprovedTermMonths] = useState(() =>
    String(application.termMonths),
  );
  const [showDecisionDialog, setShowDecisionDialog] = useState(false);
  const [deciding, setDeciding] = useState(false);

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
  const profile = application.profile;
  const client = application.client;
  const isUnderReview = application.status === "UNDER_REVIEW";

  const referralReason =
    scoring?.recommendationReason ??
    [...application.history]
      .reverse()
      .find((change) => change.event === "referToOfficer" || change.event === "escalate")?.comment;

  const factors = scoring
    ? [
        { label: "Кредитная история", value: scoring.factors.creditHistory },
        { label: "Доход", value: scoring.factors.income },
        { label: "Занятость", value: scoring.factors.employment },
        { label: "Прочие", value: scoring.factors.other },
      ]
    : [];

  const amountValue = parseAmount(approvedAmount);
  const termValue = Number(approvedTermMonths);
  const decisionValid =
    decisionReason.trim().length > 0 &&
    (outcome === "REJECTED" ||
      (Number.isFinite(amountValue) &&
        amountValue > 0 &&
        amountValue <= MAX_AMOUNT &&
        Number.isInteger(termValue) &&
        termValue >= MIN_TERM_MONTHS &&
        termValue <= MAX_TERM_MONTHS));

  const openRequestDialog = () => {
    const present = new Set(application.documents.map((document) => document.docType));
    const missing = DOCUMENT_TYPES.filter((type) => !present.has(type));
    setRequestedTypes(missing.length > 0 ? missing : [...DOCUMENT_TYPES]);
    setRequestComment("");
    setShowRequestDialog(true);
  };

  const toggleRequestedType = (type: DocumentType) => {
    setRequestedTypes((current) =>
      current.includes(type) ? current.filter((value) => value !== type) : [...current, type],
    );
  };

  const handleRequestDocuments = async () => {
    setRequesting(true);
    setActionProblem(null);
    try {
      await requestDocuments(id, {
        comment: requestComment.trim(),
        documentTypes: requestedTypes,
      });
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

  const handleDecision = async () => {
    setDeciding(true);
    setActionProblem(null);
    try {
      const result = await makeDecision(id, {
        decision: outcome,
        reason: decisionReason.trim(),
        approvedAmount: outcome === "APPROVED" ? amountValue : undefined,
        approvedTermMonths: outcome === "APPROVED" ? termValue : undefined,
      });
      setShowDecisionDialog(false);
      setNotice(
        `Решение записано: ${DECISION_LABELS[result.decision]} (${DECISION_MODE_LABELS[result.mode]}).`,
      );
      refresh();
    } catch (mutationError) {
      setActionProblem(await readProblem(mutationError));
      setShowDecisionDialog(false);
    } finally {
      setDeciding(false);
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

  return (
    <>
      <PageHeader
        eyebrow={`Очередь специалиста · ${application.number}`}
        title={application.purpose}
        description={`${application.number} · ${application.termMonths} мес.`}
        actions={
          <div className="d-flex align-items-center gap-2">
            <StatusBadge status={application.status} />
            <Link className="btn btn-outline-secondary" to="/officer/applications">
              К очереди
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
      {!isUnderReview ? (
        <Alert variant="secondary">
          Заявка не в статусе «{STATUS_LABELS.UNDER_REVIEW}»: действия специалиста доступны только в
          очереди исключений. Карточка открыта для просмотра.
        </Alert>
      ) : null}

      <Row className="g-4">
        <Col xl={4}>
          <Card className="form-card h-100">
            <Card.Body>
              <h2 className="h4">Заявка и клиент</h2>
              <dl className="summary-list">
                <dt>Номер</dt>
                <dd>{application.number}</dd>
                <dt>Сумма</dt>
                <dd>{formatMoney(application.amount)}</dd>
                <dt>Срок</dt>
                <dd>{application.termMonths} мес.</dd>
                <dt>Клиент</dt>
                <dd>{client.fullName}</dd>
                <dt>Телефон</dt>
                <dd>{client.phone}</dd>
                <dt>Email</dt>
                <dd>{client.email}</dd>
                <dt>Паспорт</dt>
                <dd>{client.passportMasked}</dd>
                <dt>Дата рождения</dt>
                <dd>{formatDate(client.birthDate)}</dd>
                <dt>Документы</dt>
                <dd>
                  {client.documentsVerifiedAt ? (
                    <Badge bg="success">
                      Документы проверены {formatDate(client.documentsVerifiedAt)}
                    </Badge>
                  ) : (
                    <Badge bg="warning" text="dark">
                      Пакет проверяется впервые
                    </Badge>
                  )}
                </dd>
              </dl>

              <h3 className="h6 mt-4">Анкета заёмщика</h3>
              {profile ? (
                <dl className="summary-list">
                  <dt>Доход</dt>
                  <dd>{formatMoney(profile.monthlyIncome)}</dd>
                  <dt>Подтверждение</dt>
                  <dd>{INCOME_CONFIRMATION_LABELS[profile.incomeConfirmation]}</dd>
                  <dt>Занятость</dt>
                  <dd>{EMPLOYMENT_LABELS[profile.employmentType]}</dd>
                  <dt>Начало занятости</dt>
                  <dd>{formatDate(profile.employmentStartDate)}</dd>
                  <dt>Платежи</dt>
                  <dd>{formatMoney(profile.existingMonthlyPayments)}</dd>
                </dl>
              ) : (
                <p className="text-muted">Анкета не заполнена.</p>
              )}

              <div className="d-flex justify-content-between align-items-center mt-4 mb-2">
                <h3 className="h6 mb-0">Документы</h3>
                <span className="text-muted small">{application.documents.length} шт.</span>
              </div>
              {application.documents.length === 0 ? (
                <p className="text-muted mb-2">Документов нет.</p>
              ) : (
                <div className="table-responsive">
                  <Table size="sm" className="align-middle mb-2">
                    <thead>
                      <tr>
                        <th>Тип</th>
                        <th>Файл</th>
                        <th>Размер</th>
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
                        </tr>
                      ))}
                    </tbody>
                  </Table>
                </div>
              )}
              {canRequestDocuments ? (
                <Button variant="outline-primary" onClick={openRequestDialog}>
                  Запросить документы
                </Button>
              ) : null}
            </Card.Body>
          </Card>
        </Col>

        <Col xl={4}>
          <Card className="form-card h-100">
            <Card.Body>
              <div className="d-flex justify-content-between align-items-start gap-2">
                <h2 className="h4">Скоринг</h2>
                {canRerunScoring ? (
                  <Button
                    variant="outline-primary"
                    size="sm"
                    onClick={() => void handleRerunScoring()}
                    disabled={rerunning}
                  >
                    {rerunning ? "Считаем…" : "Пересчитать"}
                  </Button>
                ) : null}
              </div>

              {!scoring ? (
                <p className="text-muted mb-0">Расчёт ещё не выполнялся.</p>
              ) : (
                <>
                  <div className="d-flex align-items-baseline gap-3 mb-3">
                    <span className="display-5 fw-semibold">{scoring.score}</span>
                    <span className="text-muted">из 1000</span>
                  </div>
                  {scoring.recommendation ? (
                    <Alert
                      variant={RECOMMENDATION_VARIANTS[scoring.recommendation] ?? "secondary"}
                      className="py-2"
                    >
                      <strong>{RECOMMENDATION_LABELS[scoring.recommendation]}</strong>
                      {referralReason ? <div className="small mt-1">{referralReason}</div> : null}
                    </Alert>
                  ) : referralReason ? (
                    <Alert variant="warning" className="py-2">
                      {referralReason}
                    </Alert>
                  ) : null}
                  <dl className="summary-list">
                    <dt>ПДН</dt>
                    <dd>{scoring.pdn.toFixed(2)} %</dd>
                    <dt>Платёж</dt>
                    <dd>{formatMoney(scoring.monthlyPayment)}</dd>
                    <dt>Ставка по баллу</dt>
                    <dd>{scoring.interestRate.toFixed(2)} %</dd>
                    <dt>Рассчитан</dt>
                    <dd>{formatDateTime(scoring.createdAt)}</dd>
                  </dl>
                  <h3 className="h6 mt-3">Расклад по факторам</h3>
                  <Table size="sm" className="align-middle mb-0">
                    <tbody>
                      {factors.map((factor) => (
                        <tr key={factor.label}>
                          <td>{factor.label}</td>
                          <td className="text-end">{(factor.value * 100).toFixed(0)} %</td>
                        </tr>
                      ))}
                    </tbody>
                  </Table>
                </>
              )}
            </Card.Body>
          </Card>
        </Col>

        <Col xl={4}>
          <Card className="form-card h-100">
            <Card.Body>
              <h2 className="h4">Решение</h2>

              {decision ? (
                <dl className="summary-list">
                  <dt>Итог</dt>
                  <dd>
                    <Badge bg={decision.decision === "APPROVED" ? "success" : "danger"}>
                      {DECISION_LABELS[decision.decision]}
                    </Badge>{" "}
                    <span className="text-muted small">{DECISION_MODE_LABELS[decision.mode]}</span>
                  </dd>
                  <dt>Причина</dt>
                  <dd>{decision.reason}</dd>
                  {decision.approvedAmount !== undefined ? (
                    <>
                      <dt>Сумма</dt>
                      <dd>{formatMoney(decision.approvedAmount)}</dd>
                      <dt>Срок</dt>
                      <dd>{decision.approvedTermMonths} мес.</dd>
                      <dt>Ставка</dt>
                      <dd>{decision.interestRate?.toFixed(2)} %</dd>
                    </>
                  ) : null}
                  <dt>Принято</dt>
                  <dd>{formatDateTime(decision.createdAt)}</dd>
                  <dt>Автор</dt>
                  <dd>{decision.decidedBy ?? "система"}</dd>
                </dl>
              ) : (
                <p className="text-muted">Решение ещё не принято.</p>
              )}

              {contract ? (
                <>
                  <h3 className="h6 mt-3">Договор</h3>
                  <dl className="summary-list">
                    <dt>Номер</dt>
                    <dd>{contract.contractNumber}</dd>
                    <dt>Платёж</dt>
                    <dd>{formatMoney(contract.monthlyPayment)}</dd>
                    <dt>Первый платёж</dt>
                    <dd>{formatDate(contract.firstPaymentDate)}</dd>
                    <dt>Подписан</dt>
                    <dd>{contract.signedAt ? formatDateTime(contract.signedAt) : "нет"}</dd>
                  </dl>
                </>
              ) : null}

              {canDownloadContract ? (
                <Button
                  variant="outline-primary"
                  className="mb-3"
                  onClick={() => void handleDownloadContract()}
                  disabled={downloading}
                >
                  {downloading ? "Готовим PDF…" : "Скачать PDF"}
                </Button>
              ) : null}

              {canDecide ? (
                <form
                  className="mt-2"
                  onSubmit={(event) => {
                    event.preventDefault();
                    setShowDecisionDialog(true);
                  }}
                >
                  <div className="d-flex gap-2 mb-3">
                    <Button
                      type="button"
                      variant={outcome === "APPROVED" ? "success" : "outline-success"}
                      size="sm"
                      onClick={() => setOutcome("APPROVED")}
                    >
                      Одобрить
                    </Button>
                    <Button
                      type="button"
                      variant={outcome === "REJECTED" ? "danger" : "outline-danger"}
                      size="sm"
                      onClick={() => setOutcome("REJECTED")}
                    >
                      Отказать
                    </Button>
                  </div>

                  {outcome === "APPROVED" ? (
                    <Row className="g-2 mb-2">
                      <Col>
                        <Form.Label className="small text-muted mb-1">Сумма</Form.Label>
                        <AmountInput
                          className="form-control"
                          value={approvedAmount}
                          onChange={setApprovedAmount}
                        />
                      </Col>
                      <Col>
                        <Form.Label className="small text-muted mb-1">Срок, мес.</Form.Label>
                        <Form.Control
                          value={approvedTermMonths}
                          onChange={(event) => setApprovedTermMonths(event.target.value)}
                          inputMode="numeric"
                        />
                      </Col>
                    </Row>
                  ) : null}

                  {outcome === "APPROVED" && scoring ? (
                    <p className="form-hint mb-2">
                      Ставка по баллу {scoring.score} — {scoring.interestRate.toFixed(2)} %; её
                      определяет справочник, специалист не переопределяет.
                    </p>
                  ) : null}

                  <Form.Group className="mb-3" controlId="decisionReason">
                    <Form.Label className="small text-muted mb-1">
                      Причина решения (обязательно)
                    </Form.Label>
                    <Form.Control
                      as="textarea"
                      rows={3}
                      value={decisionReason}
                      onChange={(event) => setDecisionReason(event.target.value)}
                      placeholder="Например, доход подтверждён справкой, нагрузка приемлема"
                    />
                  </Form.Group>

                  <Button type="submit" variant="primary" disabled={!decisionValid}>
                    Записать решение
                  </Button>
                </form>
              ) : null}

              {canIssue ? (
                <Button
                  variant="outline-secondary"
                  className="mt-3"
                  onClick={() => setShowIssueDialog(true)}
                  disabled={issuing}
                >
                  {issuing ? "Выдаём…" : "Подтвердить выдачу"}
                </Button>
              ) : null}
            </Card.Body>
          </Card>
        </Col>
      </Row>

      <Card className="form-card mt-4">
        <Card.Body>
          <h2 className="h4">История статусов</h2>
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

      <Modal show={showRequestDialog} onHide={() => setShowRequestDialog(false)} centered>
        <Modal.Header closeButton>
          <Modal.Title>Запросить документы</Modal.Title>
        </Modal.Header>
        <Modal.Body>
          <p>
            Клиент получит уведомление, а заявка перейдёт в «{STATUS_LABELS.NEEDS_DOCUMENTS}» до
            загрузки нового пакета.
          </p>
          <Form.Group className="mb-3" controlId="requestComment">
            <Form.Label>Комментарий клиенту</Form.Label>
            <Form.Control
              as="textarea"
              rows={3}
              value={requestComment}
              onChange={(event) => setRequestComment(event.target.value)}
              placeholder="Что именно нужно загрузить"
            />
          </Form.Group>
          <Form.Label className="small text-muted">Какие документы нужны</Form.Label>
          {DOCUMENT_TYPES.map((type) => (
            <Form.Check
              key={type}
              type="checkbox"
              id={`request-${type}`}
              label={DOCUMENT_TYPE_LABELS[type]}
              checked={requestedTypes.includes(type)}
              onChange={() => toggleRequestedType(type)}
            />
          ))}
        </Modal.Body>
        <Modal.Footer>
          <Button variant="outline-secondary" onClick={() => setShowRequestDialog(false)}>
            Отмена
          </Button>
          <Button
            onClick={() => void handleRequestDocuments()}
            disabled={
              requesting || requestComment.trim().length === 0 || requestedTypes.length === 0
            }
          >
            {requesting ? "Отправляем…" : "Запросить"}
          </Button>
        </Modal.Footer>
      </Modal>

      <Modal show={showIssueDialog} onHide={() => setShowIssueDialog(false)} centered>
        <Modal.Header closeButton>
          <Modal.Title>Подтвердите выдачу</Modal.Title>
        </Modal.Header>
        <Modal.Body>
          <p className="mb-0">
            Выдать кредит по заявке <strong>{application.number}</strong>? Деньги будут перечислены
            клиенту, отменить это нельзя.
          </p>
        </Modal.Body>
        <Modal.Footer>
          <Button variant="outline-secondary" onClick={() => setShowIssueDialog(false)}>
            Отмена
          </Button>
          <Button variant="primary" onClick={() => void handleIssue()} disabled={issuing}>
            {issuing ? "Выдаём…" : "Выдать кредит"}
          </Button>
        </Modal.Footer>
      </Modal>

      <Modal show={showDecisionDialog} onHide={() => setShowDecisionDialog(false)} centered>
        <Modal.Header closeButton>
          <Modal.Title>Подтвердите решение</Modal.Title>
        </Modal.Header>
        <Modal.Body>
          {outcome === "APPROVED" ? (
            <p className="mb-0">
              Одобрить <strong>{formatMoney(amountValue)}</strong> на{" "}
              <strong>{termValue} мес.</strong>
              {scoring ? (
                <>
                  {" "}
                  под <strong>{scoring.interestRate.toFixed(2)} %</strong>?
                </>
              ) : (
                "?"
              )}{" "}
              После одобрения договор сформируется автоматически.
            </p>
          ) : (
            <p className="mb-0">
              Отказать по заявке <strong>{application.number}</strong>? Это финальный отказ банка с
              указанной причиной.
            </p>
          )}
        </Modal.Body>
        <Modal.Footer>
          <Button variant="outline-secondary" onClick={() => setShowDecisionDialog(false)}>
            Отмена
          </Button>
          <Button
            variant={outcome === "APPROVED" ? "success" : "danger"}
            onClick={() => void handleDecision()}
            disabled={deciding}
          >
            {deciding ? "Записываем…" : outcome === "APPROVED" ? "Одобрить" : "Отказать"}
          </Button>
        </Modal.Footer>
      </Modal>
    </>
  );
}
