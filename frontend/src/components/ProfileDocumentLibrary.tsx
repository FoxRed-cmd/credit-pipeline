import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { deleteMyDocument, uploadMyDocument } from "../api/client";
import { readProblem, type ApiProblem } from "../api/errors";
import type { DocumentDto, DocumentType } from "../api/generated";
import { useProfileDocuments } from "../api/hooks";
import {
  DOCUMENT_ACCEPT,
  DOCUMENT_TYPES,
  DOCUMENT_UPLOAD_HINT,
  MAX_DOCUMENT_BYTES,
  REQUIRED_DOCUMENT_TYPES,
  guessDocumentType,
  missingRequiredTypes,
  sortDocumentsByType,
} from "../documents";
import { formatBytes, formatDate } from "../format";
import { DOCUMENT_TYPE_LABELS } from "../status";
import { ConfirmDialog } from "./ConfirmDialog";
import { DocumentChecklist } from "./DocumentChecklist";
import { Field } from "./Field";
import { Icon } from "./Icon";
import { Notice } from "./Notice";

interface ProfileDocumentLibraryProps {
  selectable?: boolean;
  selectedIds?: number[];
  onSelectionChange?: (ids: number[]) => void;
}

export function ProfileDocumentLibrary({
  selectable = false,
  selectedIds,
  onSelectionChange,
}: ProfileDocumentLibraryProps) {
  const queryClient = useQueryClient();
  const documentsQuery = useProfileDocuments();
  const [docType, setDocType] = useState<DocumentType>("PASSPORT");
  const [dragging, setDragging] = useState(false);
  const [problem, setProblem] = useState<ApiProblem | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [deletingId, setDeletingId] = useState<number | null>(null);
  const [pendingDeleteId, setPendingDeleteId] = useState<number | null>(null);
  const selection = selectedIds ?? [];

  const refresh = async (types: DocumentType[] = []) => {
    await queryClient.invalidateQueries({ queryKey: ["profile-documents"] });
    // Изменение набора обязательных документов сбрасывает проверку (ADR 0024): статус в
    // профиле и карточке специалиста приходит из /me, поэтому его тоже надо обновить.
    if (types.some((type) => REQUIRED_DOCUMENT_TYPES.includes(type))) {
      await queryClient.invalidateQueries({ queryKey: ["me"] });
    }
  };

  const upload = useMutation({
    mutationFn: ({ files, type }: { files: File[]; type: DocumentType }) =>
      Promise.all(files.map((file) => uploadMyDocument(file, guessDocumentType(file.name, type)))),
    onSuccess: async (uploaded) => {
      setProblem(null);
      setNotice(
        uploaded.length === 1
          ? "Документ добавлен в профиль."
          : `Добавлено файлов: ${uploaded.length}.`,
      );
      if (selectable) {
        onSelectionChange?.([
          ...new Set([...selection, ...uploaded.map((document) => document.id)]),
        ]);
      }
      await refresh(uploaded.map((document) => document.docType));
    },
    onError: async (error) => {
      setNotice(null);
      setProblem(await readProblem(error));
    },
  });

  const remove = useMutation({
    mutationFn: (document: DocumentDto) => deleteMyDocument(document.id),
    onSuccess: async (_result, document) => {
      setProblem(null);
      setNotice("Документ удалён из профиля.");
      if (selectable) {
        onSelectionChange?.(selection.filter((value) => value !== document.id));
      }
      setDeletingId(null);
      await refresh([document.docType]);
    },
    onError: async (error) => {
      setDeletingId(null);
      setNotice(null);
      setProblem(await readProblem(error));
    },
  });

  const startUpload = (files: File[]) => {
    const tooLarge = files.find((file) => file.size > MAX_DOCUMENT_BYTES);
    if (tooLarge) {
      setNotice(null);
      setProblem({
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
    setNotice(null);
    setProblem(null);
    upload.mutate({ files, type: docType });
  };

  const toggle = (id: number) => {
    if (!selectable) {
      return;
    }
    onSelectionChange?.(
      selection.includes(id) ? selection.filter((value) => value !== id) : [...selection, id],
    );
  };

  const documents = documentsQuery.data ?? [];
  const sortedDocuments = sortDocumentsByType(documents);
  const missing = missingRequiredTypes(documents);

  const fileMeta = (document: DocumentDto) => (
    <>
      {document.fileName} · {formatBytes(document.sizeBytes)} · {formatDate(document.uploadedAt)}
    </>
  );

  const statusNotice =
    missing.length > 0 ? (
      <Notice variant="warn" title="Не хватает документов">
        <p>{missing.map((type) => DOCUMENT_TYPE_LABELS[type]).join(", ")}</p>
      </Notice>
    ) : (
      <Notice variant="ok" title="Комплект готов">
        <p>Все обязательные документы выбраны.</p>
      </Notice>
    );

  const list =
    documents.length === 0 ? (
      <div className="empty" style={{ padding: "var(--space-6) var(--space-4)" }}>
        <span className="empty__icon" aria-hidden="true">
          <Icon name="file" size="lg" />
        </span>
        <div className="empty__title">В профиле пока нет документов</div>
        <p className="empty__text">
          Загрузите паспорт, справку о доходах и подтверждение занятости — они сохранятся в профиле
          и пригодятся в следующих заявках.
        </p>
      </div>
    ) : selectable ? (
      <DocumentChecklist
        documents={documents}
        selectedIds={selection}
        onToggle={toggle}
        idPrefix="profile-picker"
      />
    ) : (
      <div className="doc-list">
        {sortedDocuments.map((document) => (
          <div className="doc-item" key={document.id}>
            <span className="doc-item__icon" aria-hidden="true">
              <Icon name="file" />
            </span>
            <span className="grow">
              <span className="doc-item__name">
                {DOCUMENT_TYPE_LABELS[document.docType] ?? document.docType}
              </span>
              <span className="doc-item__meta">{fileMeta(document)}</span>
            </span>
            <span className="doc-item__actions">
              <button
                type="button"
                className="btn btn--ghost btn--sm"
                disabled={deletingId === document.id}
                onClick={() => setPendingDeleteId(document.id)}
              >
                <Icon name="trash" size="sm" />
                {deletingId === document.id ? "Удаляем…" : "Удалить"}
              </button>
            </span>
          </div>
        ))}
      </div>
    );

  return (
    <div className="stack stack--loose">
      {problem ? (
        <Notice variant="danger" title={problem.title}>
          {problem.detail ? <p>{problem.detail}</p> : null}
        </Notice>
      ) : null}
      {notice ? (
        <Notice variant="ok">
          <p>{notice}</p>
        </Notice>
      ) : null}

      {documentsQuery.isPending ? (
        <p className="meta">Загружаем документы профиля…</p>
      ) : documentsQuery.error ? (
        <Notice variant="warn">
          Не удалось загрузить документы профиля.{" "}
          <button type="button" className="link-btn" onClick={() => void documentsQuery.refetch()}>
            Повторить
          </button>
        </Notice>
      ) : (
        <>
          {selectable ? (
            <div>
              <div className="section-label">Документы в профиле</div>
              {list}
              {documents.length === 0 ? statusNotice : null}
            </div>
          ) : (
            <>
              {statusNotice}
              {list}
            </>
          )}

          <div>
            <div className="section-label">Добавить документ</div>
            <div className="stack stack--tight">
              <Field id="profileDocumentType" label="Тип документа">
                <select
                  id="profileDocumentType"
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
                className={`dropzone${dragging ? " is-over" : ""}`}
                htmlFor="profileDocumentFile"
                onDragOver={(event) => {
                  event.preventDefault();
                  setDragging(true);
                }}
                onDragLeave={() => setDragging(false)}
                onDrop={(event) => {
                  event.preventDefault();
                  setDragging(false);
                  startUpload(Array.from(event.dataTransfer.files ?? []));
                }}
              >
                <Icon name="upload" size="lg" />
                <span className="dropzone__title">
                  {upload.isPending
                    ? "Загружаем файлы…"
                    : "Перетащите файл или нажмите, чтобы выбрать"}
                </span>
                <span className="dropzone__hint">{DOCUMENT_UPLOAD_HINT}</span>
                <input
                  id="profileDocumentFile"
                  type="file"
                  accept={DOCUMENT_ACCEPT}
                  disabled={upload.isPending}
                  multiple
                  onChange={(event) => {
                    startUpload(Array.from(event.target.files ?? []));
                    event.target.value = "";
                  }}
                />
              </label>
            </div>
          </div>
        </>
      )}

      <ConfirmDialog
        open={pendingDeleteId !== null}
        title="Удалить документ из профиля?"
        text="Он останется в уже поданных заявках, но станет недоступен для выбора в новых."
        confirmLabel="Удалить"
        danger
        onCancel={() => setPendingDeleteId(null)}
        onConfirm={() => {
          if (pendingDeleteId !== null) {
            const document = documents.find((item) => item.id === pendingDeleteId);
            if (document) {
              setDeletingId(document.id);
              remove.mutate(document);
            }
            setPendingDeleteId(null);
          }
        }}
      />
    </div>
  );
}
