package ru.vivt.creditpipeline.core.error;

/** У клиента нет профиля, поэтому создавать или отправлять заявку нельзя. */
public class ProfileRequiredException extends RuntimeException {

    public ProfileRequiredException() {
        super("Сначала заполните профиль клиента");
    }
}
