# Builds either module: docker build --build-arg MODULE=opspilot-server .
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY pom.xml .
COPY opspilot-server/pom.xml opspilot-server/
COPY demo-shop/pom.xml demo-shop/
RUN mvn -q -B dependency:go-offline -DexcludeReactor=true || true
COPY opspilot-server/src opspilot-server/src
COPY demo-shop/src demo-shop/src
ARG MODULE=opspilot-server
RUN mvn -q -B -DskipTests -pl ${MODULE} -am package

FROM eclipse-temurin:17-jre
ARG MODULE=opspilot-server
RUN useradd --system --uid 1001 app
WORKDIR /app
COPY --from=build /src/${MODULE}/target/${MODULE}-1.0.0.jar app.jar
USER app
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
