import { Client, ReconnectionTimeMode, type StompSubscription } from "@stomp/stompjs";
import { useQueryClient } from "@tanstack/react-query";
import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { accessToken, isAuthenticated } from "../auth/keycloak";
import { NotificationsContext, type ConnectionState } from "./notificationsContext";

const MAX_RECONNECT_DELAY_MS = 30_000;
const INITIAL_RECONNECT_DELAY_MS = 1_000;

function brokerUrl(): string {
  const protocol = window.location.protocol === "https:" ? "wss:" : "ws:";
  return `${protocol}//${window.location.host}/ws`;
}

export function NotificationsProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const [connectionState, setConnectionState] = useState<ConnectionState>("reconnecting");

  const clientRef = useRef<Client | null>(null);
  const disposedRef = useRef(false);
  const connectedOnceRef = useRef(false);
  const listenersRef = useRef(new Map<number, Set<() => void>>());
  const subscriptionsRef = useRef(new Map<number, StompSubscription>());

  useEffect(() => {
    if (!isAuthenticated()) {
      return;
    }
    disposedRef.current = false;
    const client = new Client({
      brokerURL: brokerUrl(),
      // 1–30 с с удвоением после каждой неудачной попытки (спека 03 §5).
      reconnectDelay: INITIAL_RECONNECT_DELAY_MS,
      maxReconnectDelay: MAX_RECONNECT_DELAY_MS,
      reconnectTimeMode: ReconnectionTimeMode.EXPONENTIAL,
      heartbeatIncoming: 10_000,
      heartbeatOutgoing: 10_000,
      beforeConnect: async () => {
        const token = await accessToken();
        client.connectHeaders = token ? { Authorization: `Bearer ${token}` } : {};
      },
      onConnect: () => {
        setConnectionState("online");
        client.subscribe("/user/queue/notifications", () => {
          queryClient.invalidateQueries({ queryKey: ["notifications"] });
        });
        listenersRef.current.forEach((listeners, applicationId) => {
          const subscription = client.subscribe(`/topic/applications/${applicationId}`, () => {
            listeners.forEach((listener) => listener());
          });
          subscriptionsRef.current.set(applicationId, subscription);
        });
        // На переподключении данные догружаются одним REST-запросом: при первом
        // соединении карточка и список уже загружены своими запросами.
        if (connectedOnceRef.current) {
          queryClient.invalidateQueries({ queryKey: ["notifications"] });
          queryClient.invalidateQueries({ queryKey: ["application"] });
          queryClient.invalidateQueries({ queryKey: ["applications"] });
          queryClient.invalidateQueries({ queryKey: ["dashboard"] });
        } else {
          // Закрываем гонку между первым REST-запросом списка и подключением сокета.
          queryClient.invalidateQueries({ queryKey: ["notifications"] });
        }
        connectedOnceRef.current = true;
      },
      onWebSocketClose: () => {
        if (disposedRef.current) {
          return;
        }
        subscriptionsRef.current.clear();
        setConnectionState("reconnecting");
      },
      onStompError: () => {
        if (!disposedRef.current) {
          setConnectionState("reconnecting");
        }
      },
    });
    clientRef.current = client;
    client.activate();
    const applicationSubscriptions = subscriptionsRef.current;

    return () => {
      disposedRef.current = true;
      applicationSubscriptions.clear();
      clientRef.current = null;
      void client.deactivate();
    };
  }, [queryClient]);

  const subscribeToApplication = useCallback((applicationId: number, listener: () => void) => {
    const listeners = listenersRef.current.get(applicationId) ?? new Set<() => void>();
    listeners.add(listener);
    listenersRef.current.set(applicationId, listeners);

    const client = clientRef.current;
    if (client?.connected && !subscriptionsRef.current.has(applicationId)) {
      subscriptionsRef.current.set(
        applicationId,
        client.subscribe(`/topic/applications/${applicationId}`, () => {
          listeners.forEach((current) => current());
        }),
      );
    }

    return () => {
      const current = listenersRef.current.get(applicationId);
      if (!current) {
        return;
      }
      current.delete(listener);
      if (current.size === 0) {
        listenersRef.current.delete(applicationId);
        subscriptionsRef.current.get(applicationId)?.unsubscribe();
        subscriptionsRef.current.delete(applicationId);
      }
    };
  }, []);

  const value = useMemo(
    () => ({ connectionState, subscribeToApplication }),
    [connectionState, subscribeToApplication],
  );

  return <NotificationsContext.Provider value={value}>{children}</NotificationsContext.Provider>;
}
