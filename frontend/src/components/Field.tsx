import type { ReactNode } from "react";

interface FieldProps {
  id?: string;
  label: string;
  required?: boolean;
  hint?: string;
  error?: string;
  className?: string;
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
      </label>
      {children}
      {hint ? <div className="field__hint">{hint}</div> : null}
      <div className="field__error">{error}</div>
    </div>
  );
}

interface ReadOnlyFieldProps {
  label: string;
  value?: string | null;
  className?: string;
}

/**
 * Подтверждённое значение вместо поля ввода: показывает данные текстом, чтобы
 * заблокированный профиль не выглядел как сломанная форма.
 */
export function ReadOnlyField({ label, value, className }: ReadOnlyFieldProps) {
  return (
    <div className={`field${className ? ` ${className}` : ""}`}>
      <div className="field__label">{label}</div>
      <div className="field__value">{value?.trim() ? value : "—"}</div>
    </div>
  );
}
