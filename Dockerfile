# Image d'exécution de Pay My Buddy.
# Le JAR est construit AVANT (mvn package, en local ou dans la CI GitHub Actions)
# puis copié sous le nom app.jar à côté de ce Dockerfile.

# openjdk:17 est obsolète (plus de mises à jour de sécurité) : on utilise Eclipse Temurin,
# en version JRE uniquement (pas de compilateur dans l'image de production).
FROM eclipse-temurin:17-jre-jammy

# curl sert uniquement à la sonde de santé (HEALTHCHECK) ci-dessous
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

# L'application ne tourne plus en root : en cas de faille, l'attaquant n'a pas les droits root du conteneur
RUN groupadd --system app && useradd --system --gid app --no-create-home app

WORKDIR /app
COPY --chown=app:app app.jar app.jar
USER app

# Profil prod activé par défaut (lecture des identifiants de base dans les variables d'environnement).
# SERVER_PORT a une valeur par défaut : l'application démarre même s'il est absent du .env.
ENV SPRING_PROFILES_ACTIVE=prod \
    SERVER_PORT=8081

EXPOSE 8081

# Docker sait si l'application est réellement prête (et pas seulement si le processus tourne)
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD curl -fs "http://localhost:${SERVER_PORT}/actuator/health" || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
