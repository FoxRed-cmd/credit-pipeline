import { createContext, useContext } from "react";

export type ConnectionState = "online" | "reconnecting";

export interface NotificationsContextValue {
  connectionState: ConnectionState;
  /** Подписка на смену статуса открытой карточки; возвращает функцию отписки. */
  subscribeToApplication: (applicationId: number, listener: () => void) => () => void;
}

export const NotificationsContext = createContext<NotificationsContextValue | null>(null);

export function useNotificationsRealtime(): NotificationsContextValue {
  const context = useContext(NotificationsContext);
  if (!context) {
    throw new Error("useNotificationsRealtime должен вызываться внутри NotificationsProvider");
  }
  return context;
}
