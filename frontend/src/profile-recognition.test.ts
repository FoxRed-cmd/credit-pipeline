import { describe, expect, it } from "vitest";
import type { PassportRecognitionDto } from "./api/generated";
import {
  appliedRecognizedFields,
  attestationRequired,
  isAttested,
  planRecognition,
  RECOGNIZED_FIELDS,
  type RecognitionValues,
} from "./profile-recognition";

const RECOGNIZED: PassportRecognitionDto = {
  lastName: "Иванов",
  firstName: "Иван",
  middleName: "Иванович",
  birthDate: new Date(Date.UTC(1990, 4, 17)),
  passportSeries: "4508",
  passportNumber: "123456",
  confident: true,
};

const EMPTY: RecognitionValues = {
  lastName: "",
  firstName: "",
  middleName: "",
  birthDate: "",
  passport: "",
};

describe("planRecognition", () => {
  it("заполняет только пустые поля и не трогает занятые", () => {
    const plan = planRecognition({
      recognized: RECOGNIZED,
      current: { ...EMPTY, lastName: "Петров" },
      replaceFilled: false,
      accountName: {},
    });

    expect(plan.patch.lastName).toBeUndefined();
    expect(plan.patch.firstName).toBe("Иван");
    expect(plan.patch.middleName).toBe("Иванович");
    expect(plan.patch.birthDate).toBe("1990-05-17");
    expect(plan.patch.passport).toBe("4508 123456");
    expect(plan.state.nothingApplied).toBe(false);
  });

  it("с «Заменить заполненные поля» перезаписывает занятые", () => {
    const plan = planRecognition({
      recognized: RECOGNIZED,
      current: { ...EMPTY, lastName: "Петров" },
      replaceFilled: true,
      accountName: {},
    });

    expect(plan.patch.lastName).toBe("Иванов");
  });

  it("предупреждает, когда распознанное ФИО расходится с учётной записью", () => {
    const plan = planRecognition({
      recognized: RECOGNIZED,
      current: EMPTY,
      replaceFilled: false,
      accountName: { lastName: "Петров", firstName: "Иван" },
    });

    expect(plan.state.nameDiffers).toBe(true);
  });

  it("не считает расхождением совпадающее ФИО (ё и регистр не важны)", () => {
    const plan = planRecognition({
      recognized: { ...RECOGNIZED, lastName: "ИВАНОВ" },
      current: EMPTY,
      replaceFilled: false,
      accountName: { lastName: "иванов", firstName: "Иван" },
    });

    expect(plan.state.nameDiffers).toBe(false);
  });

  it("сообщает, что подставлять нечего, если все поля заняты", () => {
    const plan = planRecognition({
      recognized: RECOGNIZED,
      current: {
        lastName: "Петров",
        firstName: "Пётр",
        middleName: "Петрович",
        birthDate: "1980-01-01",
        passport: "1111 222222",
      },
      replaceFilled: false,
      accountName: {},
    });

    expect(plan.patch).toEqual({});
    expect(plan.state.nothingApplied).toBe(true);
  });
});

describe("галочка «Сверено с паспортом»", () => {
  it("требуется, пока распознанные значения стоят в форме, и снимается вместе с ними", () => {
    const plan = planRecognition({
      recognized: RECOGNIZED,
      current: EMPTY,
      replaceFilled: false,
      accountName: {},
    });
    const values: RecognitionValues = { ...EMPTY, ...plan.patch };

    const applied = appliedRecognizedFields(plan.state, values);
    expect(applied).toEqual(RECOGNIZED_FIELDS);
    expect(attestationRequired(false, applied.length > 0)).toBe(true);

    const edited: RecognitionValues = { ...values, firstName: "Иван Иванович" };
    const stillApplied = appliedRecognizedFields(plan.state, edited);
    expect(stillApplied).not.toContain("firstName");
    // Остальные распознанные поля не тронуты — требование остаётся.
    expect(stillApplied).toEqual(["lastName", "middleName", "birthDate", "passport"]);
    expect(attestationRequired(false, stillApplied.length > 0)).toBe(true);

    const rewritten: RecognitionValues = {
      lastName: "Сидоров",
      firstName: "Сидор",
      middleName: "Сидорович",
      birthDate: "1970-02-02",
      passport: "9999 888888",
    };
    expect(appliedRecognizedFields(plan.state, rewritten)).toEqual([]);
    expect(attestationRequired(false, false)).toBe(false);
  });

  it("после замка профиля не требуется: замороженные поля всё равно не изменить", () => {
    expect(attestationRequired(true, true)).toBe(false);
  });

  it("действует, пока значения совпадают с подтверждёнными, и снимается правкой", () => {
    const values: RecognitionValues = {
      lastName: "Иванов",
      firstName: "Иван",
      middleName: "",
      birthDate: "1990-05-17",
      passport: "4508 123456",
    };

    expect(isAttested(null, values)).toBe(false);
    expect(isAttested(values, { ...values })).toBe(true);
    expect(isAttested(values, { ...values, passport: "4508 000000" })).toBe(false);
  });
});
