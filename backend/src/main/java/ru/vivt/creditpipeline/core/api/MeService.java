package ru.vivt.creditpipeline.core.api;

import ru.vivt.creditpipeline.api.model.ClientProfileDto;
import ru.vivt.creditpipeline.api.model.MeDto;

/**
 * Текущий пользователь и профиль клиента.
 *
 * <p>Строка {@code users} создаётся при первом обращении, поэтому остальные модули
 * получают идентификатор пользователя только через этот сервис.
 */
public interface MeService {

    /** «Кто я»: email, роль и связанный профиль клиента или сотрудника. */
    MeDto currentUser();

    /** Создать или обновить профиль клиента; доступно только роли {@code CLIENT}. */
    ClientProfileDto updateMyProfile(ClientProfileDto request);

    /** Текущий пользователь с гарантированно созданной строкой {@code users}. */
    UserAccount requireCurrentUser();
}
