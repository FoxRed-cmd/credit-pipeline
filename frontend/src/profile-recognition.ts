import { serializeDate, type PassportRecognitionDto } from "./api/generated";
import { formatPassport } from "./input-masks";

/** Поля профиля, которые заполняет распознавание паспорта; телефон оно не трогает. */
export type RecognizedField = "lastName" | "firstName" | "middleName" | "birthDate" | "passport";

export const RECOGNIZED_FIELDS: RecognizedField[] = [
  "lastName",
  "firstName",
  "middleName",
  "birthDate",
  "passport",
];

/** Подмножество формы профиля, с которым работает распознавание. */
export interface RecognitionValues {
  lastName: string;
  firstName: string;
  middleName?: string;
  birthDate: string;
  passport: string;
}

/** Имя из учётной записи: с ним сравнивается распознанное ФИО (ADR 0021). */
export interface AccountName {
  lastName?: string;
  firstName?: string;
}

export interface RecognitionState {
  /** Что именно подставлено: по этим значениям рисуются отметки и сбрасывается подтверждение. */
  applied: Partial<Record<RecognizedField, string>>;
  /** `false` — часть полей не распознана или распознана неуверенно. */
  confident: boolean;
  /** Итоговое ФИО отличается от имени учётной записи: профиль обновит Keycloak (ADR 0021). */
  nameDiffers: boolean;
  /** Все поля уже заполнены, а «Заменить заполненные поля» не включено. */
  nothingApplied: boolean;
}

interface RecognitionCandidate {
  field: RecognizedField;
  value: string;
}

export interface RecognitionPlan {
  /** Поля, которые нужно записать в форму. */
  patch: Partial<Record<RecognizedField, string>>;
  /** Состояние для отметок, предупреждений и галочки «Сверено с паспортом». */
  state: RecognitionState;
}

/**
 * План подстановки распознанных данных: по умолчанию только в пустые поля, занятые
 * перезаписываются лишь при включённом «Заменить заполненные поля». Телефон не участвует.
 */
export function planRecognition(input: {
  recognized: PassportRecognitionDto;
  current: RecognitionValues;
  replaceFilled: boolean;
  accountName: AccountName;
}): RecognitionPlan {
  const patch: Partial<Record<RecognizedField, string>> = {};
  for (const candidate of candidates(input.recognized)) {
    if (!candidate.value) {
      continue;
    }
    const filled = isFilled(candidate.field, input.current);
    if (filled && !input.replaceFilled) {
      continue;
    }
    patch[candidate.field] = candidate.value;
  }

  const lastName = patch.lastName ?? input.current.lastName;
  const firstName = patch.firstName ?? input.current.firstName;
  const nameDiffers =
    (Boolean(input.accountName.lastName) &&
      normalizeName(lastName) !== normalizeName(input.accountName.lastName ?? "")) ||
    (Boolean(input.accountName.firstName) &&
      normalizeName(firstName) !== normalizeName(input.accountName.firstName ?? ""));

  return {
    patch,
    state: {
      applied: { ...patch },
      confident: input.recognized.confident,
      nameDiffers,
      nothingApplied: Object.keys(patch).length === 0,
    },
  };
}

/** Распознанные значения, которые всё ещё стоят в форме: правка снимает отметку и требование галочки. */
export function appliedRecognizedFields(
  recognition: RecognitionState | null,
  values: RecognitionValues,
): RecognizedField[] {
  if (!recognition) {
    return [];
  }
  return RECOGNIZED_FIELDS.filter((field) => {
    const applied = recognition.applied[field];
    return applied !== undefined && values[field] === applied;
  });
}

/** После распознавания без отметки «Сверено с паспортом» сохранять нельзя; замок снимает требование. */
export function attestationRequired(locked: boolean, recognitionActive: boolean): boolean {
  return !locked && recognitionActive;
}

/** Галочка действует, пока распознанные поля не изменились после подтверждения. */
export function isAttested(
  attestedValues: RecognitionValues | null,
  values: RecognitionValues,
): boolean {
  return (
    attestedValues !== null &&
    RECOGNIZED_FIELDS.every((field) => attestedValues[field] === values[field])
  );
}

function candidates(recognized: PassportRecognitionDto): RecognitionCandidate[] {
  return [
    { field: "lastName", value: recognized.lastName?.trim() ?? "" },
    { field: "firstName", value: recognized.firstName?.trim() ?? "" },
    { field: "middleName", value: recognized.middleName?.trim() ?? "" },
    {
      field: "birthDate",
      value: recognized.birthDate ? serializeDate(recognized.birthDate) : "",
    },
    {
      field: "passport",
      value:
        recognized.passportSeries && recognized.passportNumber
          ? formatPassport(`${recognized.passportSeries}${recognized.passportNumber}`)
          : "",
    },
  ];
}

function isFilled(field: RecognizedField, current: RecognitionValues): boolean {
  if (field === "passport") {
    return current.passport.replace(/\D/g, "").length > 0;
  }
  return (current[field] ?? "").trim().length > 0;
}

function normalizeName(value: string): string {
  return value.trim().toLowerCase().replace(/ё/g, "е").replace(/\s+/g, " ");
}
