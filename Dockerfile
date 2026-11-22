FROM maven:3.9.11-eclipse-temurin-21 AS maven-distribution

# Use the patched JDK for compilation too; only copy Maven from its distribution image.
FROM eclipse-temurin:21.0.13.1_2-jdk-alpine@sha256:c07bb82e004a166b5d3d63b84ad70e2e822f228505e2e0c0b8dfdc2890d22f13 AS build
ENV MAVEN_HOME=/usr/share/maven
ENV PATH="${MAVEN_HOME}/bin:${PATH}"
ENV MAVEN_OPTS="-Xmx512m -Dfile.encoding=UTF-8"
COPY --from=maven-distribution /usr/share/maven /usr/share/maven

WORKDIR /workspace

COPY pom.xml ./
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp dependency:go-offline

COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp -DskipTests package

FROM eclipse-temurin:21.0.13.1_2-jre-alpine@sha256:5d7689f47d670aca766b9503a70bccc2d73b4eb9221ae8f714ae958313c4ce70

RUN addgroup -S flower && adduser -S flower -G flower

WORKDIR /app

COPY --from=build /workspace/target/*.jar app.jar
RUN mkdir -p /app/uploads/products && chown -R flower:flower /app

USER flower

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
