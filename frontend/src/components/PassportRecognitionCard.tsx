import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { recognizePassport, uploadMyDocument } from "../api/client";
import { readProblem, type ApiProblem } from "../api/errors";
import type { DocumentDto, PassportRecognitionDto } from "../api/generated";
import { useProfileDocuments } from "../api/hooks";
import { PASSPORT_OCR_ACCEPT, PASSPORT_OCR_HINT, tooLargeDocumentProblem } from "../documents";
import { formatBytes, formatDate } from "../format";
import { Icon } from "./Icon";
import { Notice } from "./Notice";

interface PassportRecognitionCardProps {
  /** После замка профиля (ADR 0022) распознавание недоступно: скан остаётся в библиотеке. */
  locked: boolean;
  /** Есть ли в форме заполненные поля, которые распознавание может перетереть. */
  hasFilledFields: boolean;
  replaceFilled: boolean;
  onReplaceFilledChange: (value: boolean) => void;
  onRecognized: (recognized: PassportRecognitionDto) => void;
}

interface RecognitionProblem {
  title: string;
  detail: string;
}

/** Ошибки распознавания сводятся к одному действию клиента: заполнить поля вручную. */
function describeProblem(problem: ApiProblem): RecognitionProblem {
  if (problem.type === "/errors/profile-locked") {
    return {
      title: "Профиль заблокирован",
      detail:
        "Распознавание недоступно: ФИО, дату рождения и паспорт проверил сотрудник банка. Скан остаётся в документах профиля.",
    };
  }
  if (problem.status === 422 || problem.type === "/errors/passport-not-recognized") {
    return {
      title: "Не удалось распознать, заполните поля вручную",
      detail:
        "Скан сохранён в документах профиля. Попробуйте более чёткое фото или введите данные сами.",
    };
  }
  if (problem.status === 415) {
    return {
      title: "Не удалось распознать, заполните поля вручную",
      detail: "Распознать можно только скан в JPEG или PNG. Скан сохранён в документах профиля.",
    };
  }
  if (problem.status >= 400) {
    return {
      title: "Не удалось распознать, заполните поля вручную",
      detail:
        problem.detail ??
        "Скан остался в документах профиля — попробуйте другое фото или введите данные сами.",
    };
  }
  return {
    title: problem.title || "Не удалось распознать, заполните поля вручную",
    detail: problem.detail ?? "Заполните поля вручную — скан остался в документах профиля.",
  };
}

/**
 * Карточка «Паспорт»: скан уходит в личную библиотеку как `PASSPORT`, а «Распознать»
 * читает его на бэкенде. Разбор результата и отметки полей — в форме профиля.
 */
export function PassportRecognitionCard({
  locked,
  hasFilledFields,
  replaceFilled,
  onReplaceFilledChange,
  onRecognized,
}: PassportRecognitionCardProps) {
  const queryClient = useQueryClient();
  const documentsQuery = useProfileDocuments();
  const [dragging, setDragging] = useState(false);
  const [problem, setProblem] = useState<ApiProblem | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const refresh = async () => {
    await queryClient.invalidateQueries({ queryKey: ["profile-documents"] });
    // Новый PASSPORT — изменение набора: проверка документов сбрасывается (ADR 0024),
    // а её статус профиль берёт из /me.
    await queryClient.invalidateQueries({ queryKey: ["me"] });
  };

  const upload = useMutation({
    mutationFn: (file: File) => uploadMyDocument(file, "PASSPORT"),
    onSuccess: async (document) => {
      setProblem(null);
      setNotice(`Скан «${document.fileName}» добавлен в документы профиля. Нажмите «Распознать».`);
      await refresh();
    },
    onError: async (error) => {
      setNotice(null);
      setProblem(await readProblem(error));
    },
  });

  const recognize = useMutation({
    mutationFn: (document: DocumentDto) => recognizePassport(document.id),
    onSuccess: (recognized, document) => {
      setProblem(null);
      setNotice(`Данные со скана «${document.fileName}» подставлены в поля профиля.`);
      onRecognized(recognized);
    },
    onError: async (error) => {
      setNotice(null);
      const parsed = await readProblem(error);
      if (parsed.type === "/errors/profile-locked") {
        // Замок могли поставить, пока страница была открыта: перечитываем /me.
        void queryClient.invalidateQueries({ queryKey: ["me"] });
      }
      setProblem(parsed);
    },
  });

  const startUpload = (files: File[]) => {
    const file = files[0];
    if (!file) {
      return;
    }
    const tooLarge = tooLargeDocumentProblem(file);
    if (tooLarge) {
      setNotice(null);
      setProblem(tooLarge);
      return;
    }
    setNotice(null);
    setProblem(null);
    upload.mutate(file);
  };

  const passports = (documentsQuery.data ?? [])
    .filter((document) => document.docType === "PASSPORT")
    .sort(
      (left, right) => new Date(right.uploadedAt).getTime() - new Date(left.uploadedAt).getTime(),
    );

  const problemNotes = problem ? describeProblem(problem) : null;

  return (
    <section className="panel">
      <div className="panel__head">
        <div>
          <div className="panel__title">Паспорт</div>
          <div className="panel__sub">
            Загрузите скан — распознанные данные подставятся в поля профиля
          </div>
        </div>
      </div>
      <div className="panel__body">
        {locked ? (
          <Notice variant="warn" title="Распознавание недоступно">
            <p>
              Профиль заблокирован: ФИО, дату рождения и паспорт проверил сотрудник банка. Скан
              паспорта остаётся в документах профиля, а новые файлы можно загрузить в библиотеку
              ниже. Изменение личных данных — через банк.
            </p>
          </Notice>
        ) : (
          <div className="stack stack--loose">
            {problemNotes ? (
              <Notice
                variant={problem?.type === "/errors/profile-locked" ? "warn" : "danger"}
                title={problemNotes.title}
              >
                <p>{problemNotes.detail}</p>
              </Notice>
            ) : null}
            {notice ? (
              <Notice variant="ok">
                <p>{notice}</p>
              </Notice>
            ) : null}

            <div className="stack stack--tight">
              <p className="meta">
                Скан сохранится в документах профиля и его можно приложить к заявке. Поля
                заполняются только там, где пусто; уже заполненные заменяются лишь с галочкой ниже.
              </p>
              <label
                className={`dropzone${dragging ? " is-over" : ""}`}
                htmlFor="passportScanFile"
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
                    ? "Загружаем скан…"
                    : "Перетащите фото паспорта или нажмите, чтобы выбрать"}
                </span>
                <span className="dropzone__hint">{PASSPORT_OCR_HINT}</span>
                <input
                  id="passportScanFile"
                  type="file"
                  accept={PASSPORT_OCR_ACCEPT}
                  disabled={upload.isPending}
                  onChange={(event) => {
                    startUpload(Array.from(event.target.files ?? []));
                    event.target.value = "";
                  }}
                />
              </label>
            </div>

            {documentsQuery.isPending ? (
              <p className="meta">Загружаем документы профиля…</p>
            ) : passports.length > 0 ? (
              <div>
                <div className="section-label">Сканы паспорта</div>
                <div className="doc-list">
                  {passports.map((document) => (
                    <div className="doc-item" key={document.id}>
                      <span className="doc-item__icon" aria-hidden="true">
                        <Icon name="file" />
                      </span>
                      <span className="grow">
                        <span className="doc-item__name">{document.fileName}</span>
                        <span className="doc-item__meta">
                          {formatBytes(document.sizeBytes)} · {formatDate(document.uploadedAt)}
                        </span>
                      </span>
                      <span className="doc-item__actions">
                        <button
                          type="button"
                          className="btn btn--secondary btn--sm"
                          disabled={recognize.isPending}
                          onClick={() => recognize.mutate(document)}
                        >
                          {recognize.isPending && recognize.variables?.id === document.id
                            ? "Распознаём…"
                            : "Распознать"}
                        </button>
                      </span>
                    </div>
                  ))}
                </div>
              </div>
            ) : (
              <p className="meta">Сканов паспорта пока нет — загрузите фото страницы с ФИО.</p>
            )}

            {hasFilledFields ? (
              <label className="check">
                <input
                  type="checkbox"
                  checked={replaceFilled}
                  onChange={(event) => onReplaceFilledChange(event.target.checked)}
                />
                <span>
                  Заменить заполненные поля
                  <span className="meta">
                    {" "}
                    — без галочки распознанные данные подставляются только в пустые поля.
                  </span>
                </span>
              </label>
            ) : null}
          </div>
        )}
      </div>
    </section>
  );
}
