FROM docker.io/library/maven:3.9.16-eclipse-temurin-21-noble AS build

WORKDIR /workspace/backend

COPY backend/pom.xml backend/mvnw ./
COPY backend/.mvn .mvn
COPY api/openapi.yaml /workspace/api/openapi.yaml

RUN ./mvnw -B -q -DskipTests dependency:go-offline

COPY backend/src src
RUN ./mvnw -B -q -DskipTests package

FROM docker.io/library/eclipse-temurin:21-jre-alpine

RUN addgroup -S app && adduser -S app -G app

WORKDIR /app
COPY --from=build /workspace/backend/target/credit-pipeline-*.jar app.jar

USER app
EXPOSE 8080

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
