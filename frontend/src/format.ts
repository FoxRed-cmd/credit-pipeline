const moneyFormatter = new Intl.NumberFormat("ru-RU", {
  style: "currency",
  currency: "RUB",
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

const dateTimeFormatter = new Intl.DateTimeFormat("ru-RU", {
  day: "2-digit",
  month: "2-digit",
  year: "numeric",
  hour: "2-digit",
  minute: "2-digit",
});

const dateFormatter = new Intl.DateTimeFormat("ru-RU", {
  day: "2-digit",
  month: "2-digit",
  year: "numeric",
});

export function formatMoney(value: number | null | undefined): string {
  return value === null || value === undefined || !Number.isFinite(value)
    ? "—"
    : moneyFormatter.format(value);
}

/** Компактная сумма для карточек-показателей: «450 тыс. ₽», «5 млн ₽». */
export function formatMoneyCompact(value: number | null | undefined): string {
  if (value === null || value === undefined || !Number.isFinite(value)) {
    return "—";
  }
  if (value >= 1_000_000) {
    const millions = (value / 1_000_000).toFixed(value >= 10_000_000 ? 0 : 1);
    return `${millions.replace(".", ",")} млн ₽`;
  }
  if (value >= 1_000) {
    return `${Math.round(value / 1_000)} тыс. ₽`;
  }
  return formatMoney(value);
}

/** Сумма для редактируемого поля: «450 000,00» без знака валюты. */
export function formatAmountInput(value: number | null | undefined): string {
  if (value === null || value === undefined || !Number.isFinite(value)) {
    return "";
  }
  return value.toLocaleString("ru-RU", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
}

/** Значение поля суммы и позиция каретки после форматирования. */
export interface AmountTyping {
  value: string;
  caret: number;
}

/**
 * Живое форматирование суммы при вводе: «87000» → «87 000», копейки — через запятую.
 * Дробная часть после запятой ограничена двумя знаками; «,00» дописывает
 * {@link finalizeAmountInput} при уходе из поля.
 */
export function formatAmountTyping(raw: string, caret = raw.length): AmountTyping {
  const cleaned = raw.replace(/[^\d.,]/g, "");
  const value = groupAmount(cleaned);
  return { value, caret: amountCaret(value, countAmountSignificant(raw.slice(0, caret))) };
}

/** Дописывает копейки в сумму при уходе из поля; пустое поле остаётся пустым. */
export function finalizeAmountInput(value: string): string {
  return value.trim() === "" ? "" : formatAmountInput(parseAmount(value));
}

/** Сколько значащих символов (цифр и запятой) в строке: по ним возвращается каретка. */
function countAmountSignificant(value: string): number {
  return value.replace(/[^\d,]/g, "").length;
}

function amountCaret(formatted: string, significant: number): number {
  if (significant <= 0) {
    return 0;
  }
  let seen = 0;
  for (let index = 0; index < formatted.length; index += 1) {
    if (/[\d,]/.test(formatted.charAt(index))) {
      seen += 1;
      if (seen === significant) {
        return index + 1;
      }
    }
  }
  return formatted.length;
}

/** Разбивает цифры по разрядам, сохраняя введённые копейки. */
function groupAmount(cleaned: string): string {
  const commaAt = cleaned.indexOf(",");
  const dotAt = cleaned.indexOf(".");
  let decimalAt = -1;
  if (commaAt !== -1 && dotAt !== -1) {
    // «87,000.50»: при обоих разделителях копейки идут после последнего.
    decimalAt = Math.max(cleaned.lastIndexOf(","), cleaned.lastIndexOf("."));
  } else if (commaAt !== -1 || dotAt !== -1) {
    const mark = commaAt !== -1 ? "," : ".";
    decimalAt = cleaned.includes(mark, cleaned.indexOf(mark) + 1) ? -1 : cleaned.indexOf(mark);
  }

  const integer = digitsOnly(decimalAt === -1 ? cleaned : cleaned.slice(0, decimalAt)).replace(
    /^0+(?=\d)/,
    "",
  );
  const fraction = decimalAt === -1 ? null : digitsOnly(cleaned.slice(decimalAt + 1)).slice(0, 2);
  const head = integer || (fraction === null ? "" : "0");
  const grouped = head.replace(/\B(?=(\d{3})+(?!\d))/g, " ");
  return fraction === null ? grouped : `${grouped},${fraction}`;
}

function digitsOnly(value: string): string {
  return value.replace(/\D/g, "");
}

/** Проценты в русской записи: «15,00 %». */
export function formatPercent(value: number | null | undefined, fractionDigits = 2): string {
  if (value === null || value === undefined || !Number.isFinite(value)) {
    return "—";
  }
  return `${value.toFixed(fractionDigits).replace(".", ",")} %`;
}

/** Инициалы для аватара: «Анна Соколова» → «АС». */
export function formatInitials(value: string): string {
  const parts = value.split(/[\s@._-]+/).filter(Boolean);
  const letters = parts.slice(0, 2).map((part) => part.charAt(0));
  return (letters.join("") || "КП").toUpperCase();
}

const TIME_PLURAL_FORMS = {
  minutes: ["минуту", "минуты", "минут"],
  hours: ["час", "часа", "часов"],
  days: ["день", "дня", "дней"],
} as const;

/** Русская форма множественного числа: 1 заявка, 2 заявки, 5 заявок. */
export function formatPlural(value: number, forms: readonly [string, string, string]): string {
  const abs = Math.abs(value) % 100;
  const last = abs % 10;
  if (abs > 10 && abs < 20) {
    return forms[2];
  }
  if (last > 1 && last < 5) {
    return forms[1];
  }
  return last === 1 ? forms[0] : forms[2];
}

/** Относительное время для лент и списков: «23 часа назад». */
export function formatRelativeTime(
  value: Date | string | null | undefined,
  now: Date = new Date(),
): string {
  if (!value) {
    return "";
  }
  const date = value instanceof Date ? value : new Date(value);
  if (Number.isNaN(date.getTime())) {
    return "";
  }
  const diff = now.getTime() - date.getTime();
  const abs = Math.abs(diff);
  if (abs < 60_000) {
    return "только что";
  }
  if (abs < 3_600_000) {
    const minutes = Math.round(abs / 60_000);
    return `${minutes} ${formatPlural(minutes, TIME_PLURAL_FORMS.minutes)} назад`;
  }
  if (abs < 86_400_000) {
    const hours = Math.round(abs / 3_600_000);
    return `${hours} ${formatPlural(hours, TIME_PLURAL_FORMS.hours)} назад`;
  }
  const days = Math.round(abs / 86_400_000);
  return `${days} ${formatPlural(days, TIME_PLURAL_FORMS.days)} назад`;
}

/** Разбирает сумму из поля формы: пробелы как разделители тысяч, запятая как дробная. */
export function parseAmount(value: string | null | undefined): number {
  return Number((value ?? "").replace(/\s/g, "").replace(",", "."));
}

export function formatDateTime(value: Date | string | null | undefined): string {
  if (!value) {
    return "—";
  }
  const date = value instanceof Date ? value : new Date(value);
  return Number.isNaN(date.getTime()) ? "—" : dateTimeFormatter.format(date);
}

export function formatDate(value: Date | string | null | undefined): string {
  if (!value) {
    return "—";
  }
  const date = value instanceof Date ? value : new Date(value);
  return Number.isNaN(date.getTime()) ? "—" : dateFormatter.format(date);
}

export function formatBytes(value: number | null | undefined): string {
  if (value === null || value === undefined || !Number.isFinite(value)) {
    return "—";
  }
  if (value < 1024) {
    return `${value} Б`;
  }
  if (value < 1024 * 1024) {
    return `${(value / 1024).toFixed(1).replace(".", ",")} КБ`;
  }
  return `${(value / (1024 * 1024)).toFixed(2).replace(".", ",")} МБ`;
}
