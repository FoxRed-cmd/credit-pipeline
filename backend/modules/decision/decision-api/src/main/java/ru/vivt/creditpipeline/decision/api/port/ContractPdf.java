package ru.vivt.creditpipeline.decision.api.port;

/**
 * PDF договора с графиком платежей. Документ не хранится: он собирается из условий
 * договора при каждом запросе.
 */
public interface ContractPdf {

    byte[] render(long applicationId);
}
