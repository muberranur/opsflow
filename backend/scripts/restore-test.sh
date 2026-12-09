#!/bin/sh
# Geri yükleme tatbikatı: en son yedeği geçici bir veritabanına geri yükler,
# içeriği doğrular, süreyi ölçer (RTO kanıtı) ve sonucu OpsFlow'a bildirir.
# Gerçek veritabanına dokunmaz.
#
#   docker compose exec backup /scripts/restore-test.sh
set -u

API="${OPSFLOW_API:-http://backend:8080}"
DIR="${BACKUP_DIR:-/backups}"
TEST_DB="${PGDATABASE}_restore_test"

# Dosya adları opsflow-YYYYMMDD-HHMMSS.dump: ada göre sıralama = zamana göre sıralama
file=$(find "$DIR" -name 'opsflow-*.dump' | sort | tail -n 1)
if [ -z "$file" ]; then
    echo "Yedek bulunamadı: $DIR" >&2
    exit 1
fi
id=$(cat "$file.id" 2>/dev/null || true)
echo "Geri yüklenecek yedek: $file (OpsFlow kaydı #${id:-?})"

start=$(date +%s)
succeeded=false
notes=""

dropdb --if-exists "$TEST_DB" && createdb "$TEST_DB"
if output=$(pg_restore --no-owner --exit-on-error --dbname="$TEST_DB" "$file" 2>&1); then
    tables=$(psql -d "$TEST_DB" -tAc "select count(*) from information_schema.tables where table_schema = 'public'")
    migrations=$(psql -d "$TEST_DB" -tAc "select count(*) from flyway_schema_history where success")
    incidents=$(psql -d "$TEST_DB" -tAc "select count(*) from incidents")
    users=$(psql -d "$TEST_DB" -tAc "select count(*) from users")
    if [ "${users:-0}" -gt 0 ] && [ "${migrations:-0}" -gt 0 ]; then
        succeeded=true
    fi
    notes="$tables tablo, $migrations migration, $incidents incident, $users kullanıcı"
else
    # JSON'u bozmasın: satır sonları boşluğa, tırnak ve ters bölü (\134) silinir
    notes="pg_restore başarısız: $(printf '%s' "$output" | tr '\n' ' ' | tr -d '"\134' | cut -c1-1500)"
fi
dropdb --if-exists "$TEST_DB"

duration=$(( $(date +%s) - start ))
notes="$notes; süre ${duration} sn"
echo "Sonuç: succeeded=$succeeded ($notes)"

if [ -n "$id" ]; then
    wget -q -O /dev/null \
        --header "Authorization: Token ${INTEGRATION_TOKEN}" \
        --header "Content-Type: application/json" \
        --post-data "{\"succeeded\":$succeeded,\"notes\":\"$notes\"}" \
        "$API/api/integrations/backups/$id/restore-test" \
        && echo "OpsFlow'a bildirildi." \
        || echo "UYARI: OpsFlow'a bildirilemedi." >&2
fi

[ "$succeeded" = true ]
