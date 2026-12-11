FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY .mvn .mvn
COPY mvnw .
RUN ./mvnw -B -q dependency:go-offline
COPY src src
RUN ./mvnw -B -q package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S kds && adduser -S -G kds -u 1001 kds
COPY --from=build --chown=kds:kds /app/target/ms-coordinador-*.jar app.jar
USER kds
EXPOSE 8086
HEALTHCHECK --interval=20s --timeout=3s --start-period=25s --retries=5 \
  CMD wget -q -O /dev/null http://127.0.0.1:8086/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
