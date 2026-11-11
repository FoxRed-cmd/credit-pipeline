/**
 * Ядро: пользователи, клиенты, сотрудники, заявка, статусы, история и анкета.
 *
 * <p>Прототип полной гексагональной/чистой архитектуры: {@code domain/} — модель и правила,
 * {@code application/} — порты и сценарии, {@code adapter/} — web, безопасность и JPA.
 * Наружу открыты только {@code api/} и {@code error/}; остальное скрыто Spring Modulith.
 *
 * <p>Ядро не знает о спутниках; зависимости идут только «спутник → core».
 */
@org.springframework.modulith.ApplicationModule(displayName = "Ядро", allowedDependencies = "api")
package ru.vivt.creditpipeline.core;
