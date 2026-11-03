"""
OIDC Token 端点测试 — 单次交互，测试 prompt=consent 对 refresh_token 的影响
"""

import json, time, hashlib, base64, hmac, urllib.request, urllib.parse
import uuid, secrets, socket, threading, ssl

CLIENT_ID = "c22FUljpLTZBPGLo"
CLIENT_SECRET = "OlKXDQT0H-v1OJG_d32ncceXw8YSqzIP"
TOKEN_URL = "https://sso.hibernet.top/oidc/token"
AUTH_URL = "https://sso.hibernet.top/oidc/auth"


def b64url(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")

def create_client_assertion_jwt():
    now = int(time.time())
    header = b64url(json.dumps({"alg": "HS256", "typ": "JWT"}).encode("utf-8"))
    payload_data = {"iss": CLIENT_ID, "sub": CLIENT_ID, "aud": TOKEN_URL,
                    "jti": str(uuid.uuid4()), "exp": now + 300, "iat": now}
    payload = b64url(json.dumps(payload_data, separators=(",", ":")).encode("utf-8"))
    sig = hmac.new(CLIENT_SECRET.encode("utf-8"), f"{header}.{payload}".encode("utf-8"), hashlib.sha256).digest()
    return f"{header}.{payload}.{b64url(sig)}"


def wait_for_callback(timeout=60):
    """启动本地服务器等待OIDC回调，返回 (code, verifier) 或 None"""
    verifier = b64url(secrets.token_bytes(64))
    code_challenge = b64url(hashlib.sha256(verifier.encode("ascii")).digest())
    state = b64url(secrets.token_bytes(32))
    result = [None]

    def server_thread():
        srv = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
        srv.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        srv.bind(("127.0.0.1", 29121))
        srv.listen(1)
        srv.settimeout(timeout)
        try:
            client, _ = srv.accept()
            data = client.recv(8192).decode("utf-8")
            path = data.split("\r\n")[0].split(" ")[1] if len(data.split("\r\n")[0].split(" ")) > 1 else "/"
            resp_body = "<html><body><h1>✅ OK</h1></body></html>"
            client.sendall(f"HTTP/1.1 200 OK\r\nContent-Type: text/html\r\nContent-Length: {len(resp_body)}\r\nConnection: close\r\n\r\n{resp_body}".encode())
            client.close()
            from urllib.parse import urlparse, parse_qs
            qs = parse_qs(urlparse(f"http://localhost{path}").query)
            result[0] = (qs.get("code", [None])[0], verifier)
        except socket.timeout:
            pass
        finally:
            srv.close()

    t = threading.Thread(target=server_thread, daemon=True)
    t.start()

    # 构建授权URL
    params = {
        "client_id": CLIENT_ID,
        "response_type": "code",
        "redirect_uri": "http://localhost:29121/auth-response",
        "scope": "openid email profile groups offline_access",
        "code_challenge": code_challenge,
        "code_challenge_method": "S256",
        "state": state,
        "prompt": "consent",           # ⭐ 关键：要求用户显式同意
    }
    auth_url = f"{AUTH_URL}?{urllib.parse.urlencode(params)}"
    print(f"\n🌐 请在浏览器中打开以下URL完成登录：\n\n{auth_url}\n")
    t.join(timeout=timeout + 5)
    return result[0]


def post_token(form: dict) -> tuple:
    data = urllib.parse.urlencode(form).encode("utf-8")
    req = urllib.request.Request(TOKEN_URL, data=data,
        headers={"Content-Type": "application/x-www-form-urlencoded", "Accept": "application/json"})
    try:
        ctx = ssl.create_default_context(); ctx.check_hostname = False; ctx.verify_mode = ssl.CERT_NONE
        with urllib.request.urlopen(req, context=ctx, timeout=15) as r:
            return r.status, json.loads(r.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read().decode("utf-8", errors="replace"))


def test(desc, form):
    print(f"\n{'='*60}")
    print(f"TEST: {desc}")
    print(f"{'='*60}")
    s, r = post_token(form)
    rt = r.get("refresh_token")
    scope = r.get("scope", "")
    print(f"  HTTP: {s}")
    print(f"  scope: {scope}")
    print(f"  refresh_token: {'✅ 存在 (长度=' + str(len(rt)) + ')' if rt else '❌ 缺失'}")
    print(f"  access_token: {'✅' if r.get('access_token') else '❌'}")
    print(f"  完整响应: {json.dumps(r, indent=2, ensure_ascii=False)[:500]}")
    return rt


# ========== 测试1：prompt=consent + client_secret JWT + PKCE ==========
print("=" * 60)
print("🔄 步骤1: 在浏览器中完成OIDC登录 (prompt=consent)")
print("=" * 60)
code_verifier = wait_for_callback()
if not code_verifier or not code_verifier[0]:
    print("❌ 未获取到授权码")
    exit(1)

code, verifier = code_verifier
print(f"✅ 获取到授权码: {code[:20]}...")

test("prompt=consent + JWT断言 + PKCE", {
    "grant_type": "authorization_code",
    "code": code,
    "redirect_uri": "http://localhost:29121/auth-response",
    "client_id": CLIENT_ID,
    "client_assertion_type": "urn:ietf:params:oauth:client-assertion-type:jwt-bearer",
    "client_assertion": create_client_assertion_jwt(),
    "code_verifier": verifier,
})

# ========== 测试2：如果没出refresh_token，再试 token 请求加 scope ==========
refresh = None
if not refresh:
    print("\n\n🔄 步骤2: 再试一次，token请求中加 scope=offline_access")
    code_verifier2 = wait_for_callback()
    if code_verifier2 and code_verifier2[0]:
        code2, verifier2 = code_verifier2
        refresh = test("token请求加scope=offline_access", {
            "grant_type": "authorization_code",
            "code": code2,
            "redirect_uri": "http://localhost:29121/auth-response",
            "client_id": CLIENT_ID,
            "scope": "offline_access",
            "client_assertion_type": "urn:ietf:params:oauth:client-assertion-type:jwt-bearer",
            "client_assertion": create_client_assertion_jwt(),
            "code_verifier": verifier2,
        })

# ========== 测试3：用 client_secret 替代 JWT ==========
if not refresh:
    print("\n\n🔄 步骤3: 用 client_secret 替代 JWT")
    code_verifier3 = wait_for_callback()
    if code_verifier3 and code_verifier3[0]:
        code3, verifier3 = code_verifier3
        refresh = test("client_secret + prompt=consent + scope=offline_access", {
            "grant_type": "authorization_code",
            "code": code3,
            "redirect_uri": "http://localhost:29121/auth-response",
            "client_id": CLIENT_ID,
            "client_secret": CLIENT_SECRET,
            "scope": "openid email profile groups offline_access",
            "code_verifier": verifier3,
        })

if refresh:
    print(f"\n\n🎉 找到了！refresh_token = {refresh[:30]}...")
else:
    print("\n\n❌ 所有测试均未获得 refresh_token")
    print("  可能原因：服务端未为该客户端启用 offline_access/refresh_token")
    print("  请检查 OIDC 服务端 (sso.hibernet.top) 的客户端配置")
