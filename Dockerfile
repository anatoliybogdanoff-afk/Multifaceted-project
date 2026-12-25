FROM eclipse-temurin:25-jdk-noble AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
RUN sed -i 's/\r$//' mvnw && sh ./mvnw -B -DskipTests package

FROM eclipse-temurin:25-jre-noble
WORKDIR /app
RUN groupadd --system space && useradd --system --gid space space
COPY --from=build /app/target/*.jar /app/app.jar
USER space
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
