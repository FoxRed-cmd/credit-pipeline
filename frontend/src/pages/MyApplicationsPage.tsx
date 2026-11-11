import { Link } from "react-router-dom";
import { useMe } from "../api/hooks";
import { useProblem } from "../api/useProblem";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { EmptyState, PageHeader } from "../components/PageChrome";
import { ProfileRequiredNotice } from "../components/ProfileRequiredNotice";

export function MyApplicationsPage() {
  const { data: me, isPending, error, refetch } = useMe();
  const problem = useProblem(error);

  if (isPending) {
    return <LoadingBlock label="Загружаем заявки…" />;
  }

  if (error) {
    return problem ? (
      <ErrorPanel problem={problem} onRetry={() => void refetch()} />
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
        description="Здесь появятся черновики, заявки на рассмотрении и выданные кредиты."
        actions={
          <Link className="btn btn-primary" to="/my/applications/new">
            Новая заявка
          </Link>
        }
      />
      <EmptyState
        title="Ваши заявки"
        description="Здесь появятся черновики, заявки на рассмотрении и выданные кредиты."
        action={
          <Link className="btn btn-primary" to="/my/applications/new">
            Создать заявку
          </Link>
        }
      />
    </>
  );
}
