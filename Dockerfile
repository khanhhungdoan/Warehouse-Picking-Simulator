# The JDK image only sets the Java version (21, a long-term support release).
# The Maven version comes from the Maven wrapper in .mvn/wrapper, the same one CI uses.
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY engine engine
COPY api api
# Tests run in CI. They need Docker themselves, so they cannot run inside this build.
RUN ./mvnw -q -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine
RUN adduser -S -D -H picksim
USER picksim
COPY --from=build /src/api/target/picksim-api.jar /app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app.jar"]
