# ==============================================================================
# Multi-stage Dockerfile — SwasthyaCare Clinic (Spring Boot 4.2.1 + Java 17)
# Tuned for Render / Railway free tier (512 MB RAM) and 24x7 container uptime.
# Automatically uses MySQL 8.0 when DB_URL or DB_HOST is set, otherwise boots
# the embedded H2 (MySQL compatibility mode) demo database so the app works
# immediately out of the box on Render!
# ==============================================================================

FROM maven:3.9-eclipse-temurin-17 AS builder
WORKDIR /app

COPY pom.xml .
RUN mvn -q -B dependency:go-offline

COPY src ./src
RUN mvn -q -B clean package -DskipTests

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app

RUN mkdir -p /app/uploads/prescriptions

COPY --from=builder /app/target/*.jar /app/app.jar

ENV PORT=8080
ENV CLINIC_UPLOADS_DIR=/app/uploads/prescriptions
ENV JAVA_TOOL_OPTIONS="-XX:+UseContainerSupport -Xmx320m -Xms128m"

EXPOSE 8080

ENTRYPOINT ["sh", "-c", "PROFILE=''; if [ -z \"$DB_URL\" ] && [ -z \"$DB_HOST\" ]; then echo '[SwasthyaCare] No DB_URL/DB_HOST provided -> booting embedded H2 (MySQL mode) demo database'; PROFILE='-Dspring.profiles.active=demo'; fi; exec java $PROFILE -Dserver.port=${PORT:-8080} -jar /app/app.jar"]
