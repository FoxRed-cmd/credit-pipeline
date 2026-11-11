package ru.vivt.creditpipeline.core.domain.model;

/** Профиль сотрудника банка. */
public record Employee(
        Long id,
        User user,
        String lastName,
        String firstName,
        String middleName,
        String position) {

    public String fullName() {
        StringBuilder name = new StringBuilder(lastName).append(' ').append(firstName);
        if (middleName != null && !middleName.isBlank()) {
            name.append(' ').append(middleName);
        }
        return name.toString();
    }
}
