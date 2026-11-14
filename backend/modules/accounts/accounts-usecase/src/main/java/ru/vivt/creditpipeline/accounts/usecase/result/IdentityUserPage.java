package ru.vivt.creditpipeline.accounts.usecase.result;

import java.util.List;

/** Одна страница Keycloak-пользователей и общее число совпадений для пагинации. */
public record IdentityUserPage(List<IdentityUser> content, long totalElements) {}
