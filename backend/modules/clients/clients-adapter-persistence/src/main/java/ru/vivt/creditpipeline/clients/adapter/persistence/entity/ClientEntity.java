package ru.vivt.creditpipeline.clients.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Профиль клиента — физического лица. {@code user_id} — идентификатор учётной записи
 * из соседней схемы, без JPA-связи (ADR 0017).
 */
@Entity
@Table(schema = "clients", name = "clients")
public class ClientEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "middle_name", length = 100)
    private String middleName;

    @Column(name = "birth_date", nullable = false)
    private LocalDate birthDate;

    @Column(nullable = false, length = 20)
    private String phone;

    @Column(name = "passport_series", nullable = false, length = 4)
    private String passportSeries;

    @Column(name = "passport_number", nullable = false, length = 6)
    private String passportNumber;

    @Column(name = "documents_verified_at")
    private OffsetDateTime documentsVerifiedAt;

    /** Когда клиент последний раз менял набор документов (ADR 0024). */
    @Column(name = "documents_changed_at")
    private OffsetDateTime documentsChangedAt;

    @Column(name = "profile_locked_at")
    private OffsetDateTime profileLockedAt;

    protected ClientEntity() {}

    public ClientEntity(Long userId) {
        this.userId = userId;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getMiddleName() {
        return middleName;
    }

    public void setMiddleName(String middleName) {
        this.middleName = middleName;
    }

    public LocalDate getBirthDate() {
        return birthDate;
    }

    public void setBirthDate(LocalDate birthDate) {
        this.birthDate = birthDate;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getPassportSeries() {
        return passportSeries;
    }

    public void setPassportSeries(String passportSeries) {
        this.passportSeries = passportSeries;
    }

    public String getPassportNumber() {
        return passportNumber;
    }

    public void setPassportNumber(String passportNumber) {
        this.passportNumber = passportNumber;
    }

    public OffsetDateTime getDocumentsVerifiedAt() {
        return documentsVerifiedAt;
    }

    public void setDocumentsVerifiedAt(OffsetDateTime documentsVerifiedAt) {
        this.documentsVerifiedAt = documentsVerifiedAt;
    }

    public OffsetDateTime getDocumentsChangedAt() {
        return documentsChangedAt;
    }

    public void setDocumentsChangedAt(OffsetDateTime documentsChangedAt) {
        this.documentsChangedAt = documentsChangedAt;
    }

    public OffsetDateTime getProfileLockedAt() {
        return profileLockedAt;
    }

    public void setProfileLockedAt(OffsetDateTime profileLockedAt) {
        this.profileLockedAt = profileLockedAt;
    }
}
