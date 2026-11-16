package ru.vivt.creditpipeline.notifications.domain.model;

/**
 * Транзакционное письмо: не «Уведомление» в личном списке, а часть сценария (подтверждение
 * новой почты, сообщение прежнему адресу). Тема и файл шаблона — свойства самого письма,
 * поэтому рендерер берёт их из значения, а не из второго {@code switch}.
 */
public enum TransactionalEmailTemplate {
    /** Ссылка на подтверждение нового адреса почты (ADR 0023). */
    EMAIL_CHANGE_CONFIRMATION("Подтвердите новый адрес почты", "email-change-confirmation"),
    /** «Почта изменена» на прежний адрес после подтверждения (ADR 0023). */
    EMAIL_CHANGED_NOTICE("Почта изменена", "email-changed-notice");

    private final String subject;
    private final String fileName;

    TransactionalEmailTemplate(String subject, String fileName) {
        this.subject = subject;
        this.fileName = fileName;
    }

    /** Тема письма в интерфейсе почтового клиента. */
    public String subject() {
        return subject;
    }

    /** Имя файла в {@code notifications/mail/transactional/} без расширения. */
    public String fileName() {
        return fileName;
    }
}
