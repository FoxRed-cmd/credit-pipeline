package ru.vivt.creditpipeline.notifications.adapter.web;

import java.security.Principal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.applications.api.port.ApplicationVisibility;

/**
 * Аутентификация STOMP-сеанса по JWT из заголовка {@code CONNECT} и проверка доступа
 * к топику открытой карточки. Токен не берётся из URL: адрес соединения попадает в логи
 * прокси и историю браузера.
 */
@Component
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final Pattern APPLICATION_TOPIC = Pattern.compile("^/topic/applications/(\\d+)$");

    private final JwtDecoder jwtDecoder;
    private final JwtAuthenticationConverter jwtAuthenticationConverter;
    private final CurrentUserQuery currentUserQuery;
    private final ApplicationVisibility visibility;
    private final Map<String, StompPrincipal> sessionPrincipals = new ConcurrentHashMap<>();

    public StompAuthChannelInterceptor(
            JwtDecoder jwtDecoder,
            JwtAuthenticationConverter jwtAuthenticationConverter,
            CurrentUserQuery currentUserQuery,
            ApplicationVisibility visibility) {
        this.jwtDecoder = jwtDecoder;
        this.jwtAuthenticationConverter = jwtAuthenticationConverter;
        this.currentUserQuery = currentUserQuery;
        this.visibility = visibility;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }
        if (accessor.getCommand() == StompCommand.CONNECT) {
            authenticate(accessor);
        } else if (accessor.getCommand() == StompCommand.SUBSCRIBE) {
            authorizeSubscription(accessor);
        } else if (accessor.getCommand() == StompCommand.DISCONNECT) {
            sessionPrincipals.remove(accessor.getSessionId());
        }
        return message;
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        sessionPrincipals.remove(event.getSessionId());
    }

    private void authenticate(StompHeaderAccessor accessor) {
        String token = bearerToken(accessor);
        Jwt jwt;
        try {
            jwt = jwtDecoder.decode(token);
        } catch (JwtException exception) {
            throw new AccessDeniedException("Токен WebSocket недействителен", exception);
        }

        Authentication authentication = jwtAuthenticationConverter.convert(jwt);
        if (authentication == null) {
            throw new AccessDeniedException("В токене нет поддерживаемой роли");
        }

        SecurityContext previous = SecurityContextHolder.getContext();
        try {
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);
            CurrentUser user = currentUserQuery.requireCurrentUser();
            StompPrincipal principal = new StompPrincipal(user.id(), user.role().name());
            accessor.setUser(principal);
            String sessionId = accessor.getSessionId();
            if (sessionId != null) {
                sessionPrincipals.put(sessionId, principal);
            }
        } finally {
            SecurityContextHolder.setContext(previous);
        }
    }

    private String bearerToken(StompHeaderAccessor accessor) {
        String header = accessor.getFirstNativeHeader("Authorization");
        if (header == null) {
            header = accessor.getFirstNativeHeader("authorization");
        }
        if (header == null || !header.startsWith(BEARER_PREFIX) || header.length() == BEARER_PREFIX.length()) {
            throw new AccessDeniedException("Для WebSocket нужен заголовок Authorization: Bearer <JWT>");
        }
        return header.substring(BEARER_PREFIX.length()).trim();
    }

    private void authorizeSubscription(StompHeaderAccessor accessor) {
        StompPrincipal principal = principal(accessor);
        if (principal == null) {
            throw new AccessDeniedException("Подписка доступна только после аутентификации");
        }
        Matcher matcher = APPLICATION_TOPIC.matcher(accessor.getDestination() == null ? "" : accessor.getDestination());
        if (!matcher.matches()) {
            return;
        }
        long applicationId;
        try {
            applicationId = Long.parseLong(matcher.group(1));
        } catch (NumberFormatException exception) {
            throw new MessageDeliveryException("Некорректный идентификатор заявки в топике");
        }
        if (!visibility.isVisible(applicationId, principal.userId(), principal.role())) {
            throw new AccessDeniedException("Заявка %d недоступна для подписки".formatted(applicationId));
        }
    }

    private StompPrincipal principal(StompHeaderAccessor accessor) {
        Principal user = accessor.getUser();
        if (user instanceof StompPrincipal stompPrincipal) {
            return stompPrincipal;
        }
        String sessionId = accessor.getSessionId();
        return sessionId == null ? null : sessionPrincipals.get(sessionId);
    }
}
