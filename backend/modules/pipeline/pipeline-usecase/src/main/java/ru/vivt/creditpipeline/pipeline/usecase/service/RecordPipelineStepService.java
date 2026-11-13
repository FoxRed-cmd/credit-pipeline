package ru.vivt.creditpipeline.pipeline.usecase.service;

import org.springframework.stereotype.Service;
import ru.vivt.creditpipeline.pipeline.usecase.port.in.RecordPipelineStep;

/**
 * Заглушка шага конвейера для спайка. Настоящие шаги появятся в тикете 23 и будут менять
 * статус заявки через её use case, а не писать в базу напрямую.
 */
@Service
public class RecordPipelineStepService implements RecordPipelineStep {

    @Override
    public String record(long applicationId, String step) {
        return "application-" + applicationId + ":" + step;
    }
}
