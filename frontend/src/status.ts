import type {
  ApplicationStatus,
  DecisionMode,
  DecisionOutcome,
  DeliveryStatus,
  DocumentType,
  NotificationType,
  Recommendation,
} from "./api/generated";

export const STATUS_LABELS: Record<ApplicationStatus, string> = {
  DRAFT: "Черновик",
  SUBMITTED: "Отправлена",
  DOCUMENT_CHECK: "Проверка документов",
  NEEDS_DOCUMENTS: "Нужны документы",
  SCORING: "Скоринг",
  UNDER_REVIEW: "На рассмотрении",
  APPROVED: "Одобрена",
  REJECTED: "Отказ банка",
  CANCELLED: "Отказ клиента",
  EXPIRED: "Срок истёк",
  CONTRACT_SIGNED: "Договор подписан",
  ISSUED: "Кредит выдан",
};

export const STATUS_VARIANTS: Record<ApplicationStatus, string> = {
  DRAFT: "secondary",
  SUBMITTED: "info",
  DOCUMENT_CHECK: "info",
  NEEDS_DOCUMENTS: "warning",
  SCORING: "info",
  UNDER_REVIEW: "warning",
  APPROVED: "success",
  REJECTED: "danger",
  CANCELLED: "dark",
  EXPIRED: "dark",
  CONTRACT_SIGNED: "success",
  ISSUED: "success",
};

export const EVENT_LABELS: Record<string, string> = {
  created: "Заявка создана",
  submit: "Заявка отправлена",
  autoCheck: "Автоматическая проверка документов",
  requestDocuments: "Запрошены документы",
  resubmit: "Заявка отправлена повторно",
  startScoring: "Запущен скоринг",
  approveAutomatically: "Автоматическое одобрение",
  rejectAutomatically: "Автоматический отказ",
  referToOfficer: "Передана специалисту",
  rerunScoring: "Скоринг пересчитан",
  approve: "Одобрено специалистом",
  reject: "Отказ специалиста",
  sign: "Договор подписан",
  decline: "Клиент отказался",
  expireOffer: "Срок одобрения истёк",
  issue: "Кредит выдан",
  issueManually: "Кредит выдан специалистом",
};

export const DOCUMENT_TYPE_LABELS: Record<DocumentType, string> = {
  PASSPORT: "Паспорт",
  INCOME_PROOF: "Подтверждение дохода",
  EMPLOYMENT_PROOF: "Подтверждение занятости",
  OTHER: "Другой документ",
};

export const RECOMMENDATION_LABELS: Record<Recommendation, string> = {
  AUTO_APPROVE: "Правила рекомендуют одобрить",
  AUTO_REJECT: "Правила рекомендуют отказать",
  MANUAL_REVIEW: "Нужно решение специалиста",
};

export const RECOMMENDATION_VARIANTS: Record<Recommendation, string> = {
  AUTO_APPROVE: "success",
  AUTO_REJECT: "danger",
  MANUAL_REVIEW: "warning",
};

export const DECISION_LABELS: Record<DecisionOutcome, string> = {
  APPROVED: "Одобрено",
  REJECTED: "Отказано",
};

export const DECISION_MODE_LABELS: Record<DecisionMode, string> = {
  AUTO: "автоматическое",
  MANUAL: "решение специалиста",
};

export const DELIVERY_STATUS_LABELS: Record<DeliveryStatus, string> = {
  PENDING: "В очереди",
  SENDING: "Отправляется",
  SENT: "Отправлено",
  FAILED: "Ошибка, будет повтор",
  DEAD: "Повторы исчерпаны",
};

export const DELIVERY_STATUS_VARIANTS: Record<DeliveryStatus, string> = {
  PENDING: "secondary",
  SENDING: "info",
  SENT: "success",
  FAILED: "warning",
  DEAD: "danger",
};

export const NOTIFICATION_TYPE_LABELS: Record<NotificationType, string> = {
  STATUS_CHANGED: "Смена статуса",
  DOCUMENTS_REQUESTED: "Запрос документов",
  DECISION_MADE: "Решение по заявке",
  CONTRACT_READY: "Договор готов",
};
