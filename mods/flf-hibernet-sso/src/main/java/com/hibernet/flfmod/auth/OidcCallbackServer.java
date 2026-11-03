/*
 * HiBerNET SSO - HMCL OIDC Authentication Mod
 * Copyright (C) 2026 HiBerNET
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.hibernet.flfmod.auth;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fi.iki.elonen.NanoHTTPD;
import org.jackhuang.hmcl.auth.AuthenticationException;
import org.jackhuang.hmcl.theme.Themes;
import org.jackhuang.hmcl.util.StringUtils;
import org.jackhuang.hmcl.util.io.IOUtils;
import org.jetbrains.annotations.NotNullByDefault;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import static org.jackhuang.hmcl.util.Lang.thread;
import static org.jackhuang.hmcl.util.i18n.I18n.i18n;

/// Local HTTP callback server for OIDC Authorization Code flow with PKCE.
///
/// Listens on localhost for the OIDC authorization code callback
/// after the user completes authentication in the browser.
@NotNullByDefault
public final class OidcCallbackServer extends NanoHTTPD implements AutoCloseable {

    /// The redirect URI path.
    private static final String CALLBACK_PATH = "/auth-response";

    /// Fixed port for the callback server.
    private static final int PORT = 29121;

    /// Whether the server has been stopped (signal for outgoing response threads).
    private volatile boolean stopping = false;

    private final int port;
    private final CompletableFuture<String> future = new CompletableFuture<>();
    private final String codeVerifier;
    private final String state;

    /// Creates and starts the callback server on the fixed port.
    ///
    /// @throws IOException if the port is not available
    public OidcCallbackServer() throws IOException {
        super(PORT);
        LOG.info("[HiBerNET-SSO-DEBUG] OidcCallbackServer 构造函数: 启动回调服务器在端口 " + PORT);

        var encoder = Base64.getUrlEncoder().withoutPadding();
        var random = new SecureRandom();

        // Generate state (CSRF token)
        byte[] stateBytes = new byte[32];
        random.nextBytes(stateBytes);
        this.state = encoder.encodeToString(stateBytes);

        // Generate PKCE code verifier
        byte[] verifierBytes = new byte[64];
        random.nextBytes(verifierBytes);
        this.codeVerifier = encoder.encodeToString(verifierBytes);

        start(NanoHTTPD.SOCKET_READ_TIMEOUT, true);
        this.port = PORT;
    }

    public String getRedirectUri() {
        return String.format("http://localhost:%d%s", port, CALLBACK_PATH);
    }

    /// Returns the PKCE code verifier.
    public String getCodeVerifier() {
        return codeVerifier;
    }

    /// Returns the CSRF state.
    public String getState() {
        return state;
    }

    /// Waits for the authorization code from the OIDC callback.
    ///
    /// @return the authorization code
    /// @throws AuthenticationException if the callback fails or is cancelled
    /// @throws InterruptedException if interrupted while waiting
    public String waitForAuthorizationCode() throws AuthenticationException, InterruptedException {
        LOG.info("[HiBerNET-SSO-DEBUG] waitForAuthorizationCode: 开始等待回调...");
        try {
            String code = future.get();
            LOG.info("[HiBerNET-SSO-DEBUG] waitForAuthorizationCode: 收到授权码=" + (code != null ? code.substring(0, Math.min(10, code.length())) + "..." : "null"));
            return code;
        } catch (ExecutionException e) {
            if (e.getCause() instanceof AuthenticationException) {
                throw (AuthenticationException) e.getCause();
            }
            throw new AuthenticationException("OIDC callback failed", e.getCause());
        }
    }

    @Override
    public Response serve(IHTTPSession session) {
        LOG.info("[HIBERNET-DEBUG] serve: BEGIN - URI=" + session.getUri() + ", Method=" + session.getMethod());
        
        Response ret;

        if (!CALLBACK_PATH.equals(session.getUri())) {
            LOG.warn("[HIBERNET-DEBUG] serve: URI不匹配 " + session.getUri() + " != " + CALLBACK_PATH + ", 返回404");
            ret = newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_HTML, "");
            LOG.info("[HIBERNET-DEBUG] serve: END - 返回404");
            return ret;
        }

        // Parse parameters
        Map<String, String> params = new HashMap<>();
        LOG.info("[HIBERNET-DEBUG] serve: 开始解析参数, 方法=" + session.getMethod());

        if (session.getMethod() == Method.GET) {
            // GET: parameters are in query string, available via getParms()
            Map<String, String> queryParams = session.getParms();
            LOG.info("[HIBERNET-DEBUG] serve: GET方法, getParms()返回=" + (queryParams != null ? queryParams.size() : "null") + "个参数");
            if (queryParams != null) {
                params.putAll(queryParams);
                for (String k : queryParams.keySet()) {
                    LOG.info("[HIBERNET-DEBUG] serve: GET参数 " + k + "=" + queryParams.get(k));
                }
            }
        } else if (session.getMethod() == Method.POST) {
            Map<String, String> files = new HashMap<>();
            try {
                LOG.info("[HIBERNET-DEBUG] serve: POST方法, 开始parseBody");
                session.parseBody(files);
                LOG.info("[HIBERNET-DEBUG] serve: parseBody完成, files=" + files);
            } catch (IOException e) {
                LOG.warn("[HIBERNET-DEBUG] serve: 读取POST body失败: " + e.getMessage());
                e.printStackTrace();
                ret = newFixedLengthResponse(Response.Status.INTERNAL_ERROR, MIME_HTML, "");
                LOG.info("[HIBERNET-DEBUG] serve: END - 返回500");
                return ret;
            } catch (ResponseException re) {
                LOG.warn("[HIBERNET-DEBUG] serve: ResponseException=" + re.getMessage());
                ret = newFixedLengthResponse(re.getStatus(), MIME_PLAINTEXT, re.getMessage());
                LOG.info("[HIBERNET-DEBUG] serve: END - 返回" + re.getStatus());
                return ret;
            }
            // getParms() returns merged query + body parameters after parseBody
            params.putAll(session.getParms());
            LOG.info("[HIBERNET-DEBUG] serve: POST解析完成, 共" + params.size() + "个参数");
        } else {
            LOG.warn("[HIBERNET-DEBUG] serve: 不支持的HTTP方法 " + session.getMethod());
        }

        LOG.info("[HIBERNET-DEBUG] serve: 最终参数keys=" + params.keySet());
        LOG.info("[HIBERNET-DEBUG] serve: 参数值: code=" + params.get("code") + ", state=" + params.get("state")
                + ", iss=" + params.get("iss"));

        // Check for OIDC error
        String error = params.get("error");
        if (error != null) {
            String errorDescription = params.get("error_description");
            String errorMsg = "OIDC error: " + error
                    + (errorDescription != null ? " - " + errorDescription : "");
            LOG.warn("[HIBERNET-DEBUG] serve: OIDC错误=" + errorMsg);
            future.completeExceptionally(new AuthenticationException(errorMsg));
            LOG.info("[HIBERNET-DEBUG] serve: 即将调用sendHtmlPage(error)");
            ret = sendHtmlPage("error", "认证被拒绝",
                    "你在 OIDC 登录页面取消了授权。" + (errorDescription != null ? " " + errorDescription : ""),
                    null, params);
            LOG.info("[HIBERNET-DEBUG] serve: END - 返回错误页面");
            return ret;
        }

        // Validate state
        String receivedState = params.get("state");
        LOG.info("[HIBERNET-DEBUG] serve: 开始验证state, this.state=" + this.state + ", received=" + receivedState);
        if (!this.state.equals(receivedState)) {
            String errMsg = receivedState != null ? "State mismatch (CSRF)" : "Missing state";
            LOG.warn("[HIBERNET-DEBUG] serve: state不匹配, received=" + receivedState + ", expected=" + this.state);
            future.completeExceptionally(new AuthenticationException(errMsg));
            ret = sendHtmlPage("error", "安全验证失败", errMsg, null, params);
            LOG.info("[HIBERNET-DEBUG] serve: END - 返回state错误页面");
            return ret;
        }
        LOG.info("[HIBERNET-DEBUG] serve: state验证通过");

        // Extract authorization code
        String code = params.get("code");
        LOG.info("[HIBERNET-DEBUG] serve: code=" + (code != null ? code.substring(0, Math.min(10, code.length())) + "..." : "null"));

        if (code != null) {
            LOG.info("[HIBERNET-DEBUG] serve: 收到授权码, 开始构建成功页面HTML");
            LOG.info("[HIBERNET-DEBUG] serve: call sendHtmlPage(success)");
            Response resp = sendHtmlPage("success", "认证成功！",
                    "授权码已成功接收，您可以在下方查看回调详情。", code, params);
            LOG.info("[HIBERNET-DEBUG] serve: sendHtmlPage返回, resp=" + (resp != null ? resp.getClass().getName() : "null"));
            LOG.info("[HIBERNET-DEBUG] serve: resp status=" + resp.getStatus() + ", mimeType=" + resp.getMimeType());

            // 先响应再通知
            thread(() -> {
                LOG.info("[HIBERNET-DEBUG] 延迟线程: 开始1500ms等待");
                try { Thread.sleep(1500); } catch (InterruptedException ignored) {}
                LOG.info("[HIBERNET-DEBUG] 延迟线程: 即将complete future");
                future.complete(code);
                LOG.info("[HIBERNET-DEBUG] 延迟线程: future已complete");
            });

            LOG.info("[HIBERNET-DEBUG] serve: END - 返回成功页面");
            return resp;
        }

        String errMsg = "缺少授权码参数";
        LOG.warn("[HIBERNET-DEBUG] serve: 参数中没有code");
        future.completeExceptionally(new AuthenticationException(errMsg));
        LOG.info("[HIBERNET-DEBUG] serve: call sendHtmlPage(no code)");
        ret = sendHtmlPage("error", "认证失败", errMsg, null, params);
        LOG.info("[HIBERNET-DEBUG] serve: END - 返回no_code页面");
        return ret;
    }

    /// Renders a modern styled HTML page showing auth callback details.
    private Response sendHtmlPage(String result, String title, String message,
                                   String code, Map<String, String> allParams) {
        boolean success = "success".equals(result);
        String iconSvg = success
                ? "<svg width='48' height='48' viewBox='0 0 24 24' fill='none' stroke='#10b981' stroke-width='2' stroke-linecap='round' stroke-linejoin='round'><path d='M22 11.08V12a10 10 0 1 1-5.93-9.14'/><polyline points='22 4 12 14.01 9 11.01'/></svg>"
                : "<svg width='48' height='48' viewBox='0 0 24 24' fill='none' stroke='#ef4444' stroke-width='2' stroke-linecap='round' stroke-linejoin='round'><circle cx='12' cy='12' r='10'/><line x1='15' y1='9' x2='9' y2='15'/><line x1='9' y1='9' x2='15' y2='15'/></svg>";
        String color = success ? "#059669" : "#dc2626";
        String bgColor = success ? "#ecfdf5" : "#fef2f2";
        String h1Color = success ? "#059669" : "#dc2626";

        // Build params table rows
        StringBuilder sb = new StringBuilder(8192);
        sb.append("<!DOCTYPE html><html lang='zh-CN'><head><meta charset='UTF-8'>")
          .append("<meta name='viewport' content='width=device-width,initial-scale=1'>")
          .append("<title>HiBerNET SSO - ").append(success ? "认证成功" : "认证失败").append("</title>")
          .append("<style>")
          .append("*{box-sizing:border-box;margin:0;padding:0}")
          .append("body{font-family:-apple-system,BlinkMacSystemFont,'Segoe UI','PingFang SC','Microsoft YaHei',sans-serif;")
          .append("display:flex;justify-content:center;align-items:center;min-height:100vh;")
          .append("margin:0;background:linear-gradient(135deg,#f0f4ff 0%,#e8ecf8 100%);}")
          .append(".card{background:#fff;border-radius:20px;padding:0;text-align:center;")
          .append("box-shadow:0 8px 40px rgba(0,0,0,.10);max-width:560px;width:90%;overflow:hidden;}")
          .append(".card-header{padding:32px 40px 24px;background:").append(bgColor).append(";border-bottom:1px solid rgba(0,0,0,.06);}")
          .append(".icon-wrap{width:64px;height:64px;border-radius:32px;background:#fff;")
          .append("display:inline-flex;align-items:center;justify-content:center;box-shadow:0 2px 8px rgba(0,0,0,.06);}")
          .append("h1{font-size:22px;margin:16px 0 4px;color:").append(h1Color).append(";font-weight:700;}")
          .append("p{color:#6b7280;margin:0 0 4px;line-height:1.6;font-size:14px;}")
          .append(".card-body{padding:24px 40px 32px;text-align:left;}")
          .append(".section-title{font-size:13px;font-weight:600;color:#374151;text-transform:uppercase;")
          .append("letter-spacing:.5px;margin:20px 0 10px;}")
          .append(".section-title:first-child{margin-top:0;}")
          .append("table{width:100%;border-collapse:collapse;background:#f9fafb;border-radius:10px;overflow:hidden;}")
          .append("tr:not(:last-child){border-bottom:1px solid #e5e7eb;}")
          .append("td{padding:10px 14px;font-size:13px;vertical-align:top;}")
          .append("td.key{color:#6b7280;font-weight:500;white-space:nowrap;width:100px;}")
          .append("td.val{color:#111827;font-family:'SF Mono','Fira Code','Consolas',monospace;word-break:break-all;}")
          .append("code{background:#e5e7eb;padding:2px 6px;border-radius:4px;font-size:12px;}")
          .append(".actions{padding:0 40px 32px;text-align:center;}")
          .append(".btn{display:inline-flex;align-items:center;gap:8px;padding:10px 28px;border-radius:12px;")
          .append("background:").append(color).append(";color:#fff;border:none;font-size:14px;font-weight:500;")
          .append("cursor:pointer;transition:opacity .2s,transform .1s;}")
          .append(".btn:hover{opacity:.9;transform:translateY(-1px);}")
          .append(".btn:active{transform:translateY(0);}")
          .append(".btn svg{width:18px;height:18px;fill:none;stroke:currentColor;}")
          .append("@media(prefers-color-scheme:dark){body{background:linear-gradient(135deg,#1e1e2e 0%,#181825 100%);}")
          .append(".card{background:#2a2a3e;}")
          .append(".card-header{background:").append(success ? "#064e3b" : "#450a0a").append(";border-bottom-color:#333;}")
          .append("h1{color:").append(success ? "#34d399" : "#f87171").append(";}")
          .append("p,.section-title{color:#9ca3af;}")
          .append("table{background:#1e1e30;}")
          .append("tr:not(:last-child){border-bottom-color:#374151;}")
          .append("td.key{color:#9ca3af;}td.val{color:#e5e7eb;}}")
          .append("</style></head><body>")
          .append("<div class='card'>")
          .append("<div class='card-header'><div class='icon-wrap'>").append(iconSvg).append("</div>")
          .append("<h1>").append(escapeHtml(title)).append("</h1>")
          .append("<p>").append(escapeHtml(message)).append("</p></div>")
          .append("<div class='card-body'>")
          .append("<div class='section-title'>回调参数</div>")
          .append("<table>");

        // Build params table rows
        if (allParams != null && !allParams.isEmpty()) {
            for (Map.Entry<String, String> entry : allParams.entrySet()) {
                String val = escapeHtml(entry.getValue());
                if (val.length() > 80) val = "<code>" + val.substring(0, 40) + "...</code>";
                sb.append("<tr><td class='key'>").append(escapeHtml(entry.getKey()))
                  .append("</td><td class='val'>").append(val).append("</td></tr>");
            }
        }

        sb.append("</table>");

        if (code != null) {
            sb.append("<div class='section-title'>授权码</div><table><tr><td class='key'>code</td>")
              .append("<td class='val'><code>").append(escapeHtml(code)).append("</code></td></tr></table>");
        }

        sb.append("</div></div>")
          .append("<div class='actions'><button class='btn' onclick='window.close()'>")
          .append("<svg viewBox='0 0 24 24'><path d='M18 6L6 18M6 6l12 12'/></svg>关闭窗口</button></div>")
          .append("</div><script>try{window.close()}catch(e){}</script></body></html>");

        return newFixedLengthResponse(Response.Status.OK, "text/html; charset=UTF-8", sb.toString());
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#039;");
    }

    @Override
    public void close() {
        LOG.info("[HiBerNET-SSO-DEBUG] close: 关闭回调服务器, stopping=true");
        stopping = true;
        if (!future.isDone()) {
            LOG.info("[HiBerNET-SSO-DEBUG] close: future未完成, 以异常完成");
            future.completeExceptionally(new AuthenticationException("OIDC callback server closed"));
        } else {
            LOG.info("[HiBerNET-SSO-DEBUG] close: future已完成");
        }
        LOG.info("[HiBerNET-SSO-DEBUG] close: 调用 stop() 停止HTTP服务器");
        try { stop(); } catch (Exception ignored) {}
    }

    private static final Logger LOG = LogManager.getLogger(OidcCallbackServer.class);

    static {
        LOG.info("[HiBerNET-SSO-DEBUG] OidcCallbackServer 类已加载");
    }

    private static Map<String, String> mapOf(org.jackhuang.hmcl.util.Pair<String, String>... pairs) {
        java.util.Map<String, String> result = new java.util.HashMap<>();
        for (org.jackhuang.hmcl.util.Pair<String, String> p : pairs) {
            if (p != null) result.put(p.getKey(), p.getValue());
        }
        return result;
    }
}
