# syntax=docker/dockerfile:1

# Production image of the Spring Boot API.
#   docker build -t yagimail-backend .
# Configuration comes from environment variables at runtime (see README.md).

FROM eclipse-temurin:17-jdk AS build
WORKDIR /workspace
COPY . .
# Tests are not run here: they need Docker for Testcontainers (CI runs them).
# gradle.properties asks for a 2 GB Gradle daemon plus a separate Kotlin
# daemon, which does not fit small Docker / Podman VMs, so the build runs in
# one JVM with a smaller heap.
# bootJar is the only task that writes to build/libs (build/ is not in the
# context), and mv fails if the glob ever matches more than one jar.
RUN --mount=type=cache,id=yagimail-gradle,target=/root/.gradle \
    ./gradlew bootJar --no-daemon --console=plain \
      -Dorg.gradle.jvmargs='-Xmx1g -XX:MaxMetaspaceSize=512m' \
      -Pkotlin.compiler.execution.strategy=in-process \
    && mv build/libs/*.jar application.jar \
    && java -Djarmode=tools -jar application.jar extract --layers --destination extracted

FROM eclipse-temurin:17-jre
RUN useradd --system --no-create-home --shell /usr/sbin/nologin yagimail
WORKDIR /application
# Copied from the least to the most frequently changed layer
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./
USER yagimail
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "application.jar"]
