package ru.vivt.creditpipeline.core.internal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.api.model.ApplicationDto;
import ru.vivt.creditpipeline.api.model.ApplicationStatus;
import ru.vivt.creditpipeline.api.model.CreateApplicationRequest;
import ru.vivt.creditpipeline.api.model.Role;
import ru.vivt.creditpipeline.core.CreditApplicationService;
import ru.vivt.creditpipeline.core.FieldValidationException;
import ru.vivt.creditpipeline.core.MeService;
import ru.vivt.creditpipeline.core.ProfileRequiredException;
import ru.vivt.creditpipeline.core.UserAccount;
import ru.vivt.creditpipeline.core.entity.ClientEntity;
import ru.vivt.creditpipeline.core.entity.CreditApplicationEntity;
import ru.vivt.creditpipeline.core.mapper.CreditApplicationMapper;
import ru.vivt.creditpipeline.core.repository.ClientRepository;
import ru.vivt.creditpipeline.core.repository.CreditApplicationRepository;

@Service
@Transactional
class CreditApplicationServiceImpl implements CreditApplicationService {

    private final MeService meService;
    private final ClientRepository clients;
    private final CreditApplicationRepository applications;
    private final CreditApplicationMapper mapper;
    private final ApplicationNumberGenerator numbers;
    private final ApplicationRequestValidator validator;
    private final Clock clock;

    CreditApplicationServiceImpl(
            MeService meService,
            ClientRepository clients,
            CreditApplicationRepository applications,
            CreditApplicationMapper mapper,
            ApplicationNumberGenerator numbers,
            ApplicationRequestValidator validator,
            Clock clock) {
        this.meService = meService;
        this.clients = clients;
        this.applications = applications;
        this.mapper = mapper;
        this.numbers = numbers;
        this.validator = validator;
        this.clock = clock;
    }

    @Override
    public ApplicationDto createApplication(CreateApplicationRequest request) {
        UserAccount account = meService.requireCurrentUser();
        if (account.role() != Role.CLIENT) {
            throw new AccessDeniedException("Создавать заявки может только клиент");
        }

        Map<String, String> errors = validator.validate(request);
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }

        ClientEntity client = clients.findByUserId(account.id()).orElseThrow(ProfileRequiredException::new);
        CreditApplicationEntity application = new CreditApplicationEntity(
                numbers.next(),
                client,
                BigDecimal.valueOf(request.getAmount()).setScale(2, RoundingMode.HALF_UP),
                request.getTermMonths(),
                request.getPurpose().trim(),
                ApplicationStatus.DRAFT,
                OffsetDateTime.now(clock));

        return mapper.toDto(applications.saveAndFlush(application));
    }
}
