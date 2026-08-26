# syntax=docker/dockerfile:1

########################################
# Stage 1 — build the layered boot jar
########################################
FROM eclipse-temurin:21-jdk-jammy AS build
WORKDIR /workspace

# Warm the Gradle dependency cache first for better layer reuse.
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle ./gradle
RUN chmod +x gradlew && ./gradlew --no-daemon dependencies > /dev/null 2>&1 || true

# Build the application (tests run in CI, not in the image build).
COPY src ./src
RUN ./gradlew --no-daemon clean bootJar -x test

########################################
# Stage 2 — explode the jar into layers
########################################
FROM eclipse-temurin:21-jre-jammy AS layers
WORKDIR /layers
COPY --from=build /workspace/build/libs/*.jar app.jar
RUN java -Djarmode=tools -jar app.jar extract --layers --destination extracted

########################################
# Stage 3 — minimal runtime image
########################################
FROM eclipse-temurin:21-jre-jammy AS runtime
WORKDIR /app

RUN groupadd -r spring && useradd -r -g spring spring && chown -R spring:spring /app

# Ordered most- to least-stable for optimal Docker layer caching.
COPY --from=layers --chown=spring:spring /layers/extracted/dependencies/ ./
COPY --from=layers --chown=spring:spring /layers/extracted/spring-boot-loader/ ./
COPY --from=layers --chown=spring:spring /layers/extracted/snapshot-dependencies/ ./
COPY --from=layers --chown=spring:spring /layers/extracted/application/ ./

USER spring
EXPOSE 8080

# Container-aware heap sizing; the JVM sees the cgroup memory limit.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=60 -XX:+UseContainerSupport"

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS org.springframework.boot.loader.launch.JarLauncher"]
