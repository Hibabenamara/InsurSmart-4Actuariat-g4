# syntax=docker/dockerfile:1
# Image d'un microservice Spring Boot InsurSmart (meme Dockerfile pour chaque service Spring).
# Construction en deux etapes : Maven compile le jar, puis seul le JRE et le jar partent dans l'image finale.

# ---------- 1. Build ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
# Le cache Maven est partage entre les builds : les dependances ne sont telechargees qu'une fois
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q -DskipTests package && cp target/*.jar app.jar

# ---------- 2. Execution ----------
FROM eclipse-temurin:17-jre
WORKDIR /app
# Utilisateur non-root ; /app/uploads existe deja pour qu'un volume monte dessus (claim-service) reste inscriptible
RUN useradd --system --uid 1001 --home-dir /app spring \
    && mkdir -p /app/uploads && chown -R spring /app
COPY --from=build --chown=spring /build/app.jar app.jar
USER spring
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
