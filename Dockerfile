FROM maven:3-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
COPY engine engine
COPY api api
# Tests run in CI. They need Docker themselves, so they cannot run inside this build.
RUN mvn -q -B package -DskipTests

FROM eclipse-temurin:25-jre-alpine
RUN adduser -S -D -H picksim
USER picksim
COPY --from=build /src/api/target/picksim-api.jar /app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app.jar"]
