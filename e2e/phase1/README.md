# portal 연동 1단계 E2E (portal DB 읽기만)

가짜 portal DB(MariaDB)와 CTMS DB(MySQL)를 띄우고, CTMS 를 그 둘에 붙여 로그인 시나리오를 돌린다.
CTMS 는 운영처럼 portal DB 에 **SELECT 만 있는 계정**(`ctms_ro`)으로 붙는다. 시험 마지막에 portal 표 CHECKSUM 이 시험 전과 같은지 본다.

`ctms_api/` 에서 실행한다. 아래 단계를 한 번에 하려면 `e2e/phase1/run.sh` (띄우기 → 실행 → 시험 → 정리).

## 띄우기

```bash
docker run -d --name ctms-p1-portal -e MARIADB_ROOT_PASSWORD=root -p 127.0.0.1:33072:3306 mariadb:10.6
docker run -d --name ctms-p1-db -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=ctms -p 127.0.0.1:33071:3306 mysql:8.4
# 두 DB 가 뜰 때까지 잠시 기다린 뒤
docker exec -i ctms-p1-portal mariadb -uroot -proot < e2e/phase1/portal-fake.sql
docker exec -i ctms-p1-db mysql -uroot -proot ctms < schema.sql
docker exec -i ctms-p1-db mysql -uroot -proot ctms < seed/demo-seed.sql
```

## CTMS 실행

```bash
./gradlew bootJar
SERVER_PORT=18080 DB_HOST=127.0.0.1 DB_PORT=33071 DB_NAME=ctms DB_USERNAME=root DB_PASSWORD=root \
JWT_SECRET=$(openssl rand -hex 32) PORTAL_ENABLED=true \
PORTAL_DB_URL='jdbc:mysql://127.0.0.1:33072/epassc5_kcrn_portal?characterEncoding=UTF-8' \
PORTAL_DB_USERNAME=ctms_ro PORTAL_DB_PASSWORD=ctms_ro \
java -jar build/libs/ctms-0.0.1-SNAPSHOT.jar
```

## 시험

```bash
python3 e2e/phase1/ctms_login_phase1_test.py
```

시나리오를 다시 돌리려면 두 DB 를 지우고 처음부터 띄운다 (F 가 cra3 비밀번호를 바꾸므로).

## 내리기

```bash
docker rm -f ctms-p1-portal ctms-p1-db
```
