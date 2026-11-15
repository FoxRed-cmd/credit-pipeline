import { createContext } from "react";
import { useDetailCrumb, type SetDetailCrumb } from "./useDetailCrumb";

export type SetOfficerCrumb = SetDetailCrumb;

export const OfficerCrumbContext = createContext<SetOfficerCrumb | null>(null);

/**
 * Уточняет правую часть хлебных крошек специалиста, когда заголовок знает только
 * страница (например, номер открытой заявки).
 */
export function useOfficerCrumb(label: string | undefined) {
  useDetailCrumb(OfficerCrumbContext, label);
}
