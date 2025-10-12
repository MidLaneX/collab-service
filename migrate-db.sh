#!/bin/sh

# migrate-db.sh - Script to run Flyway migration for collab-service

set -e

echo "Starting Flyway migration for collab-service..."

# Wait for PostgreSQL to be ready
echo "Waiting for PostgreSQL to be ready..."
until pg_isready -h postgres -p 5432 -U postgres; do
  echo "PostgreSQL is unavailable - sleeping"
  sleep 2
done

echo "PostgreSQL is ready!"

# Check if database exists, create if it doesn't
echo "Checking if collab_service_db exists..."
export PGPASSWORD=postgres
DB_EXISTS=$(psql -h postgres -U postgres -lqt | cut -d \| -f 1 | grep -qw collab_service_db && echo "true" || echo "false")

if [ "$DB_EXISTS" = "false" ]; then
    echo "Database collab_service_db does not exist. Creating..."
    createdb -h postgres -U postgres collab_service_db
    echo "Database created successfully!"
else
    echo "Database collab_service_db already exists."
fi

# Run Flyway migration
echo "Running Flyway migration..."
./mvnw flyway:migrate \
    -Dflyway.url=jdbc:postgresql://postgres:5432/collab_service_db \
    -Dflyway.user=postgres \
    -Dflyway.password=postgres \
    -Dflyway.locations=classpath:db/migration

echo "Flyway migration completed successfully!"

# Start the application
echo "Starting collab-service application..."
exec java -jar app.jar