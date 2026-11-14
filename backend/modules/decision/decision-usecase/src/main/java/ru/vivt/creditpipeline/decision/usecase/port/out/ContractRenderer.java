package ru.vivt.creditpipeline.decision.usecase.port.out;

import ru.vivt.creditpipeline.decision.usecase.result.ContractDocument;

/** Печать договора; реализуется адаптером PDF, сценарий не знает о библиотеке вёрстки. */
public interface ContractRenderer {

    byte[] render(ContractDocument document);
}
