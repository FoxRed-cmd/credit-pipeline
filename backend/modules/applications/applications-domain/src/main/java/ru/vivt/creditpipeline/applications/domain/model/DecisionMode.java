package ru.vivt.creditpipeline.applications.domain.model;

/**
 * Способ принятия кредитного решения по заявке: правила конвейера или кредитный
 * специалист. Снимок хранится в заявке, чтобы реестр фильтровал по нему без обращения
 * к схеме решений.
 */
public enum DecisionMode {
    AUTO,
    MANUAL
}
