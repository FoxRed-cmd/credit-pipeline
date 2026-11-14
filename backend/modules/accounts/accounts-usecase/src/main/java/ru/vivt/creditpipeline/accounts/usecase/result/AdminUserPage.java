package ru.vivt.creditpipeline.accounts.usecase.result;

import java.util.List;

/** Страница пользователей для админки; номера страниц начинаются с нуля. */
public record AdminUserPage(List<AdminUser> content, int page, int size, long totalElements, int totalPages) {}
