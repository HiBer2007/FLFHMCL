"""
OIDC Token 端点测试脚本
连续测试不同的参数组合，找出为什么 refresh_token 没有被返回。
"""

import json
import time
import hashlib
import base64
import hmac
import urllib.request
import urllib.parse
import uuid
import secrets
import http.client
import ssl

# ====== OIDC 配置 ======
CLIENT_ID = "c22FUljpLTZBPGLo"
CLIENT_SECRET = "OlKXDQT0H-v1OJG_d32ncceXw8YSqzIP"
TOKEN_URL = "https://sso.hibernet.top/oidc/token"
AUTH_URL = "https://sso.hibernet.top/oidc/auth"
ISSUER = "https://sso.hibernet.top/oidc"

# 这些是已经用过的 authorization codes，每次测试需要新的
# 每次运行前，需要先在浏览器中手动完成一次OIDC授权，获取新的code
AUTHORIZATION_CODE = None  # 在命令行输入


def b64url(data: bytes) -> str:
    """Base64 URL-safe encoding without padding."""
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")


def create_code_verifier() -> str:
    """Generate PKCE code verifier (S256)."""
    return b64url(secrets.token_bytes(64))


def create_code_challenge(verifier: str) -> str:
    """Generate PKCE code challenge (S256)."""
    return b64url(hashlib.sha256(verifier.encode("ascii")).digest())


def create_client_assertion_jwt(aud: str = None) -> str:
    """
    创建 OIDC Client Secret JWT (HS256) 客户端断言。
    与 HiBerNETService.createClientAssertion() 完全一致。
    """
    if aud is None:
        aud = TOKEN_URL
    now = int(time.time())
    exp = now + 300  # 5分钟后过期
    jti = str(uuid.uuid4())

    header = b64url(json.dumps({"alg": "HS256", "typ": "JWT"}).encode("utf-8"))
    payload_data = {
        "iss": CLIENT_ID,
        "sub": CLIENT_ID,
        "aud": aud,
        "jti": jti,
        "exp": exp,
        "iat": now
    }
    payload = b64url(json.dumps(payload_data, separators=(",", ":")).encode("utf-8"))

    signing_input = f"{header}.{payload}"
    sig = hmac.new(
        CLIENT_SECRET.encode("utf-8"),
        signing_input.encode("utf-8"),
        hashlib.sha256
    ).digest()
    signature = b64url(sig)

    return f"{signing_input}.{signature}"


def post_token(form_data: dict) -> dict:
    """POST to token endpoint and return parsed JSON response."""
    data = urllib.parse.urlencode(form_data).encode("utf-8")
    req = urllib.request.Request(
        TOKEN_URL,
        data=data,
        headers={"Content-Type": "application/x-www-form-urlencoded",
                 "Accept": "application/json"},
        method="POST"
    )
    try:
        ctx = ssl.create_default_context()
        ctx.check_hostname = False
        ctx.verify_mode = ssl.CERT_NONE
        with urllib.request.urlopen(req, context=ctx, timeout=15) as resp:
            body = resp.read().decode("utf-8")
            return resp.status, json.loads(body)
    except urllib.error.HTTPError as e:
        body = e.read().decode("utf-8", errors="replace")
        return e.code, json.loads(body) if body else {"error": "unknown"}
    except Exception as e:
        return 0, {"error": str(e)}


def run_test(desc: str, form_data: dict):
    """Run a single token request test."""
    print(f"\n{'='*60}")
    print(f"[TEST] {desc}")
    print(f"{'='*60}")
    for k, v in form_data.items():
        val = v[:80] + "..." if len(str(v)) > 80 else v
        print(f"  {k}: {val}")
    status, result = post_token(form_data)
    print(f"  HTTP Status: {status}")
    print(f"  Response: {json.dumps(result, indent=2, ensure_ascii=False)}")

    has_refresh = result.get("refresh_token") is not None
    print(f"  >>> refresh_token={'✅ 存在' if has_refresh else '❌ 缺失'}")
    return result


def get_fresh_code_interactive() -> str:
    """
    指导用户在浏览器中完成OIDC授权，获取authorization code。
    """
    verifier = create_code_verifier()
    challenge = create_code_challenge(verifier)
    state = b64url(secrets.token_bytes(32))

    # 构建授权URL
    params = {
        "client_id": CLIENT_ID,
        "response_type": "code",
        "redirect_uri": "http://localhost:29121/auth-response",
        "scope": "openid email profile groups offline_access",
        "code_challenge": challenge,
        "code_challenge_method": "S256",
        "state": state,
        "prompt": "select_account"
    }
    auth_url = f"{AUTH_URL}?{urllib.parse.urlencode(params)}"
    print(f"\n请在浏览器中打开以下URL完成登录：")
    print(f"\n{auth_url}\n")

    # 启动简单的HTTP服务器等待回调
    import socket
    import threading

    code_result = [None]

    def callback_server():
        server = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
        server.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        server.bind(("127.0.0.1", 29121))
        server.listen(1)
        server.settimeout(60)
        print("等待OIDC回调 (http://localhost:29121/auth-response)...")
        try:
            client, _ = server.accept()
            data = client.recv(8192).decode("utf-8")
            # 解析请求行
            first_line = data.split("\r\n")[0]
            path = first_line.split(" ")[1] if len(first_line.split(" ")) > 1 else "/"
            # 发送响应
            resp_body = "<html><body><h1>✅ 认证完成，可以关闭此页面</h1></body></html>"
            resp = (
                "HTTP/1.1 200 OK\r\n"
                "Content-Type: text/html\r\n"
                f"Content-Length: {len(resp_body)}\r\n"
                "Connection: close\r\n\r\n"
                f"{resp_body}"
            )
            client.sendall(resp.encode("utf-8"))
            client.close()

            # 解析code
            from urllib.parse import urlparse, parse_qs
            parsed = urlparse(f"http://localhost{path}")
            qs = parse_qs(parsed.query)
            code = qs.get("code", [None])[0]
            code_result[0] = code
            if code:
                print(f"✅ 收到授权码: {code[:20]}...")
            else:
                print(f"❌ 未收到授权码, path={path}")
        except socket.timeout:
            print("⏰ 等待超时")
        finally:
            server.close()

    t = threading.Thread(target=callback_server, daemon=True)
    t.start()
    t.join(timeout=65)

    if code_result[0]:
        return code_result[0], verifier
    return None, verifier


def main():
    print("=" * 60)
    print("OIDC Token 端点测试 - 排查 refresh_token 缺失原因")
    print("=" * 60)
    print(f"  客户端ID: {CLIENT_ID}")
    print(f"  令牌端点: {TOKEN_URL}")

    # ====== 第一步：获取新的authorization code ======
    print("\n\n>>> 第一步：获取新的 Authorization Code")
    code, verifier = get_fresh_code_interactive()
    if not code:
        print("❌ 未能获取授权码，退出")
        return
    print(f"  授权码: {code[:20]}...")
    print(f"  code_verifier: {verifier[:20]}...")

    # ====== 第二步：测试多种token请求参数组合 ======
    print("\n\n>>> 第二步：测试不同的token请求参数组合")

    # test 1: 标准请求 - 使用 client_secret + PKCE (与当前代码一致)
    run_test("Test 1: client_secret JWT + PKCE (当前代码方式)", {
        "grant_type": "authorization_code",
        "code": code,
        "redirect_uri": "http://localhost:29121/auth-response",
        "client_id": CLIENT_ID,
        "client_assertion_type": "urn:ietf:params:oauth:client-assertion-type:jwt-bearer",
        "client_assertion": create_client_assertion_jwt(),
        "code_verifier": verifier,
    })

    # 获取新的code用于后续测试（每个code只能使用一次）
    print("\n\n>>> 每个测试需要新的code，请重新登录...")
    code, verifier = get_fresh_code_interactive()
    if not code:
        print("⚠️ 无新code，跳过后续测试")
        return

    # test 2: 加 scope=offline_access 显式请求refresh_token
    run_test("Test 2: 显式添加scope", {
        "grant_type": "authorization_code",
        "code": code,
        "redirect_uri": "http://localhost:29121/auth-response",
        "client_id": CLIENT_ID,
        "scope": "offline_access",
        "client_assertion_type": "urn:ietf:params:oauth:client-assertion-type:jwt-bearer",
        "client_assertion": create_client_assertion_jwt(),
        "code_verifier": verifier,
    })

    # test 3: 使用 client_secret 基本认证替代 JWT
    code, verifier = get_fresh_code_interactive()
    if not code:
        return
    run_test("Test 3: client_secret basic auth (无JWT)", {
        "grant_type": "authorization_code",
        "code": code,
        "redirect_uri": "http://localhost:29121/auth-response",
        "client_id": CLIENT_ID,
        "client_secret": CLIENT_SECRET,
        "code_verifier": verifier,
    })

    # test 4: client_secret_post 方式
    code, verifier = get_fresh_code_interactive()
    if not code:
        return
    run_test("Test 4: client_secret_post + scope=offline_access", {
        "grant_type": "authorization_code",
        "code": code,
        "redirect_uri": "http://localhost:29121/auth-response",
        "client_id": CLIENT_ID,
        "client_secret": CLIENT_SECRET,
        "scope": "openid email profile groups offline_access",
        "code_verifier": verifier,
    })

    # test 5: 无PKCE + client_secret JWT
    code, verifier = get_fresh_code_interactive()
    if not code:
        return
    run_test("Test 5: 无PKCE + client_secret JWT", {
        "grant_type": "authorization_code",
        "code": code,
        "redirect_uri": "http://localhost:29121/auth-response",
        "client_id": CLIENT_ID,
        "client_assertion_type": "urn:ietf:params:oauth:client-assertion-type:jwt-bearer",
        "client_assertion": create_client_assertion_jwt(),
    })

    print("\n\n✅ 所有测试完成！")


if __name__ == "__main__":
    main()
