package ru.vivt.creditpipeline.notifications.usecase.result;

import java.util.List;

/** Страница доставок для админки; новые сверху, как остальные списки API. */
public record DeliveryPage(List<DeliveryView> content, int page, int size, long totalElements, int totalPages) {}
