# Build stage
FROM eclipse-temurin:25-jdk AS builder
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw dependency:go-offline -B
COPY src src
RUN ./mvnw package -DskipTests -B

# Runtime stage
FROM eclipse-temurin:25-jre
WORKDIR /app
RUN useradd --create-home --shell /bin/bash biovote \
    && mkdir -p /app/data /home/biovote/org-documents \
    && chown -R biovote:biovote /app /home/biovote/org-documents
USER biovote
COPY --from=builder /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
