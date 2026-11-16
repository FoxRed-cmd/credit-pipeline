package ru.vivt.creditpipeline.notifications.adapter.persistence.mapper;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.notifications.adapter.persistence.entity.TransactionalEmailEntity;
import ru.vivt.creditpipeline.notifications.domain.model.TransactionalEmail;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * Переводит задание транзакционного письма в сущность и обратно. Переменные шаблона
 * хранятся JSON-текстом, поэтому маппер делает это сам, а не MapStruct: пара строк
 * сериализации читается проще, чем кастомный метод в интерфейсе.
 */
@Component
public class TransactionalEmailPersistenceMapper {

    private static final TypeReference<Map<String, String>> PARAMETERS = new TypeReference<>() {};

    private final ObjectMapper objectMapper;

    public TransactionalEmailPersistenceMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public TransactionalEmailEntity toEntity(TransactionalEmail email) {
        return new TransactionalEmailEntity(
                email.id(),
                email.recipient(),
                email.template(),
                objectMapper.writeValueAsString(new LinkedHashMap<>(email.parameters())),
                email.status(),
                email.attempts(),
                email.nextAttemptAt(),
                email.lastError(),
                email.sentAt(),
                email.createdAt());
    }

    public TransactionalEmail toDomain(TransactionalEmailEntity entity) {
        return new TransactionalEmail(
                entity.getId(),
                entity.getRecipient(),
                entity.getTemplate(),
                readParameters(entity.getParameters()),
                entity.getStatus(),
                entity.getAttempts(),
                entity.getNextAttemptAt(),
                entity.getLastError(),
                entity.getSentAt(),
                entity.getCreatedAt());
    }

    private Map<String, String> readParameters(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        return Map.copyOf(objectMapper.readValue(json, PARAMETERS));
    }
}
