package ru.vivt.creditpipeline.notifications.adapter.web;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.api.NotificationsApi;
import ru.vivt.creditpipeline.api.model.NotificationsListNotifications200Response;
import ru.vivt.creditpipeline.notifications.adapter.web.mapper.NotificationWebMapper;
import ru.vivt.creditpipeline.notifications.usecase.port.in.ListNotifications;
import ru.vivt.creditpipeline.notifications.usecase.port.in.MarkNotificationRead;
import ru.vivt.creditpipeline.notifications.usecase.result.NotificationPage;

/** Личные уведомления: REST — источник истины, сокет только просит перечитать список. */
@RestController
public class NotificationsController implements NotificationsApi {

    private final CurrentUserQuery currentUserQuery;
    private final ListNotifications listNotifications;
    private final MarkNotificationRead markNotificationRead;
    private final NotificationWebMapper mapper;

    public NotificationsController(
            CurrentUserQuery currentUserQuery,
            ListNotifications listNotifications,
            MarkNotificationRead markNotificationRead,
            NotificationWebMapper mapper) {
        this.currentUserQuery = currentUserQuery;
        this.listNotifications = listNotifications;
        this.markNotificationRead = markNotificationRead;
        this.mapper = mapper;
    }

    @Override
    @PreAuthorize("hasAnyRole('CLIENT', 'OFFICER', 'ADMIN')")
    public ResponseEntity<NotificationsListNotifications200Response> notificationsListNotifications(
            Integer page, Integer size) {
        CurrentUser user = currentUserQuery.requireCurrentUser();
        NotificationPage result = listNotifications.list(user.id(), page == null ? 0 : page, size == null ? 20 : size);
        return ResponseEntity.ok(new NotificationsListNotifications200Response(
                result.content().stream().map(mapper::toDto).toList(),
                result.page(),
                result.size(),
                result.totalElements(),
                result.totalPages()));
    }

    @Override
    @PreAuthorize("hasAnyRole('CLIENT', 'OFFICER', 'ADMIN')")
    public ResponseEntity<Void> notificationsMarkNotificationRead(Long id) {
        CurrentUser user = currentUserQuery.requireCurrentUser();
        markNotificationRead.markRead(user.id(), id);
        return ResponseEntity.noContent().build();
    }
}
