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

export function OfficerApplicationsPage() {
  return (
    <PlaceholderPage
      eyebrow="Рабочее место специалиста"
      title="Реестр заявок"
      description="Очередь исключений и полный реестр заявок."
    />
  );
}

export function DashboardPage() {
  return (
    <PlaceholderPage
      eyebrow="Аналитика"
      title="Дашборд"
      description="KPI, доля STP и графики по статусам и решениям."
    />
  );
}

export function NotificationsPage() {
  return (
    <PlaceholderPage
      eyebrow="Уведомления"
      title="Уведомления"
      description="Статусы заявок, запросы документов и готовые договоры."
    />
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
