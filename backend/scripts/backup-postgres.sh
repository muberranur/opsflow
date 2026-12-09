#!/bin/sh
# OpsFlow PostgreSQL yedeklemesi (FR-15).
#
# "backup" container'ında (postgres:17-alpine) çalışır:
#   - BACKUP_INTERVAL_SECONDS aralıklarla pg_dump alır (özel format, sıkıştırılmış)
#   - sonucu OpsFlow'a bildirir: POST /api/integrations/backups
#   - BACKUP_KEEP_DAYS günden eski yedekleri siler
#
# Elle tek seferlik yedek:  docker compose exec backup /scripts/backup-postgres.sh --once
#
# Gerekli ortam değişkenleri: PGHOST, PGUSER, PGPASSWORD, PGDATABASE, INTEGRATION_TOKEN
set -u

INTERVAL="${BACKUP_INTERVAL_SECONDS:-86400}"
KEEP_DAYS="${BACKUP_KEEP_DAYS:-7}"
TARGET="${BACKUP_TARGET:-opsflow-postgres}"
API="${OPSFLOW_API:-http://backend:8080}"
DIR="${BACKUP_DIR:-/backups}"

log() {
    echo "$(date '+%Y-%m-%dT%H:%M:%S') backup: $*"
}

# JSON string içine güvenle konabilsin
json_escape() {
    printf '%s' "$1" | tr '\n\r\t' '   ' | sed 's/\\/\\\\/g; s/"/\\"/g' | cut -c1-1900
}

# OpsFlow'a bildirir; backend henüz ayakta değilse birkaç kez dener. Yanıtı stdout'a yazar.
report() {
    path="$1"
    body="$2"
    for attempt in 1 2 3 4 5; do
        if wget -q -O - \
                --header "Authorization: Token ${INTEGRATION_TOKEN}" \
                --header "Content-Type: application/json" \
                --post-data "$body" "${API}${path}"; then
            return 0
        fi
        sleep $((attempt * 10))
    done
    return 1
}

run_backup() {
    mkdir -p "$DIR"
    started=$(date '+%Y-%m-%dT%H:%M:%S')
    file="$DIR/opsflow-$(date '+%Y%m%d-%H%M%S').dump"

    log "yedek başlıyor -> $file"
    if output=$(pg_dump --format=custom --file="$file" 2>&1); then
        status=SUCCEEDED
        size=$(wc -c < "$file" | tr -d ' ')
        message="pg_dump tamamlandı"
    else
        status=FAILED
        size=0
        rm -f "$file"
        message="pg_dump başarısız: $output"
    fi
    finished=$(date '+%Y-%m-%dT%H:%M:%S')
    log "$status ($size bayt)"

    body=$(printf '{"target":"%s","status":"%s","startedAt":"%s","finishedAt":"%s","sizeBytes":%s,"location":"%s","message":"%s"}' \
        "$TARGET" "$status" "$started" "$finished" "$size" "$file" "$(json_escape "$message")")

    if response=$(report /api/integrations/backups "$body"); then
        id=$(printf '%s' "$response" | sed -n 's/^{"id":\([0-9]*\).*/\1/p')
        log "OpsFlow'a bildirildi (kayıt #$id)"
        # Geri yükleme tatbikatı sonucu bu kayda yazılır (restore-test.sh)
        if [ "$status" = SUCCEEDED ] && [ -n "$id" ]; then
            echo "$id" > "$file.id"
        fi
    else
        log "UYARI: sonuç OpsFlow'a bildirilemedi"
    fi

    find "$DIR" -name 'opsflow-*.dump*' -mtime +"$KEEP_DAYS" -exec rm -f {} \;
}

if [ "${1:-}" = "--once" ]; then
    run_backup
    exit 0
fi

# İlk yedek: veritabanı ve backend hazır olsun diye kısa bekleme
sleep "${BACKUP_INITIAL_DELAY_SECONDS:-60}"
while true; do
    run_backup
    sleep "$INTERVAL"
done
