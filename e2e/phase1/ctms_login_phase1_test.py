"""portal 연동 1단계 E2E — portal DB 읽기만 (2026-11-24)

확인하는 것: portal 계정 로그인(SELECT) — 이메일로 먼저 찾고 없으면 아이디로,
portal 잠김·탈퇴·IP 차단 존중, 실패 문구에 남은 횟수 없음,
portal 계정 비밀번호 변경 거부, CTMS 전용 계정은 그대로, 그리고 portal DB 가 한 글자도 바뀌지 않음.

준비·실행은 e2e/phase1/README.md.
"""
import json, subprocess, sys, urllib.request, urllib.error

BASE = "http://localhost:18080"
results = []


def call(method, path, body=None, token=None, xff=None):
    req = urllib.request.Request(BASE + path, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    if xff:
        req.add_header("X-Forwarded-For", xff)
    data = json.dumps(body).encode() if body is not None else None
    try:
        with urllib.request.urlopen(req, data, timeout=30) as r:
            return r.status, json.loads(r.read() or b"{}")
    except urllib.error.HTTPError as e:
        raw = e.read()
        try:
            return e.code, json.loads(raw)
        except Exception:
            return e.code, {"raw": raw[:200].decode(errors="ignore")}


def check(name, cond, detail=""):
    results.append((name, bool(cond)))
    print(("PASS " if cond else "FAIL ") + name + ("" if cond else f"  -> {detail}"))


def login(email, pw, xff="10.9.9.9"):
    return call("POST", "/api/auth/login", {"email": email, "password": pw}, xff=xff)


def token_of(resp):
    return (resp[1].get("data") or {}).get("accessToken")


def msg(resp):
    return resp[1].get("message") or ""


def sql(container, client, db, q):
    out = subprocess.run(["docker", "exec", container, client, "-uroot", "-proot", "-N", "-B", db, "-e", q],
                         capture_output=True, text=True)
    return out.stdout.strip()


def portal(q):
    return sql("ctms-p1-portal", "mariadb", "epassc5_kcrn_portal", q)


def ctms(q):
    return sql("ctms-p1-db", "mysql", "ctms", q)


def portal_snapshot():
    return portal("CHECKSUM TABLE user, user_login_fail")


before = portal_snapshot()

# ── A 로컬 계정 (portal 에 없음) ───────────────────────────
r = login("admin@ctms.com", "password")
check("A 로컬 관리자 로그인 200", r[0] == 200, r)
r = login("admin@ctms.com", "wrong")
check("A 로컬 관리자 틀림 401", r[0] == 401, r)

# ── B portal 계정 로그인 ──────────────────────────────────
r = login("puser@test.com", "Portal#123")
check("B portal 계정 로그인 200", r[0] == 200, r)
pu = token_of(r)
linked = ctms("SELECT portal_user_id FROM user WHERE email='puser@test.com'")
check("B CTMS 계정이 portal idx 101 로 연결", linked == "101", linked)
me = call("GET", "/api/users/me", token=pu)
check("B /users/me 200", me[0] == 200, me)

# ── C 틀린 비밀번호: 세지 않고 문구 하나 ──────────────────
codes, msgs = [], []
for _ in range(6):
    r = login("puser@test.com", "wrong", xff="10.0.0.4")
    codes.append(r[0]); msgs.append(msg(r))
check("C 6번 틀려도 모두 401 (잠기지 않음)", codes == [401] * 6, codes)
check("C 문구에 남은 횟수 없음", all(m == "Invalid email or password." for m in msgs), msgs[:2])
check("C 그 뒤 맞는 비밀번호 200", login("puser@test.com", "Portal#123", xff="10.0.0.4")[0] == 200)
r = login("pfail@test.com", "Portal#123")
check("C portal fail_count 가 2 인 계정도 로그인 200", r[0] == 200, r)

# ── D portal 상태 존중 (읽기) ─────────────────────────────
r = login("plock@test.com", "Portal#123")
check("D portal 에서 잠긴 계정 423", r[0] == 423, r)
r = login("prevoked@test.com", "Portal#123")
check("D portal 에서 탈퇴한 계정 401", r[0] == 401, r)
r = login("admin@ctms.com", "password", xff="10.0.0.3")
check("D portal 실패 11건 쌓인 IP 는 로컬 계정도 429", r[0] == 429, r)
check("D 다른 IP 는 200", login("admin@ctms.com", "password", xff="10.0.0.5")[0] == 200)
r = login("nobody@test.com", "x")
check("D 어디에도 없는 계정 401", r[0] == 401, r)

# ── E portal 비밀번호 변환 규칙 ───────────────────────────
check("E 앞뒤 공백은 지우고 비교 200", login("puser@test.com", "  Portal#123 ")[0] == 200)
check("E 역슬래시는 지우고 비교 200", login("pslash@test.com", "ab\\cd")[0] == 200)

# ── H portal 아이디가 이메일이 아닌 계정 — 이메일로 로그인 ──
r = login("jdoe@test.com", "Portal#123")
check("H 아이디 jdoe 계정을 이메일로 로그인 200", r[0] == 200, r)
row = ctms("SELECT portal_user_id, LOWER(email) FROM user WHERE portal_user_id=107")
check("H CTMS 계정이 portal idx 107, 이메일 jdoe@test.com 으로 생김", row == "107\tjdoe@test.com", row)
check("H 이메일 대소문자 달라도 200", login("JDOE@test.com", "Portal#123")[0] == 200)
r = login("jdoe@test.com", "wrong")
check("H 이메일로 찾았지만 비밀번호 틀림 401", r[0] == 401, r)
r = login("kim@test.com", "Portal#123")
check("H 같은 이메일 탈퇴+활성 → 활성 계정(109)으로 200", r[0] == 200, r)
check("H 연결된 portal idx 109", ctms("SELECT portal_user_id FROM user WHERE email='kim@test.com'") == "109")
r = login("dup@test.com", "Portal#123")
check("H 같은 이메일 활성 계정 둘 → 401", r[0] == 401, r)
r = login("noemail@test.com", "Portal#123")
check("H 이메일 칸 빈 계정은 아이디로 찾아 200", r[0] == 200, r)
r = login("gone@test.com", "Portal#123")
check("H 이메일로 찾았는데 탈퇴 → 401", r[0] == 401, r)
r = login("jlock@test.com", "Portal#123")
check("H 이메일로 찾았는데 잠김 → 423", r[0] == 423, r)

# ── F 비밀번호 변경 ───────────────────────────────────────
r = call("PUT", "/api/users/me/password", {"currentPassword": "Portal#123", "newPassword": "NewPortal#1"}, token=pu)
check("F portal 계정 비밀번호 변경 400", r[0] == 400, r)
check("F 문구: portal 에서 변경", "in the portal" in msg(r), msg(r))
check("F 거부 뒤에도 기존 토큰 유효", call("GET", "/api/users/me", token=pu)[0] == 200)
check("F 예전 비밀번호로 계속 로그인", login("puser@test.com", "Portal#123")[0] == 200)

c3 = token_of(login("cra3@ctms.com", "password", xff="10.0.0.7"))
r = call("PUT", "/api/users/me/password", {"currentPassword": "password", "newPassword": "Local#Pass1"}, token=c3)
check("F CTMS 전용 계정 비밀번호 변경 200", r[0] == 200, r)
check("F 새 비밀번호 로그인 200", login("cra3@ctms.com", "Local#Pass1", xff="10.0.0.7")[0] == 200)
check("F 예전 비밀번호 401", login("cra3@ctms.com", "password", xff="10.0.0.7")[0] == 401)

# ── I portal 연결은 쓸 때만 — 끝나면 바로 닫고, 동시에 몰려도 차례로 처리 ──
import threading
codes = []
def one_login():
    codes.append(login("puser@test.com", "Portal#123", xff="10.0.0.8")[0])
threads = [threading.Thread(target=one_login) for _ in range(5)]
for t in threads: t.start()
for t in threads: t.join()
check("I 동시 로그인 5건 모두 200 (연결 1개로 차례로)", codes == [200] * 5, codes)
open_conns = portal("SELECT COUNT(*) FROM information_schema.PROCESSLIST WHERE USER='ctms_ro'")
check("I 로그인이 끝나면 portal 연결이 남아 있지 않음", open_conns == "0", open_conns)

# ── G portal DB 는 그대로 ─────────────────────────────────
after = portal_snapshot()
check("G portal user·user_login_fail 내용이 시험 전과 같음", before == after, f"{before} / {after}")
row = portal("SELECT fail_count, locked FROM user WHERE id='puser@test.com'")
check("G puser fail_count 0, locked N 그대로", row == "0\tN", row)

failed = [n for n, ok in results if not ok]
print(f"\n{len(results) - len(failed)}/{len(results)} passed")
sys.exit(1 if failed else 0)
