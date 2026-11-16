package ru.vivt.creditpipeline.notifications.domain.model;

/**
 * Транзакционное письмо: не «Уведомление» в личном списке, а часть сценария (подтверждение
 * новой почты, сообщение прежнему адресу). У каждого шаблона свой файл в
 * {@code notifications/mail/transactional/} и свой текст-тема.
 */
public enum TransactionalEmailTemplate {
    /** Ссылка на подтверждение нового адреса почты (ADR 0023). */
    EMAIL_CHANGE_CONFIRMATION,
    /** «Почта изменена» на прежний адрес после подтверждения (ADR 0023). */
    EMAIL_CHANGED_NOTICE
}
