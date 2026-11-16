/** Маски полей профиля: чистые функции без React. */

/** Телефон в формате +7 916 204-45-67: всё, кроме цифр, отбрасывается. */
export function formatPhone(value: string): string {
  let digits = value.replace(/\D/g, "");
  if (digits.startsWith("8")) {
    digits = `7${digits.slice(1)}`;
  }
  if (!digits.startsWith("7")) {
    digits = `7${digits}`;
  }
  const rest = digits.slice(1, 11);
  let formatted = "+7";
  if (rest.length > 0) {
    formatted += ` ${rest.slice(0, 3)}`;
  }
  if (rest.length > 3) {
    formatted += ` ${rest.slice(3, 6)}`;
  }
  if (rest.length > 6) {
    formatted += `-${rest.slice(6, 8)}`;
  }
  if (rest.length > 8) {
    formatted += `-${rest.slice(8, 10)}`;
  }
  return formatted;
}

/** Паспорт в формате 4508 123456: не больше 10 цифр. */
export function formatPassport(value: string): string {
  const digits = value.replace(/\D/g, "").slice(0, 10);
  return digits.length > 4 ? `${digits.slice(0, 4)} ${digits.slice(4)}` : digits;
}

/** Позиция каретки сразу после N-й цифры отформатированного значения. */
export function caretForDigits(formatted: string, digitCount: number): number {
  if (digitCount <= 0) {
    return 0;
  }
  let seen = 0;
  for (let index = 0; index < formatted.length; index += 1) {
    if (/\d/.test(formatted.charAt(index))) {
      seen += 1;
      if (seen === digitCount) {
        return index + 1;
      }
    }
  }
  return formatted.length;
}
