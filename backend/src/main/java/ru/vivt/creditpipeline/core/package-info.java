/**
 * Ядро: пользователи, клиенты, сотрудники, заявка, статусы, история и анкета.
 *
 * <p>Полная Clean/Hex-раскладка (ADR 0015):
 *
 * <ul>
 *   <li>{@code domain/} — модели и доменные правила без Spring, JPA и сгенерированных DTO;
 *   <li>{@code application/} — входные и выходные порты, команды, запросы, результаты
 *       и сценарии (один use case — один класс);
 *   <li>{@code adapter/} — web, безопасность и JPA, реализующие порты.
 * </ul>
 *
 * <p>Зависимости направлены внутрь: {@code adapter → application → domain}. Наружу открыты
 * только {@code api/} и {@code error/}; остальное скрыто Spring Modulith.
 *
 * <p>Ядро не знает о спутниках; зависимости идут только «спутник → core». Для карточки
 * заявки ядро объявляет порт {@code core.api.ApplicationDocumentsView}, а реализует его
 * модуль документов: компиляционной зависимости на него нет.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Ядро", allowedDependencies = "api")
package ru.vivt.creditpipeline.core;
