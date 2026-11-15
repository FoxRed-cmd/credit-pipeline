import { createContext, useContext, useEffect } from "react";

export type SetClientCrumb = (label: string | undefined) => void;

export const ClientCrumbContext = createContext<SetClientCrumb | null>(null);

/**
 * Уточняет правую часть хлебных крошек клиента, когда заголовок знает только
 * страница (например, номер открытой заявки).
 */
export function useClientCrumb(label: string | undefined) {
  const setLabel = useContext(ClientCrumbContext);
  useEffect(() => {
    if (!setLabel) {
      return;
    }
    setLabel(label);
    return () => setLabel(undefined);
  }, [label, setLabel]);
}
