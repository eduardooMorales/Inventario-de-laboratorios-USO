FROM maven:3.10.2-eclipse-temurin-21-noble AS build
WORKDIR /build
COPY backend/pom.xml ./pom.xml
COPY backend/src/ ./src/
RUN mvn -B -ntp package -DskipTests
COPY despliegue/api/tools/ /build/admin-src/
RUN mkdir -p /build/admin-tools && javac -encoding UTF-8 --release 21 -cp 'target/quarkus-app/lib/main/*' -d /build/admin-tools /build/admin-src/*.java

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
COPY --from=build --chown=10001:10001 /build/target/quarkus-app/ /app/
COPY --from=build --chown=10001:10001 /build/admin-tools/ /app/tools/
USER 10001:10001
ENV QUARKUS_HTTP_HOST=0.0.0.0
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70.0", "-jar", "/app/quarkus-run.jar"]
