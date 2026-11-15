import { forwardRef, type ChangeEvent } from "react";
import { formatAmountTyping } from "../format";

interface AmountInputProps {
  id?: string;
  name?: string;
  value: string;
  onChange: (value: string) => void;
  onBlur?: () => void;
  placeholder?: string;
  invalid?: boolean;
  className?: string;
}

/**
 * Поле суммы с живым форматированием: разряды разделяются пробелом сразу при
 * вводе («87000» → «87 000»), каретка остаётся на месте.
 */
export const AmountInput = forwardRef<HTMLInputElement, AmountInputProps>(function AmountInput(
  { id, name, value, onChange, onBlur, placeholder, invalid, className = "input" },
  ref,
) {
  const handleChange = (event: ChangeEvent<HTMLInputElement>) => {
    const input = event.target;
    const { value: formatted, caret } = formatAmountTyping(
      input.value,
      input.selectionStart ?? input.value.length,
    );
    if (formatted !== input.value) {
      input.value = formatted;
      input.setSelectionRange(caret, caret);
    }
    onChange(formatted);
  };

  return (
    <input
      ref={ref}
      id={id}
      name={name}
      className={className}
      type="text"
      inputMode="decimal"
      autoComplete="off"
      placeholder={placeholder}
      aria-invalid={invalid}
      value={value}
      onBlur={onBlur}
      onChange={handleChange}
    />
  );
});
