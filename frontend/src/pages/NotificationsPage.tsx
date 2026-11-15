import { useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Alert, Badge, Button, ListGroup } from "react-bootstrap";
import { Link, useNavigate } from "react-router-dom";
import { markNotificationRead } from "../api/client";
import { readProblem, type ApiProblem } from "../api/errors";
import type { NotificationDto, NotificationType } from "../api/generated";
import { useNotifications } from "../api/hooks";
import { currentRole } from "../auth/keycloak";
import { EmptyState, PageHeader } from "../components/PageChrome";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { Icon } from "../components/Icon";
import { Notice } from "../components/Notice";
import { formatDateTime, formatPlural } from "../format";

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

function sortNotifications(notifications: NotificationDto[]): NotificationDto[] {
  return [...notifications].sort((left, right) => {
    const unreadOrder = Number(right.readAt == null) - Number(left.readAt == null);
    return unreadOrder !== 0
      ? unreadOrder
      : new Date(right.createdAt).getTime() - new Date(left.createdAt).getTime();
  });
}

/**
 * Непрочитанные сверху, остальные — по времени. Обновление приходит по WebSocket,
 * но список всегда перечитывается через REST: сокет только сообщает «перечитай».
 *
 * Клиентская версия оформлена по прототипу; рабочее место сотрудника и
 * администратора остаётся в прежнем виде.
 */
export function NotificationsPage() {
  const { data, isPending, error, refetch } = useNotifications();
  const queryClient = useQueryClient();
  const [marking, setMarking] = useState<number | "all" | null>(null);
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

  const notifications = sortNotifications(data.content);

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

  if (currentRole() !== "CLIENT") {
    return (
      <StaffNotificationsView
        notifications={notifications}
        marking={typeof marking === "number" ? marking : null}
        actionProblem={actionProblem}
        onDismissProblem={() => setActionProblem(null)}
        onMarkRead={(id) => void handleMarkRead(id)}
      />
    );
  }

  return (
    <ClientNotificationsView
      notifications={notifications}
      marking={marking}
      actionProblem={actionProblem}
      onMarkRead={handleMarkRead}
      onMarkAll={async () => {
        const unreadItems = notifications.filter((item) => item.readAt == null);
        if (unreadItems.length === 0) {
          return;
        }
        setMarking("all");
        setActionProblem(null);
        try {
          await Promise.all(unreadItems.map((item) => markNotificationRead(item.id)));
          await queryClient.invalidateQueries({ queryKey: ["notifications"] });
        } catch (mutationError) {
          setActionProblem(await readProblem(mutationError));
        } finally {
          setMarking(null);
        }
      }}
    />
  );
}

interface StaffNotificationsProps {
  notifications: NotificationDto[];
  marking: number | null;
  actionProblem: ApiProblem | null;
  onDismissProblem: () => void;
  onMarkRead: (id: number) => void;
}

/** Прежний экран уведомлений сотрудника и администратора. */
function StaffNotificationsView({
  notifications,
  marking,
  actionProblem,
  onDismissProblem,
  onMarkRead,
}: StaffNotificationsProps) {
  return (
    <>
      <PageHeader
        eyebrow="Уведомления"
        title="Уведомления"
        description="Статусы заявок, запросы документов и решения. Непрочитанные — сверху."
      />
      {actionProblem ? (
        <Alert variant="danger" dismissible onClose={onDismissProblem}>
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
                      onClick={() => onMarkRead(notification.id)}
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

interface ClientNotificationsProps {
  notifications: NotificationDto[];
  marking: number | "all" | null;
  actionProblem: ApiProblem | null;
  onMarkRead: (id: number) => Promise<void>;
  onMarkAll: () => Promise<void>;
}

/** Клиентская версия по прототипу: сплошной список и отметка всех сразу. */
function ClientNotificationsView({
  notifications,
  marking,
  actionProblem,
  onMarkRead,
  onMarkAll,
}: ClientNotificationsProps) {
  const navigate = useNavigate();
  const unread = notifications.filter((item) => item.readAt == null).length;

  const handleOpen = async (notification: NotificationDto) => {
    if (notification.readAt == null) {
      await onMarkRead(notification.id);
    }
    const link = applicationLink(notification);
    if (link) {
      navigate(link);
    }
  };

  return (
    <>
      <PageHeader
        title="Уведомления"
        description={
          unread
            ? `Непрочитанных: ${unread}. Новые уведомления показываются первыми.`
            : "Все уведомления прочитаны."
        }
        actions={
          <button
            type="button"
            className="btn btn--secondary"
            onClick={() => void onMarkAll()}
            disabled={unread === 0 || marking === "all"}
          >
            {marking === "all" ? "Отмечаем…" : "Отметить все прочитанными"}
          </button>
        }
      />

      {actionProblem ? (
        <div className="mb-4">
          <Notice variant="danger" title={actionProblem.title}>
            {actionProblem.detail ? <p>{actionProblem.detail}</p> : null}
          </Notice>
        </div>
      ) : null}

      {notifications.length === 0 ? (
        <EmptyState
          icon={<Icon name="bell" size="lg" />}
          title="Уведомлений нет"
          description="Здесь появятся уведомления о смене статусов заявок, решениях и запросах документов."
        />
      ) : (
        <div className="panel panel--flush">
          <div className="panel__head">
            <div className="panel__title">Все уведомления</div>
            <span className="meta">
              {notifications.length}{" "}
              {formatPlural(notifications.length, ["уведомление", "уведомления", "уведомлений"])}
            </span>
          </div>
          <div className="notif-list">
            {notifications.map((notification) => (
              <button
                type="button"
                key={notification.id}
                className={`notif ${notification.readAt == null ? "is-unread" : "is-read"}`}
                onClick={() => void handleOpen(notification)}
                disabled={marking === notification.id}
              >
                <span className="notif__dot" aria-hidden="true" />
                <span className="grow">
                  <span className="notif__title">{notification.subject}</span>
                  <span className="notif__text">{notification.body}</span>
                  <span className="notif__time">{formatDateTime(notification.createdAt)}</span>
                </span>
                <span className="notif__side">
                  <span className="tag">{TYPE_LABELS[notification.type]}</span>
                  {notification.readAt == null ? <span className="tag">новое</span> : null}
                </span>
              </button>
            ))}
          </div>
        </div>
      )}
    </>
  );
}
