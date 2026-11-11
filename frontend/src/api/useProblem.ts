import { useEffect, useState } from "react";
import { readProblem, type ApiProblem } from "./errors";

/** Разбирает ошибку запроса в ProblemDetail по мере её появления. */
export function useProblem(error: unknown): ApiProblem | null {
  const [problem, setProblem] = useState<ApiProblem | null>(null);

  useEffect(() => {
    if (!error) {
      return;
    }
    let active = true;
    void readProblem(error).then((parsed) => {
      if (active) {
        setProblem(parsed);
      }
    });
    return () => {
      active = false;
    };
  }, [error]);

  return error ? problem : null;
}
