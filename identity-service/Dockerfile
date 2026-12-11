# syntax=docker/dockerfile:1

FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

COPY mvnw ./
COPY .mvn .mvn
COPY identity-service/pom.xml identity-service/pom.xml
RUN sh mvnw -B -q -f identity-service/pom.xml dependency:go-offline

COPY identity-service/src identity-service/src
RUN sh mvnw -B -q -f identity-service/pom.xml package -DskipTests \
 && java -Djarmode=tools -jar identity-service/target/identity-service-*.jar \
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
