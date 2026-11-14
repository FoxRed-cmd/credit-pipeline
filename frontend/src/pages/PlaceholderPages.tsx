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

export function AdminDeliveriesPage() {
  return (
    <PlaceholderPage
      eyebrow="Администрирование"
      title="Доставки писем"
      description="Outbox: статусы, попытки и повторная отправка."
    />
  );
}
