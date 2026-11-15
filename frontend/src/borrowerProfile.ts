import { zodResolver } from "@hookform/resolvers/zod";
import { useEffect } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import type {
  BorrowerProfileDto,
  EmploymentType,
  IncomeConfirmation,
  UpsertBorrowerProfileRequest,
} from "./api/generated";
import { formatAmountInput, parseAmount } from "./format";

export const EMPLOYMENT_LABELS: Record<EmploymentType, string> = {
  PERMANENT: "По трудовому договору, бессрочный",
  FIXED_TERM: "По трудовому договору, срочный",
  SELF_EMPLOYED: "ИП / самозанятый",
  UNEMPLOYED: "Не работает",
};

export const INCOME_CONFIRMATION_LABELS: Record<IncomeConfirmation, string> = {
  CERTIFICATE: "Справка о доходах / 2-НДФЛ",
  BANK_STATEMENT: "Выписка по счёту",
  DECLARED: "Только заявленный доход",
};

export function today(): string {
  return new Date().toISOString().slice(0, 10);
}

const borrowerSchema = z
  .object({
    monthlyIncome: z
      .string()
      .trim()
      .refine((value) => parseAmount(value) > 0, "Доход должен быть больше 0"),
    incomeConfirmation: z.enum(["CERTIFICATE", "BANK_STATEMENT", "DECLARED"]),
    employmentType: z.enum(["PERMANENT", "FIXED_TERM", "SELF_EMPLOYED", "UNEMPLOYED"]),
    employmentStartDate: z.string(),
    existingMonthlyPayments: z
      .string()
      .trim()
      .refine(
        (value) =>
          Number.isFinite(parseAmount(value === "" ? "0" : value)) &&
          parseAmount(value === "" ? "0" : value) >= 0,
        "Платежи не могут быть отрицательными",
      ),
  })
  .superRefine((values, context) => {
    if (values.employmentType === "UNEMPLOYED") {
      return;
    }
    if (!values.employmentStartDate) {
      context.addIssue({
        code: "custom",
        path: ["employmentStartDate"],
        message: "Укажите дату начала занятости",
      });
    } else if (values.employmentStartDate > today()) {
      context.addIssue({
        code: "custom",
        path: ["employmentStartDate"],
        message: "Дата начала занятости не может быть в будущем",
      });
    }
  });

export type BorrowerFormValues = z.infer<typeof borrowerSchema>;

const EMPTY: BorrowerFormValues = {
  monthlyIncome: "",
  incomeConfirmation: "CERTIFICATE",
  employmentType: "PERMANENT",
  employmentStartDate: "",
  existingMonthlyPayments: "0",
};

function toFormValues(profile: BorrowerProfileDto): BorrowerFormValues {
  return {
    monthlyIncome: formatAmountInput(profile.monthlyIncome),
    incomeConfirmation: profile.incomeConfirmation,
    employmentType: profile.employmentType,
    employmentStartDate: profile.employmentStartDate?.toISOString().slice(0, 10) ?? "",
    existingMonthlyPayments: formatAmountInput(profile.existingMonthlyPayments),
  };
}

export function borrowerProfileFormValues(profile?: BorrowerProfileDto): BorrowerFormValues {
  return profile ? toFormValues(profile) : EMPTY;
}

/** Анкета заёмщика: общая форма для новой заявки и карточки черновика. */
export function useBorrowerProfileForm(profile?: BorrowerProfileDto) {
  const form = useForm<BorrowerFormValues>({
    resolver: zodResolver(borrowerSchema),
    defaultValues: borrowerProfileFormValues(profile),
  });

  useEffect(() => {
    form.reset(borrowerProfileFormValues(profile));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [profile]);

  return form;
}

/** Анкета считается заполненной, когда без неё нельзя отправлять заявку. */
export function isBorrowerProfileFilled(values: BorrowerFormValues): boolean {
  return (
    (values.monthlyIncome ?? "").trim() !== "" &&
    parseAmount(values.monthlyIncome ?? "") > 0 &&
    Boolean(values.incomeConfirmation) &&
    Boolean(values.employmentType) &&
    (values.employmentType === "UNEMPLOYED" || Boolean(values.employmentStartDate))
  );
}

export function toBorrowerRequest(values: BorrowerFormValues): UpsertBorrowerProfileRequest {
  return {
    monthlyIncome: parseAmount(values.monthlyIncome),
    incomeConfirmation: values.incomeConfirmation,
    employmentType: values.employmentType,
    employmentStartDate:
      values.employmentType === "UNEMPLOYED" || !values.employmentStartDate
        ? undefined
        : new Date(`${values.employmentStartDate}T00:00:00Z`),
    existingMonthlyPayments: parseAmount(
      values.existingMonthlyPayments === "" ? "0" : values.existingMonthlyPayments,
    ),
  };
}
