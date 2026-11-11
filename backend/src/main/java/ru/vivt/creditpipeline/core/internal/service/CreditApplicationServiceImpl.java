package ru.vivt.creditpipeline.core.internal.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.api.model.ApplicationCardDto;
import ru.vivt.creditpipeline.api.model.ApplicationDto;
import ru.vivt.creditpipeline.api.model.ApplicationListItemDto;
import ru.vivt.creditpipeline.api.model.ApplicationStatus;
import ru.vivt.creditpipeline.api.model.ApplicationsListApplications200Response;
import ru.vivt.creditpipeline.api.model.BorrowerProfileDto;
import ru.vivt.creditpipeline.api.model.CreateApplicationRequest;
import ru.vivt.creditpipeline.api.model.Role;
import ru.vivt.creditpipeline.api.model.StatusChangeDto;
import ru.vivt.creditpipeline.api.model.UpdateApplicationRequest;
import ru.vivt.creditpipeline.api.model.UpsertBorrowerProfileRequest;
import ru.vivt.creditpipeline.core.api.CreditApplicationService;
import ru.vivt.creditpipeline.core.api.MeService;
import ru.vivt.creditpipeline.core.api.UserAccount;
import ru.vivt.creditpipeline.core.error.ApplicationNotFoundException;
import ru.vivt.creditpipeline.core.error.BorrowerProfileRequiredException;
import ru.vivt.creditpipeline.core.error.FieldValidationException;
import ru.vivt.creditpipeline.core.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.core.error.ProfileRequiredException;
import ru.vivt.creditpipeline.core.internal.entity.ApplicationStatusHistoryEntity;
import ru.vivt.creditpipeline.core.internal.entity.BorrowerProfileEntity;
import ru.vivt.creditpipeline.core.internal.entity.ClientEntity;
import ru.vivt.creditpipeline.core.internal.entity.CreditApplicationEntity;
import ru.vivt.creditpipeline.core.internal.mapper.BorrowerProfileMapper;
import ru.vivt.creditpipeline.core.internal.mapper.CreditApplicationMapper;
import ru.vivt.creditpipeline.core.internal.numbering.ApplicationNumberGenerator;
import ru.vivt.creditpipeline.core.internal.repository.ApplicationStatusHistoryRepository;
import ru.vivt.creditpipeline.core.internal.repository.BorrowerProfileRepository;
import ru.vivt.creditpipeline.core.internal.repository.ClientRepository;
import ru.vivt.creditpipeline.core.internal.repository.CreditApplicationRepository;
import ru.vivt.creditpipeline.core.internal.repository.UserRepository;
import ru.vivt.creditpipeline.core.internal.status.ApplicationEvent;
import ru.vivt.creditpipeline.core.internal.status.ApplicationTransitions;
import ru.vivt.creditpipeline.core.internal.validation.ApplicationRequestValidator;
import ru.vivt.creditpipeline.core.internal.validation.BorrowerProfileRequestValidator;

@Service
@Transactional
public class CreditApplicationServiceImpl implements CreditApplicationService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final List<ApplicationStatus> EXCEPTIONS =
            List.of(ApplicationStatus.UNDER_REVIEW, ApplicationStatus.NEEDS_DOCUMENTS);

    private final MeService meService;
    private final ClientRepository clients;
    private final UserRepository users;
    private final CreditApplicationRepository applications;
    private final BorrowerProfileRepository borrowerProfiles;
    private final ApplicationStatusHistoryRepository history;
    private final CreditApplicationMapper mapper;
    private final BorrowerProfileMapper borrowerProfileMapper;
    private final ApplicationNumberGenerator numbers;
    private final ApplicationRequestValidator validator;
    private final BorrowerProfileRequestValidator borrowerProfileValidator;
    private final Clock clock;

    public CreditApplicationServiceImpl(
            MeService meService,
            ClientRepository clients,
            UserRepository users,
            CreditApplicationRepository applications,
            BorrowerProfileRepository borrowerProfiles,
            ApplicationStatusHistoryRepository history,
            CreditApplicationMapper mapper,
            BorrowerProfileMapper borrowerProfileMapper,
            ApplicationNumberGenerator numbers,
            ApplicationRequestValidator validator,
            BorrowerProfileRequestValidator borrowerProfileValidator,
            Clock clock) {
        this.meService = meService;
        this.clients = clients;
        this.users = users;
        this.applications = applications;
        this.borrowerProfiles = borrowerProfiles;
        this.history = history;
        this.mapper = mapper;
        this.borrowerProfileMapper = borrowerProfileMapper;
        this.numbers = numbers;
        this.validator = validator;
        this.borrowerProfileValidator = borrowerProfileValidator;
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
        OffsetDateTime now = OffsetDateTime.now(clock);
        CreditApplicationEntity application = new CreditApplicationEntity(
                numbers.next(),
                client,
                money(request.getAmount()),
                request.getTermMonths(),
                request.getPurpose().trim(),
                ApplicationStatus.DRAFT,
                now);

        CreditApplicationEntity saved = applications.saveAndFlush(application);
        writeHistory(saved, null, ApplicationStatus.DRAFT, "created", null, account);
        return mapper.toDto(saved);
    }

    @Override
    public ApplicationsListApplications200Response listApplications(
            int page, int size, String sort, String scope, ApplicationStatus status) {
        UserAccount account = meService.requireCurrentUser();
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        PageRequest pageable = PageRequest.of(safePage, safeSize, parseSort(sort));

        Page<CreditApplicationEntity> result =
                applications.findAll(listSpecification(account, scope, status), pageable);
        List<ApplicationListItemDto> content =
                result.getContent().stream().map(this::toListItem).toList();

        return new ApplicationsListApplications200Response(
                content, safePage, safeSize, result.getTotalElements(), result.getTotalPages());
    }

    @Override
    public ApplicationCardDto getApplication(long id) {
        UserAccount account = meService.requireCurrentUser();
        CreditApplicationEntity application = requireVisible(id, account);
        return toCard(application, account);
    }

    @Override
    public ApplicationDto updateApplication(long id, UpdateApplicationRequest request) {
        UserAccount account = meService.requireCurrentUser();
        CreditApplicationEntity application = requireOwned(id, account);
        if (application.getStatus() != ApplicationStatus.DRAFT) {
            throw new InvalidStatusTransitionException("Редактировать можно только черновик заявки");
        }

        Map<String, String> errors = validator.validate(request);
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }

        application.updateTerms(
                money(request.getAmount()),
                request.getTermMonths(),
                request.getPurpose().trim(),
                OffsetDateTime.now(clock));
        return mapper.toDto(applications.saveAndFlush(application));
    }

    @Override
    public BorrowerProfileDto upsertBorrowerProfile(long id, UpsertBorrowerProfileRequest request) {
        UserAccount account = meService.requireCurrentUser();
        CreditApplicationEntity application = requireOwned(id, account);
        if (application.getStatus() != ApplicationStatus.DRAFT) {
            throw new InvalidStatusTransitionException("Анкету можно заполнить только в черновике заявки");
        }

        Map<String, String> errors = borrowerProfileValidator.validate(request);
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }

        boolean unemployed = request.getEmploymentType() == ru.vivt.creditpipeline.api.model.EmploymentType.UNEMPLOYED;
        BigDecimal monthlyIncome = money(request.getMonthlyIncome());
        LocalDate employmentStartDate = unemployed ? null : request.getEmploymentStartDate();
        BigDecimal existingPayments = money(request.getExistingMonthlyPayments());

        BorrowerProfileEntity profile = borrowerProfiles
                .findByApplicationId(id)
                .map(existing -> {
                    existing.update(
                            monthlyIncome,
                            request.getIncomeConfirmation(),
                            request.getEmploymentType(),
                            employmentStartDate,
                            existingPayments);
                    return existing;
                })
                .orElseGet(() -> new BorrowerProfileEntity(
                        application,
                        monthlyIncome,
                        request.getIncomeConfirmation(),
                        request.getEmploymentType(),
                        employmentStartDate,
                        existingPayments,
                        OffsetDateTime.now(clock)));
        return borrowerProfileMapper.toDto(borrowerProfiles.saveAndFlush(profile));
    }

    @Override
    public ApplicationDto submitApplication(long id) {
        UserAccount account = meService.requireCurrentUser();
        CreditApplicationEntity application = requireOwned(id, account);

        ApplicationStatus from = application.getStatus();
        ApplicationStatus target = ApplicationTransitions.byUser(from, ApplicationEvent.SUBMIT, account.role());

        if (clients.findByUserId(account.id()).isEmpty()) {
            throw new ProfileRequiredException();
        }
        if (borrowerProfiles.findByApplicationId(id).isEmpty()) {
            throw new BorrowerProfileRequiredException();
        }

        OffsetDateTime now = OffsetDateTime.now(clock);
        application.changeStatus(target, now);
        applications.saveAndFlush(application);
        writeHistory(application, from, target, ApplicationEvent.SUBMIT.code(), null, account);
        return mapper.toDto(application);
    }

    private Specification<CreditApplicationEntity> listSpecification(
            UserAccount account, String scope, ApplicationStatus status) {
        Specification<CreditApplicationEntity> spec = (root, query, builder) -> builder.conjunction();

        if (account.role() == Role.CLIENT) {
            spec = spec.and((root, query, builder) ->
                    builder.equal(root.join("client").join("user").get("id"), account.id()));
        } else {
            spec = spec.and((root, query, builder) -> builder.notEqual(root.get("status"), ApplicationStatus.DRAFT));
            if (account.role() == Role.OFFICER && !"all".equalsIgnoreCase(scope)) {
                spec = spec.and((root, query, builder) -> root.get("status").in(EXCEPTIONS));
            }
        }

        if (status != null) {
            spec = spec.and((root, query, builder) -> builder.equal(root.get("status"), status));
        }
        return spec;
    }

    private ApplicationListItemDto toListItem(CreditApplicationEntity application) {
        return mapper.toListItem(application);
    }

    private ApplicationCardDto toCard(CreditApplicationEntity application, UserAccount account) {
        BorrowerProfileEntity profile =
                borrowerProfiles.findByApplicationId(application.getId()).orElse(null);
        List<StatusChangeDto> changes =
                history.findByApplicationIdOrderByChangedAtAscIdAsc(application.getId()).stream()
                        .map(mapper::toStatusChange)
                        .toList();

        ApplicationCardDto card = mapper.toCard(application);
        card.setHistory(changes);
        card.setAllowedOperations(allowedOperations(application, account.role(), profile != null));
        if (profile != null) {
            card.setProfile(borrowerProfileMapper.toDto(profile));
        }
        return card;
    }

    /**
     * Что доступно текущей роли прямо сейчас. Фронтенд рисует кнопки из этого списка и не
     * дублирует таблицу переходов.
     */
    private List<String> allowedOperations(CreditApplicationEntity application, Role role, boolean hasBorrowerProfile) {
        if (role != Role.CLIENT || application.getStatus() != ApplicationStatus.DRAFT) {
            return List.of();
        }
        List<String> operations = new ArrayList<>();
        operations.add("editProfile");
        if (hasBorrowerProfile) {
            operations.add("submit");
        }
        return List.copyOf(operations);
    }

    /** Заявка видна владельцу всегда, сотрудникам — только вне DRAFT. */
    private CreditApplicationEntity requireVisible(long id, UserAccount account) {
        CreditApplicationEntity application = applications.findById(id).orElseThrow(ApplicationNotFoundException::new);
        if (account.role() == Role.CLIENT) {
            if (!owns(application, account)) {
                throw new ApplicationNotFoundException();
            }
        } else if (application.getStatus() == ApplicationStatus.DRAFT) {
            throw new ApplicationNotFoundException();
        }
        return application;
    }

    private CreditApplicationEntity requireOwned(long id, UserAccount account) {
        CreditApplicationEntity application = applications.findById(id).orElseThrow(ApplicationNotFoundException::new);
        if (!owns(application, account)) {
            throw new ApplicationNotFoundException();
        }
        return application;
    }

    private static boolean owns(CreditApplicationEntity application, UserAccount account) {
        return application.getClient().getUser().getId().equals(account.id());
    }

    private void writeHistory(
            CreditApplicationEntity application,
            ApplicationStatus from,
            ApplicationStatus to,
            String event,
            String comment,
            UserAccount account) {
        history.save(new ApplicationStatusHistoryEntity(
                application,
                from,
                to,
                event,
                comment,
                users.getReferenceById(account.id()),
                OffsetDateTime.now(clock)));
    }

    private static Sort parseSort(String sort) {
        String[] parts = sort == null ? new String[0] : sort.split(",");
        String property = parts.length == 0 ? "createdAt" : parts[0].trim();
        property = switch (property) {
            case "createdAt", "updatedAt", "decidedAt", "amount", "status", "number" -> property;
            default -> "createdAt";
        };
        Sort.Direction direction =
                parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim()) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return Sort.by(direction, property);
    }

    private static BigDecimal money(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }
}
