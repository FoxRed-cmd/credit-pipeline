package ru.vivt.creditpipeline.core.internal.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.api.model.ClientProfileDto;
import ru.vivt.creditpipeline.api.model.MeDto;
import ru.vivt.creditpipeline.api.model.Role;
import ru.vivt.creditpipeline.core.api.MeService;
import ru.vivt.creditpipeline.core.api.UserAccount;
import ru.vivt.creditpipeline.core.error.FieldValidationException;
import ru.vivt.creditpipeline.core.internal.entity.ClientEntity;
import ru.vivt.creditpipeline.core.internal.entity.UserEntity;
import ru.vivt.creditpipeline.core.internal.mapper.ClientProfileMapper;
import ru.vivt.creditpipeline.core.internal.mapper.EmployeeProfileMapper;
import ru.vivt.creditpipeline.core.internal.repository.ClientRepository;
import ru.vivt.creditpipeline.core.internal.repository.EmployeeRepository;
import ru.vivt.creditpipeline.core.internal.repository.UserRepository;
import ru.vivt.creditpipeline.core.internal.security.JwtUserReader;
import ru.vivt.creditpipeline.core.internal.security.TokenUser;
import ru.vivt.creditpipeline.core.internal.validation.ProfileRequestValidator;

@Service
@Transactional
public class MeServiceImpl implements MeService {

    private final UserRepository users;
    private final ClientRepository clients;
    private final EmployeeRepository employees;
    private final ClientProfileMapper clientMapper;
    private final EmployeeProfileMapper employeeMapper;
    private final JwtUserReader jwtUserReader;
    private final ProfileRequestValidator validator;
    private final Clock clock;

    public MeServiceImpl(
            UserRepository users,
            ClientRepository clients,
            EmployeeRepository employees,
            ClientProfileMapper clientMapper,
            EmployeeProfileMapper employeeMapper,
            JwtUserReader jwtUserReader,
            ProfileRequestValidator validator,
            Clock clock) {
        this.users = users;
        this.clients = clients;
        this.employees = employees;
        this.clientMapper = clientMapper;
        this.employeeMapper = employeeMapper;
        this.jwtUserReader = jwtUserReader;
        this.validator = validator;
        this.clock = clock;
    }

    @Override
    public MeDto currentUser() {
        UserAccount account = requireCurrentUser();
        MeDto dto = new MeDto(account.email(), account.role()).id(account.id());

        if (account.role() == Role.CLIENT) {
            clients.findByUserId(account.id()).ifPresent(client -> dto.clientProfile(clientMapper.toDto(client)));
        } else {
            employees
                    .findByUserId(account.id())
                    .ifPresent(employee -> dto.employeeProfile(employeeMapper.toDto(employee)));
        }
        return dto;
    }

    @Override
    public ClientProfileDto updateMyProfile(ClientProfileDto request) {
        UserAccount account = requireCurrentUser();
        if (account.role() != Role.CLIENT) {
            throw new AccessDeniedException("Профиль клиента доступен только роли CLIENT");
        }

        Map<String, String> errors = validator.validate(request);
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }

        ClientProfileDto normalized = normalized(request);
        ClientEntity client = clients.findByUserId(account.id()).orElse(null);
        assertPassportIsFree(normalized, client);

        if (client == null) {
            client = new ClientEntity(users.getReferenceById(account.id()));
        }
        clientMapper.updateEntity(normalized, client);
        return clientMapper.toDto(clients.saveAndFlush(client));
    }

    @Override
    public UserAccount requireCurrentUser() {
        TokenUser tokenUser = jwtUserReader.read();
        UserEntity user = users.findByKeycloakId(tokenUser.keycloakId()).orElseGet(() -> {
            users.insertIfAbsent(tokenUser.keycloakId(), tokenUser.email(), OffsetDateTime.now(clock));
            return users.findByKeycloakId(tokenUser.keycloakId())
                    .orElseThrow(() -> new IllegalStateException("Не удалось создать пользователя"));
        });
        syncEmail(user, tokenUser.email());
        return new UserAccount(user.getId(), user.getEmail(), tokenUser.role());
    }

    /** Email в Keycloak мог измениться; не перезаписываем чужую учётку при конфликте. */
    private void syncEmail(UserEntity user, String tokenEmail) {
        if (user.getEmail().equals(tokenEmail)) {
            return;
        }
        boolean takenByAnother = users.findByEmail(tokenEmail)
                .filter(other -> !other.getId().equals(user.getId()))
                .isPresent();
        if (!takenByAnother) {
            user.setEmail(tokenEmail);
        }
    }

    private void assertPassportIsFree(ClientProfileDto request, ClientEntity current) {
        clients.findByPassportSeriesAndPassportNumber(request.getPassportSeries(), request.getPassportNumber())
                .filter(other -> current == null || !other.getId().equals(current.getId()))
                .ifPresent(other -> {
                    throw new FieldValidationException(
                            Map.of("passportNumber", "Паспорт уже привязан к другому профилю"));
                });
    }

    private ClientProfileDto normalized(ClientProfileDto request) {
        return new ClientProfileDto(
                        request.getLastName().trim(),
                        request.getFirstName().trim(),
                        request.getBirthDate(),
                        request.getPhone().trim(),
                        request.getPassportSeries().trim(),
                        request.getPassportNumber().trim())
                .middleName(blankToNull(request.getMiddleName()));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
