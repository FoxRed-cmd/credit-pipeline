package ru.vivt.creditpipeline.accounts.api.port;

import java.util.List;

/**
 * Справочник специалистов: учётные записи с профилем сотрудника. Нужен уведомлениям,
 * которые адресуются всем кредитным специалистам, а не конкретному пользователю.
 */
public interface SpecialistDirectory {

    /** Идентификаторы учётных записей сотрудников; пустой список, если сотрудников нет. */
    List<Long> findUserIds();
}
