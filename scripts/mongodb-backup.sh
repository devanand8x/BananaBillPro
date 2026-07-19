#!/bin/bash
# =============================================================================
# BananaBillPro — MongoDB Daily Backup Script
# =============================================================================
# Usage (cron): 0 2 * * * /path/to/mongodb-backup.sh
# Usage (manual): ./scripts/mongodb-backup.sh
# =============================================================================

set -euo pipefail

# Configuration
BACKUP_DIR="${BACKUP_DIR:-/backups/mongodb}"
MONGO_HOST="${MONGO_HOST:-mongodb}"
MONGO_PORT="${MONGO_PORT:-27017}"
MONGO_USER="${MONGO_INITDB_ROOT_USERNAME:-bananabill}"
MONGO_PASS="${MONGO_INITDB_ROOT_PASSWORD}"
MONGO_DB="${MONGODB_DATABASE:-banana_bill_learning}"
RETENTION_DAYS="${BACKUP_RETENTION_DAYS:-7}"

# Timestamp for backup file
TIMESTAMP=$(date +%Y%m%d_%H%M%S)
BACKUP_PATH="${BACKUP_DIR}/${MONGO_DB}_${TIMESTAMP}"

echo "=== MongoDB Backup Started: $(date) ==="
echo "Database: ${MONGO_DB}"
echo "Backup path: ${BACKUP_PATH}"

# Create backup directory
mkdir -p "${BACKUP_DIR}"

# Run mongodump
mongodump \
  --host="${MONGO_HOST}" \
  --port="${MONGO_PORT}" \
  --username="${MONGO_USER}" \
  --password="${MONGO_PASS}" \
  --authenticationDatabase=admin \
  --db="${MONGO_DB}" \
  --out="${BACKUP_PATH}" \
  --gzip

# Verify backup
if [ -d "${BACKUP_PATH}" ]; then
  BACKUP_SIZE=$(du -sh "${BACKUP_PATH}" | cut -f1)
  echo "✅ Backup successful: ${BACKUP_SIZE}"
else
  echo "❌ Backup FAILED — directory not created"
  exit 1
fi

# Clean up old backups (keep last N days)
echo "Cleaning backups older than ${RETENTION_DAYS} days..."
find "${BACKUP_DIR}" -maxdepth 1 -type d -name "${MONGO_DB}_*" -mtime "+${RETENTION_DAYS}" -exec rm -rf {} \;

echo "=== Backup Complete: $(date) ==="
