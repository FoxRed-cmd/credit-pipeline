/**
 * Ядро: пользователи, клиенты, сотрудники, заявка, статусы, история и анкета.
 *
 * <p>Ядро не знает о спутниках; зависимости идут только «спутник → core».
 */
@org.springframework.modulith.ApplicationModule(displayName = "Ядро", allowedDependencies = "api")
package ru.vivt.creditpipeline.core;
