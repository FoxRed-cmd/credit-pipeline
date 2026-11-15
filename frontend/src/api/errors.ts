import { ResponseError, type DocumentType, type ProblemDetail } from "./generated";
import type { FieldValues, Path, UseFormSetError } from "react-hook-form";

export type ApiProblem = ProblemDetail & {
  status: number;
  /** Типы обязательных документов, которых не хватило для отправки. */
  missingDocuments?: DocumentType[];
};

/** Достаёт ProblemDetail из ответа, не теряя HTTP-статус и текст причины. */
export async function readProblem(error: unknown): Promise<ApiProblem> {
  if (error instanceof ResponseError) {
    const status = error.response.status;
    try {
      const body = (await error.response.clone().json()) as Partial<ProblemDetail>;
      if (body && typeof body === "object" && "title" in body) {
        return {
          type: body.type ?? "",
          title: body.title ?? "Ошибка запроса",
          status,
          detail: body.detail,
          errors: body.errors,
          attemptsLeft: body.attemptsLeft,
          missingDocuments: (body as { missingDocuments?: DocumentType[] }).missingDocuments,
        };
      }
    } catch {
      // тело не JSON — покажем статус ниже
    }
    return {
      type: "",
      title: status === 401 ? "Сессия истекла" : "Ошибка запроса",
      status,
      detail:
        status === 401
          ? "Войдите снова, чтобы продолжить работу."
          : `Сервер вернул HTTP ${status}.`,
    };
  }

  if (error instanceof Error) {
    return { type: "", title: "Сервис недоступен", status: 0, detail: error.message };
  }

  return { type: "", title: "Неизвестная ошибка", status: 0, detail: "Повторите запрос." };
}

export function fieldErrors(problem: ApiProblem): Record<string, string> {
  return Object.fromEntries((problem.errors ?? []).map((error) => [error.field, error.message]));
}

/** Раскладывает {@code errors[]} ProblemDetail по полям формы react-hook-form. */
export function applyFieldErrors<T extends FieldValues>(
  problem: ApiProblem,
  setError: UseFormSetError<T>,
): void {
  for (const [field, message] of Object.entries(fieldErrors(problem))) {
    setError(field as Path<T>, { message });
  }
}
