# syntax=docker/dockerfile:1
# Build context: the repository root (the gateway needs the parent pom).
#   docker build -f gateway/Dockerfile -t gateway .

FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

COPY mvnw ./
COPY .mvn .mvn
COPY pom.xml pom.xml
COPY gateway/pom.xml gateway/pom.xml
# -N: only the parent pom, so the other modules' poms do not need to be in the image
RUN sh mvnw -B -q -N install \
 && sh mvnw -B -q -f gateway/pom.xml dependency:go-offline

COPY gateway/src gateway/src
RUN sh mvnw -B -q -f gateway/pom.xml package -DskipTests \
 && java -Djarmode=tools -jar gateway/target/gateway-*.jar \
        extract --layers --launcher --destination extracted

FROM eclipse-temurin:21-jre
WORKDIR /app

COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./

USER 10001

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENV SPRING_PROFILES_ACTIVE=docker

EXPOSE 8080

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
