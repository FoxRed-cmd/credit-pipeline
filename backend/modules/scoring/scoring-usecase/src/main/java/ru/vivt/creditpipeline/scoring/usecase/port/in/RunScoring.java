package ru.vivt.creditpipeline.scoring.usecase.port.in;

/** Рассчитать скоринг заявки, находящейся в статусе {@code SCORING}. */
public interface RunScoring {

    void run(long applicationId);
}
