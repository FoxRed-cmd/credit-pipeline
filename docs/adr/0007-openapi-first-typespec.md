# OpenAPI-first: TypeSpec как источник контракта

Контракт API пишется на TypeSpec (`api/tsp/`), эмиттер `@typespec/openapi3` с
`openapi-versions: 3.0.0` выдаёт `api/openapi.yaml`. Спека коммитится. Из неё генерируются
Java-интерфейсы и модели (`openapi-generator-maven-plugin`, генератор `spring`,
`interfaceOnly=true`, `useSpringBoot3=true`, `openApiNullable=false`) и TypeScript-клиент
(`typescript-fetch`). Swagger UI отдаёт тот же файл спеки, а не собирает её из аннотаций.

Альтернативы: писать YAML руками (работает, но модели дублируются и легко расходятся),
генерировать спеку из кода springdoc (тогда контракт — следствие реализации, а не
требование). TypeSpec выбран ради переиспользуемых моделей и проверяемой связи
«контракт → код», что даёт материал в раздел 6 ПЗ.

Предосторожности: версия OpenAPI зафиксирована на 3.0, потому что `openapi-generator`
поддерживает 3.1 частично; сгенерированная спека коммитится, чтобы сборка Java не зависела
от `tsp compile`; расхождение ловится проверкой `npm run spec:check`.
