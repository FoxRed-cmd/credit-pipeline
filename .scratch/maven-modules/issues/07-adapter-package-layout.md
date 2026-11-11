# 07: Разложить классы внутри сабмодулей по пакетам

**What to build:** внутри `*-adapter-persistence` и `*-adapter-web` классы перестают лежать
плоским списком. Сущности, Spring Data-репозитории, MapStruct-мапперы, реализации портов и
технические настройки получают собственные пакеты. Поведение, REST-контракт и Maven-границы
не меняются.

**Blocked by:** 06

**Status:** ready-for-agent

## Контекст

- Спека: `.scratch/maven-modules/spec.md`, шаг 6.
- Сейчас, например,
  `backend/modules/applications/applications-adapter-persistence/src/main/java/ru/vivt/creditpipeline/applications/adapter/persistence/`
  содержит в одном пакете `CreditApplicationEntity`, `CreditApplicationJpaRepository`,
  `CreditApplicationPersistenceMapper`, `CreditApplicationPersistenceAdapter` и
  `SequenceApplicationNumberGenerator`. То же в `accounts-`, `clients-`, `documents-`,
  `notifications-adapter-persistence` и в `*-adapter-web`.
- Пакеты `api`, `domain`, `usecase` уже разложены; проблема локальна для адаптеров и двух
  валидаторов в usecase.

## Целевая раскладка

Реализации портов остаются в корне адаптера — это и есть адаптер. Технические детали уходят
в подпакеты.

```
<module>-adapter-persistence/
└── adapter/persistence/
    ├── <Port>PersistenceAdapter.java      реализации usecase-портов
    ├── SequenceApplicationNumberGenerator.java   (applications)
    ├── entity/                            *Entity (JPA)
    ├── repository/                        *JpaRepository (Spring Data)
    └── mapper/                            *PersistenceMapper (MapStruct)

<module>-adapter-web/
└── adapter/web/
    ├── <X>Controller.java                 контроллеры
    └── mapper/                            *WebMapper

<module>-adapter-storage/
└── adapter/storage/
    ├── MinioDocumentStorage.java
    └── config/                            DocumentStorageProperties

<module>-adapter-security/
└── adapter/security/                      один класс — подпакет не нужен

<module>-adapter-event/
└── adapter/event/                         один класс — подпакет не нужен
```

Дополнительно привести usecase-валидаторы к одному месту:

- `clients-usecase`: `service/ProfileRequestValidator` → `usecase/validation/ProfileRequestValidator`;
- `documents-usecase`: `service/DocumentFileValidator` → `usecase/validation/DocumentFileValidator`
  (`ValidatedFile` остаётся в `usecase/result`, как результат проверки).

## План

- [ ] `accounts-adapter-persistence`: `entity/`, `repository/`, `mapper/`.
- [ ] `clients-adapter-persistence`: `entity/`, `repository/`, `mapper/`.
- [ ] `applications-adapter-persistence`: `entity/`, `repository/`, `mapper/`; генератор остаётся
      в корне адаптера рядом с адаптерами портов.
- [ ] `documents-adapter-persistence`: `entity/`, `repository/`, `mapper/`.
- [ ] `notifications-adapter-persistence`: `entity/`, `repository/`, `mapper/`.
- [ ] `accounts-`, `clients-`, `applications-`, `documents-adapter-web`: мапперы в `mapper/`.
- [ ] `documents-adapter-storage`: `DocumentStorageProperties` → `config/`.
- [ ] Валидаторы `clients`/`documents` → `usecase/validation/`.
- [ ] Обновить импорты, `package-info` при необходимости, ArchUnit-правила и фикстуры под новые
      пакеты (правила не ослаблять).
- [ ] Обновить README/диаграммы, если там перечислены внутренние пакеты адаптеров.
- [ ] Тесты, Spotless, `./scripts/check.sh`, `npm --prefix frontend run build`.

## Критерии приёмки

- В `adapter/persistence` не остаётся `*Entity`, `*JpaRepository`, `*PersistenceMapper` —
      они лежат в `entity/`, `repository/`, `mapper/`; реализации портов и генератор — в корне
      адаптера.
- В `adapter/web` контроллеры лежат в корне, мапперы — в `mapper/`.
- `DocumentStorageProperties` — в `adapter/storage/config`.
- Валидаторы usecase лежат в `usecase/validation`.
- Пакетные правила ArchUnit отражают новую раскладку; `ArchitectureRulesFailTest` не вакуумный.
- `./scripts/check.sh` зелёный; фронтенд собирается; REST-поведение и схемы БД не менялись.
