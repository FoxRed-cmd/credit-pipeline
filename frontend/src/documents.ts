import type { DocumentDto, DocumentType } from "./api/generated";

/** Обязательные документы пакета: без них заявку нельзя отправить. */
export const REQUIRED_DOCUMENT_TYPES: DocumentType[] = [
  "PASSPORT",
  "INCOME_PROOF",
  "EMPLOYMENT_PROOF",
];

export const DOCUMENT_TYPES: DocumentType[] = [...REQUIRED_DOCUMENT_TYPES, "OTHER"];

export const MAX_DOCUMENT_BYTES = 10 * 1024 * 1024;

export const DOCUMENT_ACCEPT = ".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png";

export const DOCUMENT_UPLOAD_HINT = "PDF, JPG или PNG до 10 МБ";

const TYPE_ORDER: Record<DocumentType, number> = {
  PASSPORT: 0,
  INCOME_PROOF: 1,
  EMPLOYMENT_PROOF: 2,
  OTHER: 3,
};

export function sortDocumentsByType(documents: DocumentDto[]): DocumentDto[] {
  return [...documents].sort(
    (left, right) =>
      TYPE_ORDER[left.docType] - TYPE_ORDER[right.docType] ||
      new Date(right.uploadedAt).getTime() - new Date(left.uploadedAt).getTime(),
  );
}

/** Тип документа по имени файла: как в прототипе, с запасным вариантом из формы. */
export function guessDocumentType(fileName: string, fallback: DocumentType): DocumentType {
  const lower = fileName.toLowerCase();
  if (lower.includes("паспорт")) {
    return "PASSPORT";
  }
  if (lower.includes("справк") || lower.includes("ндфл") || lower.includes("доход")) {
    return "INCOME_PROOF";
  }
  if (lower.includes("труд") || lower.includes("занятост")) {
    return "EMPLOYMENT_PROOF";
  }
  return fallback;
}

export function missingRequiredTypes(documents: DocumentDto[]): DocumentType[] {
  const present = new Set(documents.map((document) => document.docType));
  return REQUIRED_DOCUMENT_TYPES.filter((type) => !present.has(type));
}
