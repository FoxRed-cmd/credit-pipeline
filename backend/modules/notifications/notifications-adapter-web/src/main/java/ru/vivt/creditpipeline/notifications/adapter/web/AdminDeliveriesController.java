package ru.vivt.creditpipeline.notifications.adapter.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.api.model.AdminListDeliveries200Response;
import ru.vivt.creditpipeline.api.model.DeliveryDto;
import ru.vivt.creditpipeline.notifications.adapter.web.mapper.DeliveryWebMapper;
import ru.vivt.creditpipeline.notifications.usecase.port.in.ListDeliveries;
import ru.vivt.creditpipeline.notifications.usecase.port.in.RetryDelivery;
import ru.vivt.creditpipeline.notifications.usecase.result.DeliveryPage;

/**
 * Админский просмотр почтового outbox и ручной повтор. Контроллер не реализует сгенерированный
 * {@code AdminApi}: тот объединяет пользователей, аудит и доставки, и его default-методы
 * вернули бы 501, а второй контроллер того же интерфейса дал бы конфликт маппингов.
 */
@RestController
public class AdminDeliveriesController {

    private final ListDeliveries listDeliveries;
    private final RetryDelivery retryDelivery;
    private final DeliveryWebMapper mapper;

    public AdminDeliveriesController(
            ListDeliveries listDeliveries, RetryDelivery retryDelivery, DeliveryWebMapper mapper) {
        this.listDeliveries = listDeliveries;
        this.retryDelivery = retryDelivery;
        this.mapper = mapper;
    }

    @GetMapping("/api/v1/admin/deliveries")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AdminListDeliveries200Response> list(
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        DeliveryPage result = listDeliveries.list(page, size);
        return ResponseEntity.ok(new AdminListDeliveries200Response(
                result.content().stream().map(mapper::toDto).toList(),
                result.page(),
                result.size(),
                result.totalElements(),
                result.totalPages()));
    }

    @PostMapping("/api/v1/admin/deliveries/{id}/retry")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<DeliveryDto> retry(@PathVariable long id) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(mapper.toDto(retryDelivery.retry(id)));
    }
}
