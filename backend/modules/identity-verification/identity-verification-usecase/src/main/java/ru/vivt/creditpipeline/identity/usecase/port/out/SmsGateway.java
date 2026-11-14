package ru.vivt.creditpipeline.identity.usecase.port.out;

import java.util.Optional;

/**
 * Внешний шов SMS. В курсовой реализован моком: код пишется в лог, а в демо-профиле
 * возвращается в ответе {@code start} как {@code debugCode}.
 */
public interface SmsGateway {

    SmsDispatch send(String phone, String code);

    record SmsDispatch(Optional<String> debugCode) {}
}
