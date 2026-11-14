import { useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Alert, Badge, Button, ListGroup } from "react-bootstrap";
import { Link } from "react-router-dom";
import { markNotificationRead } from "../api/client";
import { readProblem, type ApiProblem } from "../api/errors";
import type { NotificationDto, NotificationType } from "../api/generated";
import { useNotifications } from "../api/hooks";
import { currentRole } from "../auth/keycloak";
import { EmptyState, PageHeader } from "../components/PageChrome";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { formatDateTime } from "../format";

const TYPE_LABELS: Record<NotificationType, string> = {
  STATUS_CHANGED: "Статус",
  DOCUMENTS_REQUESTED: "Документы",
  DECISION_MADE: "Решение",
  CONTRACT_READY: "Договор",
};

function applicationLink(notification: NotificationDto): string | null {
  if (!notification.applicationId) {
    return null;
  }
  return currentRole() === "CLIENT"
    ? `/my/applications/${notification.applicationId}`
    : "/officer/applications";
}

/**
 * Непрочитанные сверху, остальные — по времени. Обновление приходит по WebSocket,
 * но список всегда перечитывается через REST: сокет только сообщает «перечитай».
 */
export function NotificationsPage() {
  const { data, isPending, error, refetch } = useNotifications();
  const queryClient = useQueryClient();
  const [marking, setMarking] = useState<number | null>(null);
  const [actionProblem, setActionProblem] = useState<ApiProblem | null>(null);

  if (isPending) {
    return <LoadingBlock label="Загружаем уведомления…" />;
  }

  if (error || !data) {
    const problem = actionProblem ?? {
      type: "about:blank",
      title: "Не удалось загрузить уведомления",
      status: 0,
    };
    return <ErrorPanel problem={problem} onRetry={() => void refetch()} />;
  }

  const notifications = [...data.content].sort((left, right) => {
    const unreadOrder = Number(right.readAt == null) - Number(left.readAt == null);
    return unreadOrder !== 0
      ? unreadOrder
      : new Date(right.createdAt).getTime() - new Date(left.createdAt).getTime();
  });

  const handleMarkRead = async (id: number) => {
    setMarking(id);
    setActionProblem(null);
    try {
      await markNotificationRead(id);
      await queryClient.invalidateQueries({ queryKey: ["notifications"] });
    } catch (mutationError) {
      setActionProblem(await readProblem(mutationError));
    } finally {
      setMarking(null);
    }
  };

  return (
    <>
      <PageHeader
        eyebrow="Уведомления"
        title="Уведомления"
        description="Статусы заявок, запросы документов и решения. Непрочитанные — сверху."
      />
      {actionProblem ? (
        <Alert variant="danger" dismissible onClose={() => setActionProblem(null)}>
          {actionProblem.title}
          {actionProblem.detail ? ` — ${actionProblem.detail}` : ""}
        </Alert>
      ) : null}
      {notifications.length === 0 ? (
        <EmptyState
          title="Уведомлений пока нет"
          description="Здесь появятся изменения статусов заявок и запросы документов."
        />
      ) : (
        <ListGroup className="notification-list">
          {notifications.map((notification) => {
            const link = applicationLink(notification);
            return (
              <ListGroup.Item
                key={notification.id}
                className={
                  notification.readAt == null
                    ? "notification-item notification-item--unread"
                    : "notification-item"
                }
              >
                <div className="notification-item__head">
                  <div>
                    <Badge bg="secondary" className="me-2">
                      {TYPE_LABELS[notification.type]}
                    </Badge>
                    <strong>{notification.subject}</strong>
                  </div>
                  <span className="notification-item__time">
                    {formatDateTime(notification.createdAt)}
                  </span>
                </div>
                <p className="notification-item__body">{notification.body}</p>
                <div className="notification-item__actions">
                  {link ? (
                    <Link className="btn btn-sm btn-outline-secondary" to={link}>
                      Открыть заявку
                    </Link>
                  ) : null}
                  {notification.readAt == null ? (
                    <Button
                      size="sm"
                      variant="outline-success"
                      disabled={marking === notification.id}
                      onClick={() => void handleMarkRead(notification.id)}
                    >
                      {marking === notification.id ? "Отмечаем…" : "Отметить прочитанным"}
                    </Button>
                  ) : (
                    <span className="text-muted small">Прочитано</span>
                  )}
                </div>
              </ListGroup.Item>
            );
          })}
        </ListGroup>
      )}
    </>
  );
}
