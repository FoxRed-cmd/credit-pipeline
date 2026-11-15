import type { DocumentDto, DocumentType } from "./api/generated";

/** Обязательные документы пакета: без них заявку нельзя отправить. */
export const REQUIRED_DOCUMENT_TYPES: DocumentType[] = [
  "PASSPORT",
  "INCOME_PROOF",
  "EMPLOYMENT_PROOF",
];

export function missingRequiredTypes(documents: DocumentDto[]): DocumentType[] {
  const present = new Set(documents.map((document) => document.docType));
  return REQUIRED_DOCUMENT_TYPES.filter((type) => !present.has(type));
}
