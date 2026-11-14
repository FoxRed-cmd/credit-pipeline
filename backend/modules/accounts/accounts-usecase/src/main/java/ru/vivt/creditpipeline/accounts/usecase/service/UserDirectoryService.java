package ru.vivt.creditpipeline.accounts.usecase.service;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.UserSummary;
import ru.vivt.creditpipeline.accounts.api.port.UserDirectory;
import ru.vivt.creditpipeline.accounts.domain.model.User;
import ru.vivt.creditpipeline.accounts.usecase.port.out.UserRepository;

/** Справочник учётных записей: одиночные и пакетные чтения без N+1. */
@Service
@Transactional(readOnly = true)
public class UserDirectoryService implements UserDirectory {

    private final UserRepository users;

    public UserDirectoryService(UserRepository users) {
        this.users = users;
    }

    @Override
    public Optional<UserSummary> findById(Long id) {
        return id == null ? Optional.empty() : users.findById(id).map(UserDirectoryService::summary);
    }

    @Override
    public Optional<UserSummary> findByEmail(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        return users.findByEmail(email.trim()).map(UserDirectoryService::summary);
    }

    @Override
    public Map<Long, UserSummary> findAllByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        return users.findAllByIds(ids).stream().collect(Collectors.toMap(User::id, UserDirectoryService::summary));
    }

    private static UserSummary summary(User user) {
        return new UserSummary(user.id(), user.email());
    }
}
