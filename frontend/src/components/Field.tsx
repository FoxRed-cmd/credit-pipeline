import type { ReactNode } from "react";

interface FieldProps {
  id?: string;
  label: string;
  required?: boolean;
  hint?: string;
  error?: string;
  className?: string;
  /** Отметка рядом с подписью, например «Распознано» у подставленных полей. */
  badge?: ReactNode;
  children: ReactNode;
}

/**
 * Поле формы по правилам дизайн-системы: подпись, подсказка и сообщение
 * об ошибке живут внутри `.field`, поэтому `is-invalid` подсвечивает контроль.
 */
export function Field({
  id,
  label,
  required = false,
  hint,
  error,
  className,
  badge,
  children,
}: FieldProps) {
  return (
    <div className={`field${error ? " is-invalid" : ""}${className ? ` ${className}` : ""}`}>
      <label className="field__label" htmlFor={id}>
        {label}
        {required ? (
          <span className="field__req" aria-hidden="true">
            *
          </span>
        ) : null}
        {badge}
      </label>
      {children}
      {hint ? <div className="field__hint">{hint}</div> : null}
      <div className="field__error">{error}</div>
    </div>
  );
}
