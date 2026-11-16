import { useQueryClient } from "@tanstack/react-query";
import { useEffect, useState, type ReactNode } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { readProblem, type ApiProblem } from "../api/errors";
import { useEmailConfirmation } from "../api/hooks";
import { isAuthenticated } from "../auth/keycloak";
import { LoadingBlock } from "../components/Feedback";

/**
 * Подтверждение новой почты по ссылке из письма (ADR 0023). Страница публичная: ссылка
 * открывается без входа, а после успеха новый адрес сразу приходит в {@code /me}.
 */
const CONFIRM_ERRORS: Record<string, { title: string; detail: string }> = {
  "/errors/email-change-token-expired": {
    title: "Срок ссылки истёк",
    detail:
      "Ссылка действует 24 часа. Действующий адрес не изменился — запросите новую ссылку в профиле.",
  },
  "/errors/email-change-token-used": {
    title: "Ссылка уже использована",
    detail:
      "Каждая ссылка одноразовая: скорее всего, адрес уже подтверждён, либо его заменил новый запрос. Проверьте почту в профиле.",
  },
  "/errors/email-change-token-invalid": {
    title: "Ссылка недействительна",
    detail:
      "Проверьте, что адрес из письма скопирован целиком: ссылка могла обрезаться при пересылке.",
  },
};

interface ConfirmCardProps {
  variant: "ok" | "danger";
  badge: string;
  title: string;
  children: ReactNode;
}

/** Карточка публичной страницы в дизайн-системе: бейдж состояния, заголовок и текст. */
function ConfirmCard({ variant, badge, title, children }: ConfirmCardProps) {
  return (
    <div className="auth-page">
      <div className="panel" style={{ width: "min(34rem, 100%)" }}>
        <div className="panel__body stack">
          <div className="ds-row">
            <span className={`badge badge--${variant}`}>
              <span className="badge__dot" aria-hidden="true" />
              {badge}
            </span>
          </div>
          <h1 className="title-lg" style={{ margin: 0 }}>
            {title}
          </h1>
          {children}
        </div>
      </div>
    </div>
  );
}

export function EmailConfirmPage() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get("token");
  const { data, error, isPending } = useEmailConfirmation(token);
  const [problem, setProblem] = useState<ApiProblem | null>(null);
  const queryClient = useQueryClient();
  const authenticated = isAuthenticated();
  const accountLink = authenticated ? "/profile" : "/login";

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

  // Сайдбар и профиль читают адрес из /me: после подтверждения там уже новый адрес.
  useEffect(() => {
    if (data && authenticated) {
      void queryClient.invalidateQueries({ queryKey: ["me"] });
    }
  }, [data, authenticated, queryClient]);

  if (!token) {
    return (
      <ConfirmCard variant="danger" badge="Адрес не подтверждён" title="Ссылка неполная">
        <p className="body-sm">
          В ссылке нет токена подтверждения. Откройте письмо целиком или запросите новую ссылку в
          профиле — действующий адрес при этом не меняется.
        </p>
        <div className="ds-row ds-row--wrap" style={{ marginTop: "var(--space-3)" }}>
          <Link className="btn btn--primary" to={accountLink}>
            {authenticated ? "Перейти в профиль" : "На страницу входа"}
          </Link>
        </div>
      </ConfirmCard>
    );
  }

  if (isPending) {
    return (
      <div className="state-page">
        <LoadingBlock label="Подтверждаем адрес…" />
      </div>
    );
  }

  if (problem) {
    const known = CONFIRM_ERRORS[problem.type];
    return (
      <ConfirmCard
        variant="danger"
        badge="Адрес не подтверждён"
        title={known?.title ?? problem.title}
      >
        <p className="body-sm">{known?.detail ?? problem.detail ?? "Повторите запрос позже."}</p>
        <div className="ds-row ds-row--wrap" style={{ marginTop: "var(--space-3)" }}>
          <Link className="btn btn--primary" to={accountLink}>
            {authenticated ? "Перейти в профиль" : "На страницу входа"}
          </Link>
        </div>
      </ConfirmCard>
    );
  }

  return (
    <ConfirmCard variant="ok" badge="Адрес подтверждён" title="Почта изменена">
      <div className="body">{data?.email}</div>
      <p className="body-sm">
        Теперь это ваш логин и адрес для писем банка. Прежний адрес больше не действует — на него мы
        отправили уведомление о смене.
      </p>
      <div className="ds-row ds-row--wrap" style={{ marginTop: "var(--space-3)" }}>
        <Link className="btn btn--primary" to={accountLink}>
          {authenticated ? "Перейти в профиль" : "Войти с новым адресом"}
        </Link>
      </div>
    </ConfirmCard>
  );
}
