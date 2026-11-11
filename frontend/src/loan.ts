/** Аннуитетный платёж (спека 01 §5): P = S·r / (1 − (1 + r)^(−n)). */
export function annuityPayment(amount: number, months: number, annualRate: number): number {
  if (!Number.isFinite(amount) || !Number.isFinite(months) || amount <= 0 || months <= 0) {
    return NaN;
  }
  const monthlyRate = annualRate / 12 / 100;
  if (monthlyRate === 0) {
    return amount / months;
  }
  return (amount * monthlyRate) / (1 - Math.pow(1 + monthlyRate, -months));
}

/** Диапазон ставок справочника interest_rates, когда балла ещё нет. */
export const RATE_RANGE = { min: 15, max: 26 } as const;
