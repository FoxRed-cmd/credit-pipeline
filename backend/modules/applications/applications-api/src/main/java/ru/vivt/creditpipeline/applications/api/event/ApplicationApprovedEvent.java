package ru.vivt.creditpipeline.applications.api.event;

/**
 * Заявка одобрена — автоматически или специалистом, а договор сформирован в той же
 * транзакции (спека 02 §2.9). Слушатели после коммита пишут клиенту письмо «договор готов»;
 * {@code clientId} — профиль клиента, а не учётная запись.
 */
public record ApplicationApprovedEvent(long applicationId, long clientId, String number) {}
