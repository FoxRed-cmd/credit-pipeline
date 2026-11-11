import { Col, Form, Row } from "react-bootstrap";
import type { UseFormReturn } from "react-hook-form";
import {
  EMPLOYMENT_LABELS,
  INCOME_CONFIRMATION_LABELS,
  today,
  type BorrowerFormValues,
} from "../borrowerProfile";

interface BorrowerProfileFieldsProps {
  form: UseFormReturn<BorrowerFormValues>;
}

export function BorrowerProfileFields({ form }: BorrowerProfileFieldsProps) {
  const {
    register,
    watch,
    formState: { errors },
  } = form;
  const employmentType = watch("employmentType");

  return (
    <Row className="g-3">
      <Col md={6}>
        <Form.Group controlId="monthlyIncome">
          <Form.Label>Месячный доход, ₽</Form.Label>
          <Form.Control
            inputMode="decimal"
            isInvalid={Boolean(errors.monthlyIncome)}
            placeholder="85000"
            {...register("monthlyIncome")}
          />
          <Form.Control.Feedback type="invalid">
            {errors.monthlyIncome?.message}
          </Form.Control.Feedback>
        </Form.Group>
      </Col>
      <Col md={6}>
        <Form.Group controlId="existingMonthlyPayments">
          <Form.Label>Существующие платежи, ₽ в месяц</Form.Label>
          <Form.Control
            inputMode="decimal"
            isInvalid={Boolean(errors.existingMonthlyPayments)}
            {...register("existingMonthlyPayments")}
          />
          <Form.Control.Feedback type="invalid">
            {errors.existingMonthlyPayments?.message}
          </Form.Control.Feedback>
        </Form.Group>
      </Col>
      <Col md={6}>
        <Form.Group controlId="incomeConfirmation">
          <Form.Label>Подтверждение дохода</Form.Label>
          <Form.Select
            isInvalid={Boolean(errors.incomeConfirmation)}
            {...register("incomeConfirmation")}
          >
            {Object.entries(INCOME_CONFIRMATION_LABELS).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </Form.Select>
          <Form.Control.Feedback type="invalid">
            {errors.incomeConfirmation?.message}
          </Form.Control.Feedback>
        </Form.Group>
      </Col>
      <Col md={6}>
        <Form.Group controlId="employmentType">
          <Form.Label>Тип занятости</Form.Label>
          <Form.Select isInvalid={Boolean(errors.employmentType)} {...register("employmentType")}>
            {Object.entries(EMPLOYMENT_LABELS).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </Form.Select>
          <Form.Control.Feedback type="invalid">
            {errors.employmentType?.message}
          </Form.Control.Feedback>
        </Form.Group>
      </Col>
      {employmentType !== "UNEMPLOYED" ? (
        <Col md={6}>
          <Form.Group controlId="employmentStartDate">
            <Form.Label>Дата начала занятости</Form.Label>
            <Form.Control
              type="date"
              max={today()}
              isInvalid={Boolean(errors.employmentStartDate)}
              {...register("employmentStartDate")}
            />
            <Form.Control.Feedback type="invalid">
              {errors.employmentStartDate?.message}
            </Form.Control.Feedback>
          </Form.Group>
        </Col>
      ) : null}
    </Row>
  );
}
