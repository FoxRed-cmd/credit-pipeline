FROM docker.io/library/maven:3.9.16-eclipse-temurin-25-noble AS build

WORKDIR /workspace

# Сначала только контракт, обёртка Maven и POM-ы всех модулей: слой с зависимостями
# переиспользуется, пока не меняются POM-ы, а правка Java-исходников его не сбрасывает.
COPY api api
COPY backend/pom.xml backend/pom.xml
COPY backend/mvnw backend/mvnw
COPY backend/.mvn backend/.mvn
COPY backend/app/pom.xml backend/app/pom.xml
COPY backend/contract/pom.xml backend/contract/pom.xml
COPY backend/shared-kernel/pom.xml backend/shared-kernel/pom.xml
COPY backend/modules/accounts/pom.xml backend/modules/accounts/pom.xml
COPY backend/modules/accounts/accounts-api/pom.xml backend/modules/accounts/accounts-api/pom.xml
COPY backend/modules/accounts/accounts-domain/pom.xml backend/modules/accounts/accounts-domain/pom.xml
COPY backend/modules/accounts/accounts-usecase/pom.xml backend/modules/accounts/accounts-usecase/pom.xml
COPY backend/modules/accounts/accounts-adapter-web/pom.xml backend/modules/accounts/accounts-adapter-web/pom.xml
COPY backend/modules/accounts/accounts-adapter-security/pom.xml backend/modules/accounts/accounts-adapter-security/pom.xml
COPY backend/modules/accounts/accounts-adapter-keycloak/pom.xml backend/modules/accounts/accounts-adapter-keycloak/pom.xml
COPY backend/modules/accounts/accounts-adapter-persistence/pom.xml backend/modules/accounts/accounts-adapter-persistence/pom.xml
COPY backend/modules/clients/pom.xml backend/modules/clients/pom.xml
COPY backend/modules/clients/clients-api/pom.xml backend/modules/clients/clients-api/pom.xml
COPY backend/modules/clients/clients-domain/pom.xml backend/modules/clients/clients-domain/pom.xml
COPY backend/modules/clients/clients-usecase/pom.xml backend/modules/clients/clients-usecase/pom.xml
COPY backend/modules/clients/clients-adapter-web/pom.xml backend/modules/clients/clients-adapter-web/pom.xml
COPY backend/modules/clients/clients-adapter-persistence/pom.xml backend/modules/clients/clients-adapter-persistence/pom.xml
COPY backend/modules/applications/pom.xml backend/modules/applications/pom.xml
COPY backend/modules/applications/applications-api/pom.xml backend/modules/applications/applications-api/pom.xml
COPY backend/modules/applications/applications-domain/pom.xml backend/modules/applications/applications-domain/pom.xml
COPY backend/modules/applications/applications-usecase/pom.xml backend/modules/applications/applications-usecase/pom.xml
COPY backend/modules/applications/applications-adapter-web/pom.xml backend/modules/applications/applications-adapter-web/pom.xml
COPY backend/modules/applications/applications-adapter-persistence/pom.xml backend/modules/applications/applications-adapter-persistence/pom.xml
COPY backend/modules/documents/pom.xml backend/modules/documents/pom.xml
COPY backend/modules/documents/documents-api/pom.xml backend/modules/documents/documents-api/pom.xml
COPY backend/modules/documents/documents-domain/pom.xml backend/modules/documents/documents-domain/pom.xml
COPY backend/modules/documents/documents-usecase/pom.xml backend/modules/documents/documents-usecase/pom.xml
COPY backend/modules/documents/documents-adapter-web/pom.xml backend/modules/documents/documents-adapter-web/pom.xml
COPY backend/modules/documents/documents-adapter-persistence/pom.xml backend/modules/documents/documents-adapter-persistence/pom.xml
COPY backend/modules/documents/documents-adapter-storage/pom.xml backend/modules/documents/documents-adapter-storage/pom.xml
COPY backend/modules/documents/documents-adapter-ocr/pom.xml backend/modules/documents/documents-adapter-ocr/pom.xml
COPY backend/modules/documents/documents-adapter-event/pom.xml backend/modules/documents/documents-adapter-event/pom.xml
COPY backend/modules/notifications/pom.xml backend/modules/notifications/pom.xml
COPY backend/modules/notifications/notifications-domain/pom.xml backend/modules/notifications/notifications-domain/pom.xml
COPY backend/modules/notifications/notifications-usecase/pom.xml backend/modules/notifications/notifications-usecase/pom.xml
COPY backend/modules/notifications/notifications-adapter-persistence/pom.xml backend/modules/notifications/notifications-adapter-persistence/pom.xml
COPY backend/modules/notifications/notifications-adapter-event/pom.xml backend/modules/notifications/notifications-adapter-event/pom.xml
COPY backend/modules/notifications/notifications-adapter-mail/pom.xml backend/modules/notifications/notifications-adapter-mail/pom.xml
COPY backend/modules/notifications/notifications-adapter-web/pom.xml backend/modules/notifications/notifications-adapter-web/pom.xml
COPY backend/modules/scoring/pom.xml backend/modules/scoring/pom.xml
COPY backend/modules/scoring/scoring-api/pom.xml backend/modules/scoring/scoring-api/pom.xml
COPY backend/modules/scoring/scoring-domain/pom.xml backend/modules/scoring/scoring-domain/pom.xml
COPY backend/modules/scoring/scoring-usecase/pom.xml backend/modules/scoring/scoring-usecase/pom.xml
COPY backend/modules/scoring/scoring-adapter-persistence/pom.xml backend/modules/scoring/scoring-adapter-persistence/pom.xml
COPY backend/modules/scoring/scoring-adapter-bureau/pom.xml backend/modules/scoring/scoring-adapter-bureau/pom.xml
COPY backend/modules/scoring/scoring-adapter-event/pom.xml backend/modules/scoring/scoring-adapter-event/pom.xml
COPY backend/modules/decision/pom.xml backend/modules/decision/pom.xml
COPY backend/modules/decision/decision-api/pom.xml backend/modules/decision/decision-api/pom.xml
COPY backend/modules/decision/decision-domain/pom.xml backend/modules/decision/decision-domain/pom.xml
COPY backend/modules/decision/decision-usecase/pom.xml backend/modules/decision/decision-usecase/pom.xml
COPY backend/modules/decision/decision-adapter-persistence/pom.xml backend/modules/decision/decision-adapter-persistence/pom.xml
COPY backend/modules/decision/decision-adapter-event/pom.xml backend/modules/decision/decision-adapter-event/pom.xml
COPY backend/modules/decision/decision-adapter-pdf/pom.xml backend/modules/decision/decision-adapter-pdf/pom.xml
COPY backend/modules/audit/pom.xml backend/modules/audit/pom.xml
COPY backend/modules/audit/audit-api/pom.xml backend/modules/audit/audit-api/pom.xml
COPY backend/modules/audit/audit-domain/pom.xml backend/modules/audit/audit-domain/pom.xml
COPY backend/modules/audit/audit-usecase/pom.xml backend/modules/audit/audit-usecase/pom.xml
COPY backend/modules/audit/audit-adapter-persistence/pom.xml backend/modules/audit/audit-adapter-persistence/pom.xml
COPY backend/modules/audit/audit-adapter-web/pom.xml backend/modules/audit/audit-adapter-web/pom.xml
COPY backend/modules/pipeline/pom.xml backend/modules/pipeline/pom.xml
COPY backend/modules/pipeline/pipeline-api/pom.xml backend/modules/pipeline/pipeline-api/pom.xml
COPY backend/modules/pipeline/pipeline-usecase/pom.xml backend/modules/pipeline/pipeline-usecase/pom.xml
COPY backend/modules/pipeline/pipeline-adapter-event/pom.xml backend/modules/pipeline/pipeline-adapter-event/pom.xml
COPY backend/modules/pipeline/pipeline-adapter-persistence/pom.xml backend/modules/pipeline/pipeline-adapter-persistence/pom.xml
COPY backend/modules/pipeline/pipeline-adapter-temporal/pom.xml backend/modules/pipeline/pipeline-adapter-temporal/pom.xml
COPY backend/modules/identity-verification/pom.xml backend/modules/identity-verification/pom.xml
COPY backend/modules/identity-verification/identity-verification-api/pom.xml backend/modules/identity-verification/identity-verification-api/pom.xml
COPY backend/modules/identity-verification/identity-verification-domain/pom.xml backend/modules/identity-verification/identity-verification-domain/pom.xml
COPY backend/modules/identity-verification/identity-verification-usecase/pom.xml backend/modules/identity-verification/identity-verification-usecase/pom.xml
COPY backend/modules/identity-verification/identity-verification-adapter-persistence/pom.xml backend/modules/identity-verification/identity-verification-adapter-persistence/pom.xml
COPY backend/modules/identity-verification/identity-verification-adapter-sms/pom.xml backend/modules/identity-verification/identity-verification-adapter-sms/pom.xml

RUN ./backend/mvnw -B -q -DskipTests -f backend/pom.xml dependency:go-offline

COPY backend backend

RUN ./backend/mvnw -B -q -DskipTests -f backend/pom.xml package

FROM docker.io/library/eclipse-temurin:25-jre-alpine

# OCR паспорта работает только внутри образа: Tesseract и русский/английский языковые
# пакеты. На хосте разработчика их нет, поэтому адаптер проверяет команду при вызове,
# а не на старте (отсутствие бинаря — 422 /errors/passport-not-recognized).
RUN apk add --no-cache tesseract-ocr tesseract-ocr-data-rus tesseract-ocr-data-eng

RUN addgroup -S app && adduser -S app -G app

WORKDIR /app
COPY --from=build /workspace/backend/app/target/app-*.jar app.jar

USER app
EXPOSE 8080

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
