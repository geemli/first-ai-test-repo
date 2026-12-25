FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY . .
RUN mvn -B -ntp package -DskipTests

FROM eclipse-temurin:21-jre
ARG SERVICE
COPY --from=build /src/${SERVICE}/target/${SERVICE}.jar /app.jar
USER 1000
ENTRYPOINT ["java", "-jar", "/app.jar"]
