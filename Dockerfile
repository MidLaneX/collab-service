# Use Eclipse Temurin 21 as the base image
FROM eclipse-temurin:21-jdk-alpine

# Set working directory
WORKDIR /app

# Install curl and postgresql-client for health checks and database operations
RUN apk add --no-cache curl postgresql-client

# Copy Maven wrapper and pom.xml
COPY mvnw .
COPY .mvn .mvn
COPY pom.xml .

# Make mvnw executable
RUN chmod +x mvnw

# Download dependencies
RUN ./mvnw dependency:go-offline -B

# Copy source code and migration script
COPY src src
COPY migrate-db.sh .

# Make scripts executable
RUN chmod +x migrate-db.sh

# Build the application
RUN ./mvnw clean package -DskipTests

# Create a new stage for the runtime
FROM eclipse-temurin:21-jdk-alpine

# Install curl and postgresql-client for health checks and database operations
RUN apk add --no-cache curl postgresql-client

# Set working directory
WORKDIR /app

# Copy the built JAR file and migration script
COPY --from=0 /app/target/*.jar app.jar
COPY --from=0 /app/migrate-db.sh ./migrate-db.sh
COPY --from=0 /app/mvnw ./mvnw
COPY --from=0 /app/.mvn ./.mvn
COPY --from=0 /app/pom.xml ./pom.xml
COPY --from=0 /app/src/main/resources/db/migration ./src/main/resources/db/migration

# Make migration script and mvnw executable
RUN chmod +x migrate-db.sh && chmod +x mvnw

# Create a non-root user
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

# Change ownership AFTER copying files
RUN chown -R appuser:appgroup /app

USER appuser

# Expose port
EXPOSE 8090

# Health check
HEALTHCHECK --interval=30s --timeout=3s --start-period=5s --retries=3 \
  CMD curl -f http://localhost:8090/actuator/health || exit 1

# Run the migration script which will handle database creation and migration, then start the app
ENTRYPOINT ["./migrate-db.sh"]
