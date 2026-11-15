import type { UseFormReturn } from "react-hook-form";
import { Controller } from "react-hook-form";
import {
  EMPLOYMENT_LABELS,
  INCOME_CONFIRMATION_LABELS,
  today,
  type BorrowerFormValues,
} from "../borrowerProfile";
import { finalizeAmountInput } from "../format";
import { AmountInput } from "./AmountInput";
import { Field } from "./Field";
import { Notice } from "./Notice";

interface BorrowerProfileFieldsProps {
  form: UseFormReturn<BorrowerFormValues>;
}

const INCOME_CONFIRMATION_HINTS: Record<keyof typeof INCOME_CONFIRMATION_LABELS, string> = {
  CERTIFICATE: "Справка с места работы о доходах",
  BANK_STATEMENT: "Выписка банка о поступлениях на счёт",
  DECLARED: "Без документов, по данным анкеты",
};

export function BorrowerProfileFields({ form }: BorrowerProfileFieldsProps) {
  const {
    register,
    control,
    watch,
    setValue,
    formState: { errors },
  } = form;
  const employmentType = watch("employmentType");
  const unemployed = employmentType === "UNEMPLOYED";

  return (
    <div className="form-grid">
      <Field
        id="monthlyIncome"
        label="Среднемесячный доход"
        required
        hint="До вычета налогов, копейки через запятую"
        error={errors.monthlyIncome?.message}
      >
        <div className="input-affix">
          <Controller
            control={control}
            name="monthlyIncome"
            render={({ field }) => (
              <AmountInput
                id="monthlyIncome"
                name={field.name}
                ref={field.ref}
                placeholder="90 000,00"
                invalid={Boolean(errors.monthlyIncome)}
                value={field.value}
                onChange={field.onChange}
                onBlur={() => {
                  field.onBlur();
                  setValue("monthlyIncome", finalizeAmountInput(field.value), {
                    shouldValidate: true,
                  });
                }}
              />
            )}
          />
          <span className="input-affix__unit">₽</span>
        </div>
      </Field>

      <Field
        id="existingMonthlyPayments"
        label="Платежи по действующим кредитам"
        required
        hint="Сумма ежемесячных платежей, 0 если их нет"
        error={errors.existingMonthlyPayments?.message}
      >
        <div className="input-affix">
          <Controller
            control={control}
            name="existingMonthlyPayments"
            render={({ field }) => (
              <AmountInput
                id="existingMonthlyPayments"
                name={field.name}
                ref={field.ref}
                placeholder="0"
                invalid={Boolean(errors.existingMonthlyPayments)}
                value={field.value}
                onChange={field.onChange}
                onBlur={() => {
                  field.onBlur();
                  setValue("existingMonthlyPayments", finalizeAmountInput(field.value), {
                    shouldValidate: true,
                  });
                }}
              />
            )}
          />
          <span className="input-affix__unit">₽</span>
        </div>
      </Field>

      <div className="span-2">
        <Field
          id="employmentType"
          label="Тип занятости"
          required
          error={errors.employmentType?.message}
        >
          <select
            id="employmentType"
            className="select"
            aria-invalid={Boolean(errors.employmentType)}
            {...register("employmentType")}
          >
            {Object.entries(EMPLOYMENT_LABELS).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
        </Field>
      </div>

      <Field
        id="employmentStartDate"
        label="Дата начала занятости"
        hint={unemployed ? undefined : "Не позже сегодняшней даты"}
        error={errors.employmentStartDate?.message}
      >
        <input
          id="employmentStartDate"
          className="input"
          type="date"
          max={today()}
          disabled={unemployed}
          style={unemployed ? { opacity: 0.5 } : undefined}
          aria-invalid={Boolean(errors.employmentStartDate)}
          {...register("employmentStartDate")}
        />
      </Field>

      <div className="span-2">
        <Controller
          control={control}
          name="incomeConfirmation"
          render={({ field }) => (
            <div className={`field${errors.incomeConfirmation ? " is-invalid" : ""}`}>
              <span className="field__label">
                Подтверждение дохода
                <span className="field__req" aria-hidden="true">
                  *
                </span>
              </span>
              <div className="radio-cards">
                {Object.entries(INCOME_CONFIRMATION_LABELS).map(([value, label]) => (
                  <label className="radio-card" key={value}>
                    <input
                      type="radio"
                      value={value}
                      checked={field.value === value}
                      onChange={() => field.onChange(value)}
                      onBlur={field.onBlur}
                      name={field.name}
                    />
                    <span>
                      <span className="radio-card__title">{label}</span>
                      <span className="radio-card__desc">
                        {
                          INCOME_CONFIRMATION_HINTS[
                            value as keyof typeof INCOME_CONFIRMATION_LABELS
                          ]
                        }
                      </span>
                    </span>
                  </label>
                ))}
              </div>
              <div className="field__error">{errors.incomeConfirmation?.message}</div>
            </div>
          )}
        />
      </div>

      {unemployed ? (
        <div className="span-2">
          <Notice title="Дата начала занятости не нужна">
            <p>Для этого типа занятости поле не заполняется.</p>
          </Notice>
        </div>
      ) : null}
    </div>
  );
}
