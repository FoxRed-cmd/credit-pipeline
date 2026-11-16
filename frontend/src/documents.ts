import type { DocumentDto, DocumentType } from "./api/generated";
import type { ApiProblem } from "./api/errors";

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

/** Распознаются только фотографии и сканы: бэкенд принимает JPEG и PNG (иначе 415). */
export const PASSPORT_OCR_ACCEPT = "image/jpeg,image/png";
export const PASSPORT_OCR_HINT = "JPG или PNG до 10 МБ — PDF распознать нельзя";

/** Лимит проверяется до отправки: сервер тоже ответит 413, но файл незачем гонять зря. */
export function tooLargeDocumentProblem(file: File): ApiProblem | null {
  if (file.size <= MAX_DOCUMENT_BYTES) {
    return null;
  }
  return {
    type: "/errors/document-too-large",
    title: "Файл слишком большой",
    status: 413,
    detail: `«${file.name}» больше 10 МБ.`,
  };
}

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
