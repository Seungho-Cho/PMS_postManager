FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

COPY gradlew .
COPY gradle gradle
COPY settings.gradle build.gradle ./
COPY common/build.gradle common/build.gradle
COPY core/build.gradle core/build.gradle
COPY sns/build.gradle sns/build.gradle
COPY portfolio/build.gradle portfolio/build.gradle
COPY web/build.gradle web/build.gradle
COPY discord-bot/build.gradle discord-bot/build.gradle
COPY common/src common/src
COPY discord-bot/src discord-bot/src

RUN --mount=type=cache,target=/root/.gradle chmod +x gradlew && ./gradlew :discord-bot:bootJar -x test --no-daemon

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /workspace/discord-bot/build/libs/*.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]