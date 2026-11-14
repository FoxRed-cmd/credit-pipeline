package ru.vivt.creditpipeline.decision.api.error;

/** У заявки ещё нет договора: подписание и скачивание недоступны, {@code 404 /errors/not-found}. */
public class ContractNotFoundException extends RuntimeException {

    public ContractNotFoundException() {
        super("Договор не найден");
    }
}
