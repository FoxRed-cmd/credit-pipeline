import type { DocumentDto } from "../api/generated";
import { REQUIRED_DOCUMENT_TYPES, missingRequiredTypes, sortDocumentsByType } from "../documents";
import { formatBytes, formatDate } from "../format";
import { DOCUMENT_TYPE_LABELS } from "../status";
import { Notice } from "./Notice";

interface DocumentChecklistProps {
  documents: DocumentDto[];
  selectedIds: number[];
  onToggle: (id: number) => void;
  showStatus?: boolean;
  idPrefix?: string;
}

/** Чек-лист личной библиотеки: порядок типов, отметки и статус комплекта. */
export function DocumentChecklist({
  documents,
  selectedIds,
  onToggle,
  showStatus = true,
  idPrefix = "doc",
}: DocumentChecklistProps) {
  const sorted = sortDocumentsByType(documents);
  const selected = sorted.filter((document) => selectedIds.includes(document.id));
  const missing = missingRequiredTypes(selected);

  return (
    <div className="stack stack--tight">
      <div className="doc-checklist">
        {sorted.map((document) => (
          <label className="doc-choice" key={document.id}>
            <input
              id={`${idPrefix}-${document.id}`}
              type="checkbox"
              checked={selectedIds.includes(document.id)}
              onChange={() => onToggle(document.id)}
              aria-label={`Приложить ${DOCUMENT_TYPE_LABELS[document.docType]}`}
            />
            <span className="doc-choice__body">
              <span className="doc-choice__title">
                {DOCUMENT_TYPE_LABELS[document.docType] ?? document.docType}
                {REQUIRED_DOCUMENT_TYPES.includes(document.docType) ? (
                  <span className="tag">обязательный</span>
                ) : null}
              </span>
              <span className="doc-choice__meta">
                {document.fileName} · {formatBytes(document.sizeBytes)} ·{" "}
                {formatDate(document.uploadedAt)}
              </span>
            </span>
          </label>
        ))}
      </div>
      {showStatus ? (
        missing.length > 0 ? (
          <Notice variant="warn" title="Не хватает документов">
            <p>{missing.map((type) => DOCUMENT_TYPE_LABELS[type]).join(", ")}</p>
          </Notice>
        ) : (
          <Notice variant="ok" title="Комплект готов">
            <p>Все обязательные документы выбраны.</p>
          </Notice>
        )
      ) : null}
    </div>
  );
}
