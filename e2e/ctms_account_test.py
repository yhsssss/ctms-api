"""CTMS 계정 기능 E2E (2026-11-17, portal DB 직접 접근(JDBC) 시절 그대로 보관)

portal API 전환(계획 Task 8) 때 portal DB 조회 부분을 e2e/portal 가짜 DB 로 바꿔 다시 쓴다.
실행: python3 e2e/ctms_account_test.py <JWT_SECRET>
"""
import base64, hashlib, hmac, json, subprocess, sys, time, urllib.request, urllib.error

BASE = "http://localhost:18080"
SECRET = sys.argv[1]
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
    return resp[1].get("data", {}).get("accessToken")


def sql(container, client, db, q):
    out = subprocess.run(["docker", "exec", container, client, "-uroot", "-proot", "-N", "-B", db, "-e", q],
                         capture_output=True, text=True)
    return out.stdout.strip()


def portal(q):
    return sql("ctms-acct-portal", "mariadb", "epassc5_kcrn_portal", q)


def ctms(q):
    return sql("ctms-acct-db", "mysql", "ctms", q)


def b64(d):
    return base64.urlsafe_b64encode(d).rstrip(b"=").decode()


def legacy_token(user_id, role):
    """이 기능 전 형식 — ver claim 없음"""
    h = b64(json.dumps({"alg": "HS256"}).encode())
    now = int(time.time())
    p = b64(json.dumps({"sub": str(user_id), "role": role, "iat": now, "exp": now + 3600}).encode())
    sig = b64(hmac.new(SECRET.encode(), f"{h}.{p}".encode(), hashlib.sha256).digest())
    return f"{h}.{p}.{sig}"


# ── A/B 로컬 로그인·로그아웃 ──────────────────────────────
r = login("admin@ctms.com", "password")
check("A 로컬 관리자 로그인", r[0] == 200, r)
admin = token_of(r)
check("A /users/me", call("GET", "/api/users/me", token=admin)[0] == 200)

legacy = legacy_token(1, "ADMIN")
check("M ver 없는 예전 토큰도 통함", call("GET", "/api/users/me", token=legacy)[0] == 200)

r = call("POST", "/api/auth/logout", token=admin)
check("B 로그아웃 200", r[0] == 200, r)
check("B 로그아웃한 토큰 401", call("GET", "/api/users/me", token=admin)[0] == 401)
check("M 로그아웃 후 예전 토큰도 401", call("GET", "/api/users/me", token=legacy)[0] == 401)
check("B 토큰 없이 로그아웃도 200", call("POST", "/api/auth/logout")[0] == 200)
admin = token_of(login("admin@ctms.com", "password"))
check("B 다시 로그인한 토큰 200", call("GET", "/api/users/me", token=admin)[0] == 200)

# ── C 비활성화 즉시 끊김 ─────────────────────────────────
cra1 = token_of(login("cra1@ctms.com", "password"))
check("C cra1 토큰 200", call("GET", "/api/users/me", token=cra1)[0] == 200)
call("POST", "/api/admin/users/7/deactivate", token=admin)
check("C 비활성화 직후 cra1 토큰 401", call("GET", "/api/users/me", token=cra1)[0] == 401)
r = login("cra1@ctms.com", "password")
check("C 비활성 계정 로그인 403", r[0] == 403, r)
call("POST", "/api/admin/users/7/activate", token=admin)
check("C 다시 활성화해도 예전 토큰 401", call("GET", "/api/users/me", token=cra1)[0] == 401)
check("C 재로그인 200", login("cra1@ctms.com", "password")[0] == 200)

# ── D 비활성 사용자 목록·배정 ─────────────────────────────
call("POST", "/api/admin/users/8/deactivate", token=admin)
r = call("GET", "/api/users?role=CRA", token=admin)
ids = [u["id"] for u in r[1]["data"]]
check("D 배정 목록(role=CRA)에 비활성 없음", 8 not in ids and 7 in ids, ids)
r = call("GET", "/api/users", token=admin)
ids = [u["id"] for u in r[1]["data"]]
check("D 배정 목록(전체)에 비활성 없음", 8 not in ids, ids)
r = call("GET", "/api/admin/users", token=admin)
ids = [u["id"] for u in r[1]["data"]]
check("D 관리자 목록에는 비활성 남음", 8 in ids)
study = ctms("SELECT s.id FROM study s WHERE NOT EXISTS (SELECT 1 FROM study_member m WHERE m.study_id=s.id AND m.user_id=8) LIMIT 1")
r = call("POST", f"/api/studies/{study}/members/8", token=admin)
check("D 비활성 사용자 멤버 배정 거부 400", r[0] == 400 and "inactive" in r[1].get("message", ""), r)
pair = ctms("SELECT ss.study_id, ss.site_id FROM study_site ss JOIN study_member m ON m.study_id=ss.study_id AND m.user_id=8 LIMIT 1")
if pair:
    sid, site = pair.split()
    r = call("PATCH", f"/api/studies/{sid}/sites/{site}/cra", {"craId": 8}, token=admin)
    check("D 비활성 CRA 사이트 담당 지정 거부 400", r[0] == 400, r)
r = call("GET", f"/api/studies/{study}/members", token=admin)
check("D 멤버 응답에 isActive", r[0] == 200 and all("isActive" in m for m in r[1]["data"]), r[1].get("data", [])[:1])
call("POST", "/api/admin/users/8/activate", token=admin)

# ── E portal 관리자 ≠ CTMS 관리자 ─────────────────────────
r = login("padmin@test.com", "Portal#123", xff="10.0.0.1")
check("E portal 로그인 성공", r[0] == 200, r)
pad = token_of(r)
me = call("GET", "/api/users/me", token=pad)
check("E portal 계정 생성(역할 없음)", me[0] == 200 and me[1]["data"]["role"] is None
      and me[1]["data"]["portalRole"] == "Administrator", me)
check("E portal Administrator 는 CTMS 관리자 아님 (403)", call("GET", "/api/admin/users", token=pad)[0] == 403)

# ── F 실패 5회 잠금 ──────────────────────────────────────
msgs = []
for i in range(4):
    r = login("plock@test.com", "wrong", xff="10.0.0.2")
    msgs.append((r[0], r[1].get("message")))
check("F 1~4회 401 + 남은 횟수", [m[0] for m in msgs] == [401] * 4
      and "4 attempt" in msgs[0][1] and "1 attempt" in msgs[3][1], msgs)
r = login("plock@test.com", "wrong", xff="10.0.0.2")
check("F 5회째 423 잠김 안내", r[0] == 423 and "failed to log in 5 times" in r[1].get("message", ""), r)
r = login("plock@test.com", "Portal#123", xff="10.0.0.2")
check("F 잠긴 뒤 맞는 비밀번호도 423", r[0] == 423, r)
row = portal("SELECT locked, fail_count, locked_dt IS NOT NULL FROM user WHERE id='plock@test.com'")
check("F portal DB locked=Y, fail_count=5, locked_dt", row.split() == ["Y", "5", "1"], row)
cnt = portal("SELECT COUNT(*) FROM user_login_fail WHERE ip='10.0.0.2'")
check("F user_login_fail 5건 (잠긴 시도는 기록 안 함)", cnt == "5", cnt)

# ── L 성공 시 fail_count 0 ───────────────────────────────
login("puser@test.com", "wrong", xff="10.0.0.4")
before = portal("SELECT fail_count FROM user WHERE id='puser@test.com'")
r = login("puser@test.com", "  Portal#123 ", xff="10.0.0.4")
after = portal("SELECT fail_count FROM user WHERE id='puser@test.com'")
check("H 앞뒤 공백은 portal 처럼 무시", r[0] == 200, r)
check("L 성공하면 fail_count 1 → 0", (before, after) == ("1", "0"), (before, after))
r = login("pslash@test.com", "ab\\cd", xff="10.0.0.4")
check("H 역슬래시는 portal 처럼 제거하고 비교", r[0] == 200, r)

# ── G IP 제한 ────────────────────────────────────────────
codes = [login("nobody@test.com", "x", xff="10.0.0.3")[0] for _ in range(11)]
check("G 11회 실패까지 401", codes == [401] * 11, codes)
r = login("admin@ctms.com", "password", xff="10.0.0.3")
check("G 12번째는 맞는 비밀번호도 429", r[0] == 429, r)
check("G 다른 IP 는 영향 없음", login("admin@ctms.com", "password", xff="10.0.0.5")[0] == 200)

# ── I portal 계정 비밀번호 변경 ──────────────────────────
pu = token_of(login("puser@test.com", "Portal#123", xff="10.0.0.6"))
pu2 = token_of(login("puser@test.com", "Portal#123", xff="10.0.0.6"))
r = call("PUT", "/api/users/me/password", {"currentPassword": "nope", "newPassword": "NewPortal#1"}, token=pu)
check("I 현재 비밀번호 틀림 400", r[0] == 400 and "Current password" in r[1].get("message", ""), r)
r = call("PUT", "/api/users/me/password", {"currentPassword": "Portal#123", "newPassword": " NewPortal#1"}, token=pu)
check("I 앞 공백 새 비밀번호 거부 400", r[0] == 400, r)
r = call("PUT", "/api/users/me/password", {"currentPassword": "Portal#123", "newPassword": "New\\Portal1"}, token=pu)
check("I 역슬래시 새 비밀번호 거부 400", r[0] == 400, r)
r = call("PUT", "/api/users/me/password", {"currentPassword": "Portal#123", "newPassword": "short"}, token=pu)
check("I 8자 미만 거부 400", r[0] == 400, r)
r = call("PUT", "/api/users/me/password", {"currentPassword": "Portal#123", "newPassword": "NewPortal#1"}, token=pu)
check("I 역할 없는 portal 계정도 변경 200", r[0] == 200, r)
new_tok = token_of(r)
check("I 응답 새 토큰 200", call("GET", "/api/users/me", token=new_tok)[0] == 200)
check("I 바꾸기 전 토큰 401", call("GET", "/api/users/me", token=pu)[0] == 401)
check("I 다른 기기 토큰도 401", call("GET", "/api/users/me", token=pu2)[0] == 401)
h = portal("SELECT password = MD5('NewPortal#1') FROM user WHERE id='puser@test.com'")
check("I portal DB 비밀번호가 MD5(새 비밀번호)", h == "1", h)
check("I 새 비밀번호로 로그인", login("puser@test.com", "NewPortal#1", xff="10.0.0.6")[0] == 200)
check("I 예전 비밀번호 거부", login("puser@test.com", "Portal#123", xff="10.0.0.6")[0] == 401)

# ── J 로컬 계정 비밀번호 변경 ────────────────────────────
c3 = token_of(login("cra3@ctms.com", "password", xff="10.0.0.7"))
r = call("PUT", "/api/users/me/password", {"currentPassword": "password", "newPassword": "password"}, token=c3)
check("J 같은 비밀번호 거부 400", r[0] == 400, r)
r = call("PUT", "/api/users/me/password", {"currentPassword": "password", "newPassword": "Local#Pass1"}, token=c3)
check("J 로컬 계정 변경 200", r[0] == 200, r)
check("J 새 비밀번호 로그인", login("cra3@ctms.com", "Local#Pass1", xff="10.0.0.7")[0] == 200)
check("J 예전 비밀번호 거부", login("cra3@ctms.com", "password", xff="10.0.0.7")[0] == 401)
check("J 토큰 없이 변경 401", call("PUT", "/api/users/me/password",
                                {"currentPassword": "a", "newPassword": "bbbbbbbb"})[0] == 401)

failed = [n for n, ok in results if not ok]
print(f"\n{len(results) - len(failed)}/{len(results)} passed")
sys.exit(1 if failed else 0)
