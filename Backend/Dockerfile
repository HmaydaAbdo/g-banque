# syntax=docker/dockerfile:1
# ================================
# Multi-stage Dockerfile — Spring Boot Backend
# Stage 1 : build + extraction des couches du JAR (layertools)
# Stage 2 : runtime JRE alpine, non-root, couches séparées
#
# Les couches (dépendances / loader / application) permettent de ne retransférer
# lors d'un déploiement que la couche "application" (quelques Mo) au lieu du JAR complet.
# ================================

# ============ STAGE 1: BUILD ============
FROM maven:3.9-eclipse-temurin-17-alpine AS build

WORKDIR /app

# pom.xml d'abord : la couche des dépendances n'est reconstruite que si le pom change.
# Les dépendances restent DANS la couche (pas de --mount=type=cache, que la CI ne conserve pas d'un build à l'autre) :
# sinon tout est retéléchargé à chaque build et Maven Central finit par refuser (429, GBAN-100).
# Une classe d'amorce fait résoudre tout le cycle de build, processeurs d'annotations compris
# (dependency:go-offline en oublie). 8 réessais (3 par défaut) si Maven Central limite l'adresse du runner.
COPY pom.xml .
RUN mkdir -p src/main/java && echo 'class Amorce {}' > src/main/java/Amorce.java \
    && mvn -B -ntp -Daether.connector.http.retryHandler.count=8 clean package -DskipTests -Dspring-boot.repackage.skip=true \
    && rm -rf src target

COPY src ./src

# Hors ligne (-o) : tout vient de la couche précédente.
# Les tests sont exécutés par la CI (workflow ci.yml), pas pendant le build de l'image
RUN mvn -B -ntp -o clean package -DskipTests \
    && java -Djarmode=layertools -jar target/*.jar extract --destination /layers

# ============ STAGE 2: RUNTIME ============
FROM eclipse-temurin:17-jre-alpine

LABEL org.opencontainers.image.title="g-banque-backend" \
      org.opencontainers.image.description="G-Banque — API Spring Boot" \
      org.opencontainers.image.source="https://github.com/HmaydaAbdo/g-banque"

# Correctifs de sécurité de l'OS à jour ; pas de curl (le healthcheck utilise wget de busybox)
# Date du jour passée par la CI : change chaque jour, ce qui invalide la couche mise en cache ci-dessous.
# Sans elle, le cache de build réutilise un « apk upgrade » ancien et l'image embarque des paquets
# OS déjà corrigés en amont (échec du scan Trivy).
ARG OS_PATCH_DATE=local
# UID/GID fixes (1001) : le volume des logs garde le propriétaire numérique d'une image à l'autre ;
# un UID attribué automatiquement peut changer au rebuild et rendre /app/logs non inscriptible.
RUN apk upgrade --no-cache \
    && addgroup -S -g 1001 spring && adduser -S -u 1001 -G spring spring

WORKDIR /app

# Répertoire des logs (un fichier par jour) — monté en volume nommé par docker-compose ;
# créé ici pour que le volume hérite du propriétaire "spring" (utilisateur non-root).
RUN mkdir -p /app/logs && chown spring:spring /app/logs
ENV LOG_DIR=/app/logs

# Ordre : du moins au plus souvent modifié
COPY --from=build --chown=spring:spring /layers/dependencies/ ./
COPY --from=build --chown=spring:spring /layers/spring-boot-loader/ ./
COPY --from=build --chown=spring:spring /layers/snapshot-dependencies/ ./
COPY --from=build --chown=spring:spring /layers/application/ ./

USER spring

EXPOSE 8080

# SERVER_PORT et CONTEXT_PATH sont fournis par docker-compose (cf. .env)
HEALTHCHECK --interval=30s --timeout=10s --start-period=90s --retries=3 \
  CMD wget -q --spider "http://localhost:${SERVER_PORT:-8080}${CONTEXT_PATH}/actuator/health" || exit 1

ENTRYPOINT ["java", \
    "-XX:+UseContainerSupport", \
    "-XX:MaxRAMPercentage=75.0", \
    "-XX:+ExitOnOutOfMemoryError", \
    "-Djava.security.egd=file:/dev/./urandom", \
    "org.springframework.boot.loader.launch.JarLauncher"]
