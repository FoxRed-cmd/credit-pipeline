import { useContext, useEffect, type Context } from "react";

export type SetDetailCrumb = (label: string | undefined) => void;

/**
 * Уточняет правую часть хлебных крошек, когда заголовок знает только страница
 * (например, номер открытой заявки). Контекст свой у каждой роли.
 */
export function useDetailCrumb(context: Context<SetDetailCrumb | null>, label: string | undefined) {
  const setLabel = useContext(context);
  useEffect(() => {
    if (!setLabel) {
      return;
    }
    setLabel(label);
    return () => setLabel(undefined);
  }, [label, setLabel]);
}
