FROM docker.io/library/maven:3.9.16-eclipse-temurin-25-noble AS build

WORKDIR /workspace

COPY backend backend
COPY api api

RUN ./backend/mvnw -B -q -DskipTests -f backend/pom.xml package

FROM docker.io/library/eclipse-temurin:25-jre-alpine

RUN addgroup -S app && adduser -S app -G app

WORKDIR /app
COPY --from=build /workspace/backend/app/target/app-*.jar app.jar

USER app
EXPOSE 8080

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
