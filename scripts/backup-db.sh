#!/bin/bash

# Quote IQ Database Backup
# Uses pg_dump to export database from running container

set -e

# Configuration
BACKUP_DIR="${QUOTE_IQ_BACKUP_DIR:-$HOME/backups}"
CONTAINER_NAME="${QUOTE_IQ_CONTAINER:-quotive-ai-postgres}"
DB_NAME="${POSTGRES_DB:-quoteiq}"
DB_USER="${POSTGRES_USER:-quoteiq}"
PROJECT_NAME="quotive-ai"

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

print_success() { echo -e "${GREEN}✓ $1${NC}"; }
print_error() { echo -e "${RED}✗ $1${NC}"; }
print_warning() { echo -e "${YELLOW}⚠ $1${NC}"; }
print_info() { echo -e "${BLUE}ℹ $1${NC}"; }

# Ensure backup directory exists
mkdir -p "$BACKUP_DIR"

# Check if container is running
if ! podman ps --format "{{.Names}}" | grep -q "^${CONTAINER_NAME}$"; then
    print_error "Container '$CONTAINER_NAME' is not running"
    print_info "Running containers:"
    podman ps --format "  - {{.Names}}"
    exit 1
fi

# Generate backup filename with timestamp
TIMESTAMP=$(date +%Y%m%d-%H%M%S)
BACKUP_FILE="${BACKUP_DIR}/${PROJECT_NAME}-db-${TIMESTAMP}.sql.gz"

print_info "Backing up database from container: $CONTAINER_NAME"
print_info "Database: $DB_NAME"
print_info "Destination: $BACKUP_FILE"

# Use pg_dump from the container to backup database
if podman exec "$CONTAINER_NAME" pg_dump -U "$DB_USER" "$DB_NAME" | gzip > "$BACKUP_FILE"; then
    BACKUP_SIZE=$(du -h "$BACKUP_FILE" | cut -f1)
    print_success "Backup complete: $BACKUP_FILE ($BACKUP_SIZE)"
else
    print_error "Backup failed"
    rm -f "$BACKUP_FILE"
    exit 1
fi

# Show current backups
echo ""
print_info "Current backups:"
ls -lh "${BACKUP_DIR}/${PROJECT_NAME}-db-"*.sql.gz 2>/dev/null | awk '{print "  " $NF " (" $5 ")"}' || print_info "  (none found)"

echo ""
print_success "Backup complete"
