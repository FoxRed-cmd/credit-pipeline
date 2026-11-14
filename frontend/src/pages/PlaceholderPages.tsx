import { EmptyState, PageHeader } from "../components/PageChrome";

interface PlaceholderPageProps {
  eyebrow: string;
  title: string;
  description: string;
}

export function PlaceholderPage({ eyebrow, title, description }: PlaceholderPageProps) {
  return (
    <>
      <PageHeader eyebrow={eyebrow} title={title} description={description} />
      <EmptyState
        title="Раздел готовится"
        description="Экран появится в следующей задаче. Навигация и проверка роли уже работают."
      />
    </>
  );
}

export function AdminUsersPage() {
  return (
    <PlaceholderPage
      eyebrow="Администрирование"
      title="Пользователи"
      description="Список пользователей, роли и блокировка в Keycloak."
    />
  );
}

export function AdminAuditPage() {
  return (
    <PlaceholderPage
      eyebrow="Администрирование"
      title="Журнал аудита"
      description="Кто, что и когда сделал в системе."
    />
  );
}

export function AdminDeliveriesPage() {
  return (
    <PlaceholderPage
      eyebrow="Администрирование"
      title="Доставки писем"
      description="Outbox: статусы, попытки и повторная отправка."
    />
  );
}
