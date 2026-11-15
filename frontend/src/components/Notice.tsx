import type { ReactNode } from "react";
import { Icon, type IconName } from "./Icon";

type NoticeVariant = "plain" | "warn" | "ok" | "danger" | "info";

interface NoticeProps {
  variant?: NoticeVariant;
  title?: string;
  children?: ReactNode;
}

const ICONS: Record<NoticeVariant, IconName> = {
  plain: "info",
  warn: "alert",
  ok: "check-circle",
  danger: "alert",
  info: "info",
};

/** Блок-уведомление дизайн-системы: иконка, заголовок и пояснение. */
export function Notice({ variant = "plain", title, children }: NoticeProps) {
  return (
    <div className={`notice${variant === "plain" ? "" : ` notice--${variant}`}`}>
      <span aria-hidden="true">
        <Icon name={ICONS[variant]} size={variant === "plain" ? "sm" : undefined} />
      </span>
      <div>
        {title ? <div className="notice__title">{title}</div> : null}
        {children}
      </div>
    </div>
  );
}
