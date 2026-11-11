package ru.vivt.creditpipeline.clients.api.error;

/** У клиента нет профиля, поэтому создавать или отправлять заявку нельзя. */
public class ProfileRequiredException extends RuntimeException {

    public ProfileRequiredException() {
        super("Сначала заполните профиль клиента");
    }
}
