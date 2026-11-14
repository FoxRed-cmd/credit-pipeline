package ru.vivt.creditpipeline.identity.adapter.sms;

import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.identity.adapter.sms.config.SmsProperties;
import ru.vivt.creditpipeline.identity.usecase.port.out.SmsGateway;

/**
 * Мок SMS-провайдера. В демо-профиле код попадает в лог и в ответ {@code start};
 * в обычном профиле наружу не отдаётся.
 */
@Component
class LoggingSmsGateway implements SmsGateway {

    private static final Logger LOG = LoggerFactory.getLogger(LoggingSmsGateway.class);

    private final SmsProperties properties;

    LoggingSmsGateway(SmsProperties properties) {
        this.properties = properties;
    }

    @Override
    public SmsDispatch send(String phone, String code) {
        if (!properties.mock()) {
            LOG.info("SMS-код подтверждения отправлен (мок: debugCode скрыт)");
            return new SmsDispatch(Optional.empty());
        }
        LOG.info("SMS-код подтверждения для {}: {}", phone, code);
        return new SmsDispatch(Optional.of(code));
    }
}
