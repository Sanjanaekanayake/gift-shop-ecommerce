#!/bin/sh
# Runs inside the "backup" container: once a day at BACKUP_HOUR_UTC, dumps the database to
# /backups/aachis-<date>.dump (PostgreSQL custom format, for pg_restore) and removes dumps older
# than BACKUP_KEEP_DAYS. Also dumps once right after starting, so a fresh server has a backup at once.
set -eu

backup() {
  file="/backups/aachis-$(date -u +%Y%m%d-%H%M).dump"
  if pg_dump --format=custom --no-owner --file="$file.partial"; then
    mv "$file.partial" "$file"
    echo "$(date -u +%FT%TZ) backup written: $file ($(du -h "$file" | cut -f1))"
  else
    rm -f "$file.partial"
    echo "$(date -u +%FT%TZ) BACKUP FAILED" >&2
  fi
  find /backups -name 'aachis-*.dump' -mtime +"$BACKUP_KEEP_DAYS" -print -delete
}

backup
while true; do
  now=$(date -u +%s)
  next=$(date -u -d "$(date -u +%Y-%m-%d) ${BACKUP_HOUR_UTC}:00:00" +%s 2>/dev/null || echo 0)
  if [ "$next" -le "$now" ]; then
    next=$((next + 86400))
  fi
  sleep $((next - now))
  backup
done
