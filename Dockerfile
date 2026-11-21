FROM maven:3.9.11-eclipse-temurin-21 AS build

WORKDIR /workspace

COPY pom.xml ./
RUN mvn -B -ntp dependency:go-offline

COPY src ./src
RUN mvn -B -ntp -DskipTests package

FROM eclipse-temurin:21.0.13.1_2-jre-alpine@sha256:5d7689f47d670aca766b9503a70bccc2d73b4eb9221ae8f714ae958313c4ce70

RUN addgroup -S flower && adduser -S flower -G flower

WORKDIR /app

COPY --from=build /workspace/target/*.jar app.jar
RUN mkdir -p /app/uploads/products && chown -R flower:flower /app

USER flower

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
