package ru.vivt.creditpipeline.decision.usecase.port.out;

/** Номер договора из последовательности: {@code ДК-2026-000123}. */
public interface ContractNumberGenerator {

    String next(int year);
}
