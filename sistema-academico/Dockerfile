FROM maven:3.10.2-eclipse-temurin-27 AS build

WORKDIR /app

COPY pom.xml .
RUN mvn -q -B dependency:go-offline

COPY src ./src
RUN mvn -q -B clean package -DskipTests

FROM eclipse-temurin:25-jre

WORKDIR /app

COPY --from=build /app/target/app.jar app.jar

# Roda sem privilégios de administrador: se alguém explorar uma falha do sistema,
# não ganha o contêiner inteiro de brinde.
RUN useradd --system --no-create-home --shell /usr/sbin/nologin eduplanner
USER eduplanner

# A JVM respeita o limite de memória do contêiner (usa até 75% dele).
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"

EXPOSE 8080

CMD ["java", "-jar", "app.jar"]