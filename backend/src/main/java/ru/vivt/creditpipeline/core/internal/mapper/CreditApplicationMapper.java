package ru.vivt.creditpipeline.core.internal.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.api.model.ApplicationCardDto;
import ru.vivt.creditpipeline.api.model.ApplicationDto;
import ru.vivt.creditpipeline.api.model.ApplicationListItemDto;
import ru.vivt.creditpipeline.api.model.ClientDto;
import ru.vivt.creditpipeline.api.model.StatusChangeDto;
import ru.vivt.creditpipeline.core.internal.entity.ApplicationStatusHistoryEntity;
import ru.vivt.creditpipeline.core.internal.entity.ClientEntity;
import ru.vivt.creditpipeline.core.internal.entity.CreditApplicationEntity;
import ru.vivt.creditpipeline.core.internal.entity.UserEntity;
import ru.vivt.creditpipeline.core.internal.util.PassportMasker;

@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        nullValuePropertyMappingStrategy = org.mapstruct.NullValuePropertyMappingStrategy.IGNORE)
public interface CreditApplicationMapper {

    ApplicationDto toDto(CreditApplicationEntity entity);

    @Mapping(target = "clientName", source = "client", qualifiedByName = "clientFullName")
    @Mapping(target = "score", source = "currentScore")
    ApplicationListItemDto toListItem(CreditApplicationEntity entity);

    @Mapping(target = "fullName", source = ".", qualifiedByName = "clientFullName")
    @Mapping(target = "passportMasked", source = "passportNumber", qualifiedByName = "maskedPassport")
    @Mapping(target = "email", source = "user.email")
    ClientDto toClientDto(ClientEntity client);

    @Mapping(target = "from", source = "fromStatus")
    @Mapping(target = "to", source = "toStatus")
    @Mapping(target = "changedBy", source = "changedBy", qualifiedByName = "userEmail")
    StatusChangeDto toStatusChange(ApplicationStatusHistoryEntity entity);

    /**
     * Базовая часть карточки; анкета, скоринг, история и доступные действия агрегируются
     * сервисом, потому что берутся из разных таблиц и зависят от роли.
     */
    @Mapping(target = "profile", ignore = true)
    @Mapping(target = "latestScoring", ignore = true)
    @Mapping(target = "decision", ignore = true)
    @Mapping(target = "identityVerification", ignore = true)
    @Mapping(target = "contract", ignore = true)
    @Mapping(target = "documents", ignore = true)
    @Mapping(target = "history", ignore = true)
    @Mapping(target = "allowedOperations", ignore = true)
    ApplicationCardDto toCard(CreditApplicationEntity entity);

    @Named("clientFullName")
    default String clientFullName(ClientEntity client) {
        return client.fullName();
    }

    @Named("maskedPassport")
    default String maskedPassport(String passportNumber) {
        return PassportMasker.mask(passportNumber);
    }

    @Named("userEmail")
    default String userEmail(UserEntity user) {
        return user == null ? null : user.getEmail();
    }
}
