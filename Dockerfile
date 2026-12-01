FROM eclipse-temurin:25-jdk AS build

WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -Dmaven.repo.local=/root/.m2/repository -DskipTests dependency:go-offline

COPY src src
RUN ./mvnw -B -Dmaven.repo.local=/root/.m2/repository -DskipTests clean package

FROM eclipse-temurin:25-jre

RUN useradd --system --uid 10001 --create-home restogest
WORKDIR /app
COPY --from=build /workspace/target/restogest-backend-1.0.0.jar app.jar

USER 10001
EXPOSE 10000
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
