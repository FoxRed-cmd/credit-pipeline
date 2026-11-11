import { Table } from "react-bootstrap";
import { Link } from "react-router-dom";
import { useApplications, useMe } from "../api/hooks";
import { useProblem } from "../api/useProblem";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { EmptyState, PageHeader } from "../components/PageChrome";
import { ProfileRequiredNotice } from "../components/ProfileRequiredNotice";
import { StatusBadge } from "../components/StatusBadge";
import { formatDateTime, formatMoney } from "../format";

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

  return (
    <>
      <PageHeader
        eyebrow="Мои заявки"
        title="Заявки"
        description="Черновики, заявки на рассмотрении и выданные кредиты."
        actions={
          <Link className="btn btn-primary" to="/my/applications/new">
            Новая заявка
          </Link>
        }
      />

      {applications.isPending ? <LoadingBlock label="Загружаем список заявок…" /> : null}

      {applications.error && listProblem ? (
        <ErrorPanel problem={listProblem} onRetry={() => void applications.refetch()} />
      ) : null}

      {applications.data && applications.data.content.length === 0 ? (
        <EmptyState
          title="Заявок пока нет"
          description="Создайте первую заявку: укажите сумму, срок и цель, заполните анкету и отправьте её в банк."
          action={
            <Link className="btn btn-primary" to="/my/applications/new">
              Создать заявку
            </Link>
          }
        />
      ) : null}

      {applications.data && applications.data.content.length > 0 ? (
        <div className="table-responsive">
          <Table hover className="applications-table align-middle">
            <thead>
              <tr>
                <th>Номер</th>
                <th>Сумма</th>
                <th>Срок</th>
                <th>Статус</th>
                <th>Создана</th>
              </tr>
            </thead>
            <tbody>
              {applications.data.content.map((application) => (
                <tr key={application.id}>
                  <td>
                    <Link to={`/my/applications/${application.id}`}>{application.number}</Link>
                  </td>
                  <td>{formatMoney(application.amount)}</td>
                  <td>{application.termMonths} мес.</td>
                  <td>
                    <StatusBadge status={application.status} />
                  </td>
                  <td>{formatDateTime(application.createdAt)}</td>
                </tr>
              ))}
            </tbody>
          </Table>
        </div>
      ) : null}
    </>
  );
}
