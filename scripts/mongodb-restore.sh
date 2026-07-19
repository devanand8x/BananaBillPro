#!/bin/bash
# =============================================================================
# BananaBillPro — MongoDB Restore Script
# =============================================================================
# Usage: ./scripts/mongodb-restore.sh /backups/mongodb/banana_bill_learning_20260707_020000
# =============================================================================

set -euo pipefail

BACKUP_PATH="${1:?Usage: $0 /path/to/backup/directory}"
MONGO_HOST="${MONGO_HOST:-mongodb}"
MONGO_PORT="${MONGO_PORT:-27017}"
MONGO_USER="${MONGO_INITDB_ROOT_USERNAME:-bananabill}"
MONGO_PASS="${MONGO_INITDB_ROOT_PASSWORD}"

if [ ! -d "${BACKUP_PATH}" ]; then
  echo "❌ Backup directory not found: ${BACKUP_PATH}"
  exit 1
fi

echo "=== MongoDB Restore Started: $(date) ==="
echo "Restoring from: ${BACKUP_PATH}"
echo ""
echo "⚠️  WARNING: This will OVERWRITE existing data!"
echo "Press Ctrl+C within 5 seconds to cancel..."
sleep 5

mongorestore \
  --host="${MONGO_HOST}" \
  --port="${MONGO_PORT}" \
  --username="${MONGO_USER}" \
  --password="${MONGO_PASS}" \
  --authenticationDatabase=admin \
  --gzip \
  --drop \
  "${BACKUP_PATH}"

echo "✅ Restore complete: $(date)"
