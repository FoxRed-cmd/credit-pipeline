import { createContext } from "react";
import { useDetailCrumb, type SetDetailCrumb } from "./useDetailCrumb";

export type SetClientCrumb = SetDetailCrumb;

export const ClientCrumbContext = createContext<SetClientCrumb | null>(null);

/**
 * Уточняет правую часть хлебных крошек клиента, когда заголовок знает только
 * страница (например, номер открытой заявки).
 */
export function useClientCrumb(label: string | undefined) {
  useDetailCrumb(ClientCrumbContext, label);
}
