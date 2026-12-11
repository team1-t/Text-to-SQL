FROM eclipse-temurin:17-jdk-jammy AS build
WORKDIR /workspace

COPY pom.xml mvnw ./
COPY .mvn/wrapper/maven-wrapper.properties .mvn/wrapper/
COPY src/ src/
RUN sh ./mvnw --batch-mode --no-transfer-progress package \
    && cp target/backend-*.jar /workspace/backend.jar

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
COPY --from=build /workspace/backend.jar backend.jar

USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "backend.jar"]
