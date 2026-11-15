import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useRef, useState, type FormEvent } from "react";
import { Alert, Button, Form } from "react-bootstrap";
import { deleteMyDocument, uploadMyDocument } from "../api/client";
import { readProblem, type ApiProblem } from "../api/errors";
import type { DocumentDto, DocumentType } from "../api/generated";
import { useProfileDocuments } from "../api/hooks";
import { formatBytes, formatDateTime } from "../format";
import { missingRequiredTypes } from "../documents";
import { DOCUMENT_TYPE_LABELS } from "../status";

const MAX_DOCUMENT_BYTES = 10 * 1024 * 1024;
const DOCUMENT_TYPES: DocumentType[] = ["PASSPORT", "INCOME_PROOF", "EMPLOYMENT_PROOF", "OTHER"];

interface ProfileDocumentLibraryProps {
  selectable?: boolean;
  selectedIds?: number[];
  onSelectionChange?: (ids: number[]) => void;
  compact?: boolean;
}

export function ProfileDocumentLibrary({
  selectable = false,
  selectedIds,
  onSelectionChange,
  compact = false,
}: ProfileDocumentLibraryProps) {
  const queryClient = useQueryClient();
  const documentsQuery = useProfileDocuments();
  const [docType, setDocType] = useState<DocumentType>("PASSPORT");
  const [file, setFile] = useState<File | null>(null);
  const [dragging, setDragging] = useState(false);
  const [inputKey, setInputKey] = useState(0);
  const [problem, setProblem] = useState<ApiProblem | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [deletingId, setDeletingId] = useState<number | null>(null);
  const selection = selectedIds ?? [];
  const dropRef = useRef<HTMLDivElement>(null);

  const refresh = () => queryClient.invalidateQueries({ queryKey: ["profile-documents"] });

  const upload = useMutation({
    mutationFn: () => {
      if (!file) {
        throw new Error("file-required");
      }
      return uploadMyDocument(file, docType);
    },
    onSuccess: async (uploaded) => {
      setFile(null);
      setInputKey((key) => key + 1);
      setProblem(null);
      setNotice("Документ добавлен в профиль.");
      if (selectable) {
        onSelectionChange?.([...new Set([...selection, uploaded.id])]);
      }
      await refresh();
    },
    onError: async (error) => {
      setNotice(null);
      setProblem(await readProblem(error));
    },
  });

  const remove = useMutation({
    mutationFn: (id: number) => deleteMyDocument(id),
    onSuccess: async (_result, id) => {
      setProblem(null);
      setNotice("Документ удалён из профиля.");
      if (selectable) {
        onSelectionChange?.(selection.filter((value) => value !== id));
      }
      setDeletingId(null);
      await refresh();
    },
    onError: async (error) => {
      setDeletingId(null);
      setNotice(null);
      setProblem(await readProblem(error));
    },
  });

  const handleUpload = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!file) {
      return;
    }
    if (file.size > MAX_DOCUMENT_BYTES) {
      setProblem({
        type: "/errors/document-too-large",
        title: "Файл слишком большой",
        status: 413,
        detail: "Максимальный размер документа — 10 МБ.",
      });
      return;
    }
    upload.mutate();
  };

  const documents = documentsQuery.data ?? [];
  const missing = missingRequiredTypes(documents);

  const toggle = (document: DocumentDto) => {
    if (!selectable) {
      return;
    }
    onSelectionChange?.(
      selection.includes(document.id)
        ? selection.filter((value) => value !== document.id)
        : [...selection, document.id],
    );
  };

  return (
    <div className="stack">
      {problem ? (
        <Alert variant="danger">
          <strong>{problem.title}.</strong> {problem.detail}
        </Alert>
      ) : null}
      {notice ? (
        <Alert variant="success" dismissible onClose={() => setNotice(null)}>
          {notice}
        </Alert>
      ) : null}

      {documentsQuery.isPending ? (
        <p className="meta">Загружаем документы профиля…</p>
      ) : documentsQuery.error ? (
        <Alert variant="warning">
          Не удалось загрузить документы профиля.{" "}
          <button type="button" className="link-btn" onClick={() => void documentsQuery.refetch()}>
            Повторить
          </button>
        </Alert>
      ) : documents.length === 0 ? (
        <div className="empty">
          <div className="empty__icon" aria-hidden="true">
            +
          </div>
          <p className="empty__title">В профиле пока нет документов</p>
          <p className="empty__text">
            Загрузите паспорт, подтверждение дохода и занятости один раз — они подтянутся в
            следующую заявку автоматически.
          </p>
        </div>
      ) : (
        <>
          {missing.length > 0 ? (
            <Alert variant="warning" className="mb-0">
              Для заявки не хватает:{" "}
              <strong>{missing.map((type) => DOCUMENT_TYPE_LABELS[type]).join(", ")}</strong>.
            </Alert>
          ) : (
            <Alert variant="success" className="mb-0">
              Полный пакет: паспорт, подтверждение дохода и занятости.
            </Alert>
          )}

          <div className="doc-list">
            {documents.map((document) => {
              const checked = selectable && selection.includes(document.id);
              const content = (
                <>
                  {selectable ? (
                    <input
                      type="checkbox"
                      checked={checked}
                      onChange={() => toggle(document)}
                      aria-label={`Приложить ${DOCUMENT_TYPE_LABELS[document.docType]}`}
                    />
                  ) : (
                    <span className="doc-item__icon" aria-hidden="true">
                      {document.mimeType === "application/pdf" ? "PDF" : "IMG"}
                    </span>
                  )}
                  <span className="grow">
                    <span className="doc-choice__title">
                      {DOCUMENT_TYPE_LABELS[document.docType] ?? document.docType}
                    </span>
                    <span className="doc-choice__meta">
                      <a href={document.downloadUrl} target="_blank" rel="noreferrer">
                        {document.fileName}
                      </a>{" "}
                      · {formatBytes(document.sizeBytes)} · {formatDateTime(document.uploadedAt)}
                    </span>
                  </span>
                  {!selectable ? (
                    <span className="doc-item__actions">
                      <Button
                        variant="outline-danger"
                        size="sm"
                        disabled={deletingId === document.id}
                        onClick={() => {
                          setDeletingId(document.id);
                          remove.mutate(document.id);
                        }}
                      >
                        {deletingId === document.id ? "Удаляем…" : "Удалить"}
                      </Button>
                    </span>
                  ) : null}
                </>
              );

              return selectable ? (
                <label key={document.id} className="doc-choice">
                  {content}
                </label>
              ) : (
                <div key={document.id} className="doc-item">
                  {content}
                </div>
              );
            })}
          </div>
        </>
      )}

      {!compact || selectable ? (
        <form className="mt-2" onSubmit={handleUpload}>
          <div className="ds-row ds-row--wrap ds-row--top" style={{ alignItems: "flex-end" }}>
            <div className="field" style={{ minWidth: 220 }}>
              <label className="field__label" htmlFor="profileDocumentType">
                Тип документа
              </label>
              <Form.Select
                id="profileDocumentType"
                value={docType}
                onChange={(event) => setDocType(event.target.value as DocumentType)}
              >
                {DOCUMENT_TYPES.map((type) => (
                  <option key={type} value={type}>
                    {DOCUMENT_TYPE_LABELS[type]}
                  </option>
                ))}
              </Form.Select>
            </div>
            <div className="grow">
              <div
                ref={dropRef}
                className={`dropzone${dragging ? " is-over" : ""}`}
                onDragOver={(event) => {
                  event.preventDefault();
                  setDragging(true);
                }}
                onDragLeave={() => setDragging(false)}
                onDrop={(event) => {
                  event.preventDefault();
                  setDragging(false);
                  const dropped = event.dataTransfer.files?.[0];
                  if (dropped) {
                    setFile(dropped);
                  }
                }}
              >
                <label htmlFor="profileDocumentFile" className="dropzone__title">
                  {file ? file.name : "Перетащите файл или нажмите, чтобы выбрать"}
                </label>
                <span className="dropzone__hint">PDF, JPG или PNG до 10 МБ</span>
                <input
                  key={inputKey}
                  id="profileDocumentFile"
                  type="file"
                  accept=".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png"
                  onChange={(event) =>
                    setFile((event.target as HTMLInputElement).files?.[0] ?? null)
                  }
                />
              </div>
            </div>
            <Button type="submit" disabled={!file || upload.isPending}>
              {upload.isPending ? "Загружаем…" : "Добавить в профиль"}
            </Button>
          </div>
        </form>
      ) : null}
    </div>
  );
}
