# syntax=docker/dockerfile:1
# =====================================================================
# API Pay My Buddy (Spring Boot) : image construite en 2 étapes.
#   1. "build" : compile le projet avec Maven (outils de compilation)
#   2. image finale : uniquement Java (JRE) + l'application, sans compilateur
# =====================================================================

FROM maven:3.9-eclipse-temurin-26 AS build
WORKDIR /build
# Les dépendances d'abord : tant que pom.xml ne change pas, cette étape vient du cache Docker
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
# Les tests sont exécutés par la CI (mvn verify) : inutile de les relancer ici
RUN mvn -B -q package -DskipTests -Djacoco.skip=true -Dmaven.javadoc.skip=true \
    && java -Djarmode=tools -jar target/OC_P6-*.jar extract --layers --launcher --destination extracted

FROM eclipse-temurin:17-jre-jammy

# curl sert uniquement à la sonde de santé ; l'application ne tourne pas en root
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system app && useradd --system --gid app --no-create-home app

WORKDIR /app
# Couches séparées (dépendances / application) : une mise à jour du code ne renvoie
# que la dernière couche, de quelques centaines de Ko, au lieu de tout le JAR
COPY --from=build --chown=app:app /build/extracted/dependencies/ ./
COPY --from=build --chown=app:app /build/extracted/spring-boot-loader/ ./
COPY --from=build --chown=app:app /build/extracted/snapshot-dependencies/ ./
COPY --from=build --chown=app:app /build/extracted/application/ ./
USER app

ENV SPRING_PROFILES_ACTIVE=prod \
    SERVER_PORT=8081 \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"

EXPOSE 8081
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD curl -fs "http://localhost:${SERVER_PORT}/actuator/health" || exit 1

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
