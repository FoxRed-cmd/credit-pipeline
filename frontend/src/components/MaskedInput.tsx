import { useEffect, useRef } from "react";
import { caretForDigits } from "../input-masks";

interface MaskedInputProps {
  id: string;
  value: string;
  format: (value: string) => string;
  onChange: (value: string) => void;
  onBlur: () => void;
  type?: string;
  inputMode?: "text" | "tel" | "numeric";
  autoComplete?: string;
  placeholder?: string;
  invalid?: boolean;
  disabled?: boolean;
}

/** Маска телефона и паспорта с сохранением позиции каретки. */
export function MaskedInput({
  id,
  value,
  format,
  onChange,
  onBlur,
  type = "text",
  inputMode,
  autoComplete,
  placeholder,
  invalid,
  disabled,
}: MaskedInputProps) {
  const inputRef = useRef<HTMLInputElement>(null);
  const pendingDigits = useRef<number | null>(null);

  useEffect(() => {
    const input = inputRef.current;
    if (pendingDigits.current === null || !input) {
      return;
    }
    const position = caretForDigits(input.value, pendingDigits.current);
    input.setSelectionRange(position, position);
    pendingDigits.current = null;
  }, [value]);

  return (
    <input
      ref={inputRef}
      id={id}
      className="input"
      type={type}
      inputMode={inputMode}
      autoComplete={autoComplete}
      placeholder={placeholder}
      aria-invalid={invalid}
      disabled={disabled}
      value={value}
      onBlur={onBlur}
      onChange={(event) => {
        const caret = event.target.selectionStart ?? 0;
        pendingDigits.current = event.target.value.slice(0, caret).replace(/\D/g, "").length;
        onChange(format(event.target.value));
      }}
    />
  );
}
