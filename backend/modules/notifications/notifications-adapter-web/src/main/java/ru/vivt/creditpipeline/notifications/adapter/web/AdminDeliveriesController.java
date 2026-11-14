package ru.vivt.creditpipeline.notifications.adapter.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.api.AdminDeliveriesApi;
import ru.vivt.creditpipeline.api.model.AdminDeliveriesListDeliveries200Response;
import ru.vivt.creditpipeline.api.model.DeliveryDto;
import ru.vivt.creditpipeline.api.model.DeliveryStatus;
import ru.vivt.creditpipeline.notifications.adapter.web.mapper.DeliveryWebMapper;
import ru.vivt.creditpipeline.notifications.usecase.port.in.ListDeliveries;
import ru.vivt.creditpipeline.notifications.usecase.port.in.RetryDelivery;
import ru.vivt.creditpipeline.notifications.usecase.result.DeliveryPage;

/** Админский просмотр почтового outbox и ручной повтор. */
@RestController
public class AdminDeliveriesController implements AdminDeliveriesApi {

    private final ListDeliveries listDeliveries;
    private final RetryDelivery retryDelivery;
    private final DeliveryWebMapper mapper;

    public AdminDeliveriesController(
            ListDeliveries listDeliveries, RetryDelivery retryDelivery, DeliveryWebMapper mapper) {
        this.listDeliveries = listDeliveries;
        this.retryDelivery = retryDelivery;
        this.mapper = mapper;
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AdminDeliveriesListDeliveries200Response> adminDeliveriesListDeliveries(
            Integer page, Integer size, DeliveryStatus status) {
        DeliveryPage result =
                listDeliveries.list(mapper.toDomain(status), page == null ? 0 : page, size == null ? 20 : size);
        return ResponseEntity.ok(new AdminDeliveriesListDeliveries200Response(
                result.content().stream().map(mapper::toDto).toList(),
                result.page(),
                result.size(),
                result.totalElements(),
                result.totalPages()));
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<DeliveryDto> adminDeliveriesRetryDelivery(Long id) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(mapper.toDto(retryDelivery.retry(id)));
    }
}
