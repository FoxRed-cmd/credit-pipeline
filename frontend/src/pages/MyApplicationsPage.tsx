import type { ReactNode } from "react";
import { Link } from "react-router-dom";
import type { ApplicationListItemDto, ApplicationStatus } from "../api/generated";
import { useApplications, useMe } from "../api/hooks";
import { useProblem } from "../api/useProblem";
import { MAX_AMOUNT } from "../applicationLimits";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { EmptyState, PageHeader } from "../components/PageChrome";
import { ProfileRequiredNotice } from "../components/ProfileRequiredNotice";
import { StatusBadge } from "../components/StatusBadge";
import {
  formatDate,
  formatMoney,
  formatMoneyCompact,
  formatPlural,
  formatRelativeTime,
} from "../format";

/** Статусы, при которых заявка ещё в работе: как в прототипе, включая одобренные и подписанные. */
const ACTIVE_STATUSES: ReadonlySet<ApplicationStatus> = new Set([
  "DRAFT",
  "SUBMITTED",
  "DOCUMENT_CHECK",
  "NEEDS_DOCUMENTS",
  "SCORING",
  "UNDER_REVIEW",
  "APPROVED",
  "CONTRACT_SIGNED",
]);

const APPLICATION_PLURAL = ["заявка", "заявки", "заявок"] as const;

/** Подпись действия в строке: повторяет прототип, детали решает карточка заявки. */
function actionLabel(application: ApplicationListItemDto): string {
  switch (application.status) {
    case "DRAFT":
      return application.hasBorrowerProfile ? "Отправить заявку" : "Заполнить анкету";
    case "APPROVED":
      return "Подписать договор";
    case "NEEDS_DOCUMENTS":
      return "Загрузить документы";
    default:
      return "Открыть";
  }
}

function PlusIcon() {
  return (
    <svg className="od-icon od-icon--sm" viewBox="0 0 24 24" aria-hidden="true" focusable="false">
      <path d="M12 5v14M5 12h14" />
    </svg>
  );
}

function ArrowRightIcon() {
  return (
    <svg className="od-icon od-icon--sm" viewBox="0 0 24 24" aria-hidden="true" focusable="false">
      <path d="M5 12h14" />
      <path d="m12 5 7 7-7 7" />
    </svg>
  );
}

function FileIcon() {
  return (
    <svg className="od-icon od-icon--lg" viewBox="0 0 24 24" aria-hidden="true" focusable="false">
      <path d="M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z" />
      <path d="M14 3v5h5" />
      <path d="M9 13h6M9 17h4" />
    </svg>
  );
}

interface StatCardProps {
  label: string;
  value: ReactNode;
  compact?: boolean;
  accent?: boolean;
  hint?: string;
}

function StatCard({ label, value, compact, accent, hint }: StatCardProps) {
  return (
    <div className={`stat-card${accent ? " stat-card--accent" : ""}`}>
      <div className="stat">
        <span className="stat__label">{label}</span>
        <span className={`stat__value${compact ? " stat__value--compact" : ""}`}>{value}</span>
        {hint ? <span className="stat__delta">{hint}</span> : null}
      </div>
    </div>
  );
}

function ApplicationRow({ application }: { application: ApplicationListItemDto }) {
  const scoreLabel =
    application.score === null || application.score === undefined
      ? "скоринг не выполнен"
      : `балл ${application.score}`;
  return (
    <Link className="my-app" to={`/my/applications/${application.id}`}>
      <div>
        <div className="my-app__number">{application.number}</div>
        <div className="my-app__title">
          <span className="my-app__amount">{formatMoney(application.amount)}</span>
          {application.purpose ? (
            <span className="muted body-sm">{application.purpose}</span>
          ) : null}
        </div>
        <div className="my-app__meta">
          <span>{application.termMonths} мес.</span>
          <span>{scoreLabel}</span>
          <span>создана {formatDate(application.createdAt)}</span>
        </div>
      </div>
      <div className="my-app__side">
        <StatusBadge status={application.status} />
        <span className="my-app__date">{formatRelativeTime(application.updatedAt)}</span>
        <span className="my-app__cta">
          {actionLabel(application)}
          <ArrowRightIcon />
        </span>
      </div>
    </Link>
  );
}

export function MyApplicationsPage() {
  const { data: me, isPending: mePending, error: meError, refetch: refetchMe } = useMe();
  const applications = useApplications();
  const meProblem = useProblem(meError);
  const listProblem = useProblem(applications.error);

  if (mePending) {
    return <LoadingBlock label="Загружаем заявки…" />;
  }

  if (meError) {
    return meProblem ? (
      <ErrorPanel problem={meProblem} onRetry={() => void refetchMe()} />
    ) : (
      <LoadingBlock label="Проверяем доступ…" />
    );
  }

  if (!me?.clientProfile) {
    return (
      <>
        <PageHeader eyebrow="Мои заявки" title="Профиль не заполнен" />
        <ProfileRequiredNotice />
      </>
    );
  }

  const items = applications.data?.content ?? [];
  const totalCount = applications.data?.totalElements ?? items.length;
  const summary = items.reduce(
    (totals, application) => {
      if (ACTIVE_STATUSES.has(application.status)) {
        totals.active += 1;
      }
      if (application.status === "ISSUED") {
        totals.issued += 1;
        totals.issuedTotal += application.amount;
      }
      return totals;
    },
    { active: 0, issued: 0, issuedTotal: 0 },
  );

  return (
    <>
      <PageHeader
        title="Мои заявки"
        description="Здесь собраны все заявки на потребительский кредит и их текущее состояние."
        actions={
          <Link className="btn btn-primary" to="/my/applications/new">
            <PlusIcon />
            Новая заявка
          </Link>
        }
      />

      <div className="stat-grid mb-4">
        <StatCard label="Активные заявки" value={summary.active} />
        <StatCard label="Выдано кредитов" value={summary.issued} />
        <StatCard label="Сумма выданных" value={formatMoneyCompact(summary.issuedTotal)} compact />
        <StatCard
          label="Доступный лимит"
          value={`до ${MAX_AMOUNT / 1_000_000} млн ₽`}
          hint="по условиям продукта"
          compact
          accent
        />
      </div>

      {applications.isPending ? <LoadingBlock label="Загружаем список заявок…" /> : null}

      {applications.error && listProblem ? (
        <ErrorPanel problem={listProblem} onRetry={() => void applications.refetch()} />
      ) : null}

      {applications.data ? (
        <section className="panel panel--flush">
          <div className="panel__head">
            <div>
              <div className="panel__title">Все заявки</div>
              <div className="panel__sub">
                {totalCount} {formatPlural(totalCount, APPLICATION_PLURAL)}
              </div>
            </div>
          </div>
          {items.length > 0 ? (
            items.map((application) => (
              <ApplicationRow key={application.id} application={application} />
            ))
          ) : (
            <EmptyState
              icon={<FileIcon />}
              title="Заявок пока нет"
              description="Создайте первую заявку: укажите сумму, срок и цель, затем заполните анкету заёмщика."
              action={
                <Link className="btn btn-primary" to="/my/applications/new">
                  <PlusIcon />
                  Новая заявка
                </Link>
              }
            />
          )}
        </section>
      ) : null}
    </>
  );
}
