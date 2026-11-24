#!/usr/bin/env bash
# portal 연동 1단계 E2E 한 번에 돌리기: DB 두 개 띄우기 → CTMS 실행 → 시나리오 → 모두 정리
# ctms_api/ 에서: e2e/phase1/run.sh   (jar 를 다시 만들지 않으려면 SKIP_BUILD=1)
set -u
cd "$(dirname "$0")/../.."
WORK=$(mktemp -d)
APP_PID=""

cleanup() {
  [ -n "$APP_PID" ] && kill "$APP_PID" 2>/dev/null
  docker rm -f ctms-p1-portal ctms-p1-db >/dev/null 2>&1
  echo "app log: $WORK/app.log"
}
trap cleanup EXIT

docker rm -f ctms-p1-portal ctms-p1-db >/dev/null 2>&1
docker run -d --name ctms-p1-portal -e MARIADB_ROOT_PASSWORD=root -p 127.0.0.1:33072:3306 mariadb:10.6 >/dev/null || exit 1
docker run -d --name ctms-p1-db -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=ctms -p 127.0.0.1:33071:3306 mysql:8.4 >/dev/null || exit 1
for _ in $(seq 1 60); do
  a=$(docker exec ctms-p1-portal mariadb -uroot -proot -N -e 'select 1' 2>/dev/null)
  b=$(docker exec ctms-p1-db mysql -uroot -proot -N -e 'select 1' 2>/dev/null)
  [ "$a" = 1 ] && [ "$b" = 1 ] && break
  sleep 2
done
docker exec -i ctms-p1-portal mariadb -uroot -proot < e2e/phase1/portal-fake.sql || exit 1
docker exec -i ctms-p1-db mysql -uroot -proot ctms < schema.sql 2>/dev/null || exit 1
docker exec -i ctms-p1-db mysql -uroot -proot ctms < seed/demo-seed.sql 2>/dev/null || exit 1

if [ "${SKIP_BUILD:-0}" != 1 ]; then
  ./gradlew bootJar -q || exit 1
fi

SERVER_PORT=18080 DB_HOST=127.0.0.1 DB_PORT=33071 DB_NAME=ctms DB_USERNAME=root DB_PASSWORD=root \
DB_TIMEZONE=America/New_York JWT_SECRET=$(openssl rand -hex 32) PORTAL_ENABLED=true \
PORTAL_DB_URL='jdbc:mysql://127.0.0.1:33072/epassc5_kcrn_portal?characterEncoding=UTF-8' \
PORTAL_DB_USERNAME=ctms_ro PORTAL_DB_PASSWORD=ctms_ro \
STORAGE_LOCAL_BASE_PATH="$WORK/uploads" LOG_LEVEL=INFO SQL_LOG_LEVEL=WARN \
java -jar build/libs/ctms-0.0.1-SNAPSHOT.jar > "$WORK/app.log" 2>&1 &
APP_PID=$!

for _ in $(seq 1 90); do
  grep -q 'Started CtmsApplication' "$WORK/app.log" && break
  kill -0 "$APP_PID" 2>/dev/null || { echo "CTMS failed to start"; tail -30 "$WORK/app.log"; exit 1; }
  sleep 2
done

python3 e2e/phase1/ctms_login_phase1_test.py
