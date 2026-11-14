package ru.vivt.creditpipeline.identity.adapter.persistence.mapper;

import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.identity.adapter.persistence.entity.IdentityVerificationEntity;
import ru.vivt.creditpipeline.identity.domain.model.IdentityVerification;

/** Явный маппинг: у доменной записи есть поведение, которое MapStruct принимает за свойство. */
@Component
public class IdentityVerificationPersistenceMapper {

    public IdentityVerification toDomain(IdentityVerificationEntity entity) {
        return new IdentityVerification(
                entity.getId(),
                entity.getClientId(),
                entity.getApplicationId(),
                entity.getChannel(),
                entity.getCodeHash(),
                entity.getSalt(),
                entity.getStatus(),
                entity.getAttempts(),
                entity.getSentAt(),
                entity.getExpiresAt(),
                entity.getConfirmedAt(),
                entity.getValidUntil(),
                entity.getIp());
    }
}
