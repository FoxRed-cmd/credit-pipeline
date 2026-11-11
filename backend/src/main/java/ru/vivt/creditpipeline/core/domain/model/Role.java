package ru.vivt.creditpipeline.core.domain.model;

/** Роль пользователя в домене; контракт API мапится на неё в web-адаптере. */
public enum Role {
    CLIENT,
    OFFICER,
    ADMIN
}
