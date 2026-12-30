FROM maven:3.9.9-eclipse-temurin-17 AS builder
WORKDIR /workspace

ARG SERVICE_NAME

COPY pom.xml .
COPY discovery-server/pom.xml discovery-server/pom.xml
COPY api-gateway/pom.xml api-gateway/pom.xml
COPY auth-service/pom.xml auth-service/pom.xml
COPY book-service/pom.xml book-service/pom.xml
COPY borrow-service/pom.xml borrow-service/pom.xml
COPY fine-service/pom.xml fine-service/pom.xml
COPY notification-service/pom.xml notification-service/pom.xml

RUN mvn -B -pl ${SERVICE_NAME} -am dependency:go-offline || true

COPY ${SERVICE_NAME}/src ${SERVICE_NAME}/src
RUN mvn -B -pl ${SERVICE_NAME} package -DskipTests

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
ARG SERVICE_NAME
COPY --from=builder /workspace/${SERVICE_NAME}/target/*.jar /app/app.jar
ENV JAVA_TOOL_OPTIONS="-Xms48m -Xmx144m -XX:+UseSerialGC -Xss256k"
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
