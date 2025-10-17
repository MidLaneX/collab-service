#!/bin/sh

# migrate-db.sh - Script to run Flyway migration for collab-service

set -e

echo "Starting Flyway migration for collab-service..."

# Use environment variables with defaults matching the docker-compose configuration
COLLAB_DB_HOST=${COLLAB_DB_HOST:-34.172.22.171}
COLLAB_DB_PORT=${COLLAB_DB_PORT:-5432}
COLLAB_DB_NAME=${COLLAB_DB_NAME:-collab_service_db}
COLLAB_DB_USERNAME=${COLLAB_DB_USERNAME:-postgres}
COLLAB_DB_PASSWORD=${COLLAB_DB_PASSWORD:-Postgres@110}

# Wait for PostgreSQL to be ready
echo "Waiting for PostgreSQL to be ready at ${COLLAB_DB_HOST}:${COLLAB_DB_PORT}..."
until pg_isready -h ${COLLAB_DB_HOST} -p ${COLLAB_DB_PORT} -U ${COLLAB_DB_USERNAME}; do
  echo "PostgreSQL is unavailable - sleeping"
  sleep 2
done

echo "PostgreSQL is ready!"

# Check if database exists, create if it doesn't
echo "Checking if ${COLLAB_DB_NAME} exists..."
export PGPASSWORD=${COLLAB_DB_PASSWORD}
DB_EXISTS=$(psql -h ${COLLAB_DB_HOST} -p ${COLLAB_DB_PORT} -U ${COLLAB_DB_USERNAME} -lqt | cut -d \| -f 1 | grep -qw ${COLLAB_DB_NAME} && echo "true" || echo "false")

if [ "$DB_EXISTS" = "false" ]; then
    echo "Database ${COLLAB_DB_NAME} does not exist. Creating..."
    createdb -h ${COLLAB_DB_HOST} -p ${COLLAB_DB_PORT} -U ${COLLAB_DB_USERNAME} ${COLLAB_DB_NAME}
    echo "Database created successfully!"
else
    echo "Database ${COLLAB_DB_NAME} already exists."
fi

# Run Flyway migration
echo "Running Flyway migration..."
./mvnw flyway:migrate \
    -Dflyway.url=jdbc:postgresql://${COLLAB_DB_HOST}:${COLLAB_DB_PORT}/${COLLAB_DB_NAME} \
    -Dflyway.user=${COLLAB_DB_USERNAME} \
    -Dflyway.password=${COLLAB_DB_PASSWORD} \
    -Dflyway.locations=classpath:db/migration

echo "Flyway migration completed successfully!"

# Start the application
echo "Starting collab-service application..."
exec java -jar app.jar