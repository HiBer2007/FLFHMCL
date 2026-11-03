package com.hibernet.flfmod.auth;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * 完全独立的 OIDC 回调 HTTP 服务器。
 * 不依赖任何第三方库和 HMCL 类，仅使用 JDK 标准库。
 * 监听 localhost 的固定端口，等待 OIDC 认证服务器的回调请求。
 */
public final class IndependentCallbackServer implements AutoCloseable {

    private static final int PORT = 29121;
    private static final Logger LOG = LogManager.getLogger(IndependentCallbackServer.class);

    private final CompletableFuture<String> future = new CompletableFuture<>();
    private final String codeVerifier;
    private final String state;
    private volatile java.net.ServerSocket serverSocket;
    private volatile Thread serverThread;
    private volatile boolean running = false;

    public IndependentCallbackServer() throws IOException {
        var encoder = Base64.getUrlEncoder().withoutPadding();
        var random = new SecureRandom();

        byte[] stateBytes = new byte[32];
        random.nextBytes(stateBytes);
        this.state = encoder.encodeToString(stateBytes);

        byte[] verifierBytes = new byte[64];
        random.nextBytes(verifierBytes);
        this.codeVerifier = encoder.encodeToString(verifierBytes);

        startServer();
    }

    private void startServer() throws IOException {
        serverSocket = new java.net.ServerSocket();
        serverSocket.setReuseAddress(true);
        serverSocket.bind(new InetSocketAddress("127.0.0.1", PORT));
        running = true;

        serverThread = new Thread(() -> {
            LOG.info("[HIBERNET-DEBUG] 服务器线程已启动, 监听 127.0.0.1:" + PORT);
            while (running && !serverSocket.isClosed()) {
                try {
                    java.net.Socket client = serverSocket.accept();
                    handleClient(client);
                } catch (java.net.SocketException e) {
                    if (!running) break;
                    LOG.warn("[HIBERNET-DEBUG] accept 异常: " + e.getMessage());
                } catch (IOException e) {
                    if (!running) break;
                    LOG.warn("[HIBERNET-DEBUG] 服务器异常: " + e.getMessage());
                }
            }
            LOG.info("[HIBERNET-DEBUG] 服务器线程已停止");
        }, "OidcCallbackServer");
        serverThread.setDaemon(true);
        serverThread.start();
    }

    private void handleClient(java.net.Socket client) {
        try {
            client.setSoTimeout(10000);
            InputStream in = client.getInputStream();
            OutputStream out = client.getOutputStream();

            // 读取 HTTP 请求
            byte[] buffer = new byte[8192];
            int bytesRead = in.read(buffer);
            if (bytesRead <= 0) {
                client.close();
                return;
            }

            String request = new String(buffer, 0, bytesRead, StandardCharsets.UTF_8);
            String[] lines = request.split("\r\n");

            if (lines.length < 1) {
                sendResponse(out, 400, "text/plain", "Bad Request");
                client.close();
                return;
            }

            String[] requestLine = lines[0].split(" ");
            String method = requestLine.length > 0 ? requestLine[0] : "GET";
            String path = requestLine.length > 1 ? requestLine[1] : "/";

            LOG.info("[HIBERNET-DEBUG] handleClient: " + method + " " + path);

            // 解析 URL 和参数
            int queryIdx = path.indexOf('?');
            String uriPath = queryIdx >= 0 ? path.substring(0, queryIdx) : path;
            String queryString = queryIdx >= 0 ? path.substring(queryIdx + 1) : "";

            Map<String, String> params = new HashMap<>();
            if (queryString != null && !queryString.isEmpty()) {
                for (String pair : queryString.split("&")) {
                    int eqIdx = pair.indexOf('=');
                    if (eqIdx > 0) {
                        String key = URLDecoder.decode(pair.substring(0, eqIdx), StandardCharsets.UTF_8);
                        String value = URLDecoder.decode(pair.substring(eqIdx + 1), StandardCharsets.UTF_8);
                        params.put(key, value);
                    }
                }
            }

            // 处理 POST 的表单参数
            if ("POST".equalsIgnoreCase(method)) {
                int bodyStart = request.indexOf("\r\n\r\n");
                if (bodyStart > 0) {
                    String body = request.substring(bodyStart + 4);
                    if (body.contains("=")) {
                        for (String pair : body.split("&")) {
                            int eqIdx = pair.indexOf('=');
                            if (eqIdx > 0) {
                                String key = URLDecoder.decode(pair.substring(0, eqIdx), StandardCharsets.UTF_8);
                                String value = URLDecoder.decode(pair.substring(eqIdx + 1), StandardCharsets.UTF_8);
                                params.put(key, value);
                            }
                        }
                    }
                }
            }

            LOG.info("[HIBERNET-DEBUG] handleClient: 参数=" + params.keySet()
                    + " code=" + mask(params.get("code"))
                    + " state=" + mask(params.get("state")));

            // 只处理 /auth-response
            if (!"/auth-response".equals(uriPath)) {
                sendResponse(out, 404, "text/plain", "Not Found");
                client.close();
                return;
            }

            String error = params.get("error");
            if (error != null) {
                String desc = params.get("error_description");
                String html = buildErrorHtml("认证被拒绝", error + (desc != null ? " - " + desc : ""), params);
                sendResponse(out, 200, "text/html; charset=UTF-8", html);
                future.completeExceptionally(new RuntimeException("OIDC error: " + error));
                client.close();
                return;
            }

            String receivedState = params.get("state");
            if (!this.state.equals(receivedState)) {
                String html = buildErrorHtml("安全验证失败", "State mismatch", params);
                sendResponse(out, 200, "text/html; charset=UTF-8", html);
                future.completeExceptionally(new RuntimeException("State mismatch"));
                client.close();
                return;
            }

            String code = params.get("code");
            if (code != null) {
                LOG.info("[HIBERNET-DEBUG] 收到授权码=" + mask(code));
                String html = buildSuccessHtml(code, params);
                sendResponse(out, 200, "text/html; charset=UTF-8", html);

                // 延迟 1.5 秒后 complete future（确保响应已发送到浏览器）
                new Thread(() -> {
                    try { Thread.sleep(1500); } catch (InterruptedException ignored) {}
                    future.complete(code);
                }).start();
            } else {
                String html = buildErrorHtml("认证失败", "缺少授权码参数", params);
                sendResponse(out, 200, "text/html; charset=UTF-8", html);
                future.completeExceptionally(new RuntimeException("Missing authorization code"));
            }

            client.close();
        } catch (Exception e) {
            LOG.warn("[HIBERNET-DEBUG] handleClient 异常: " + e.getMessage());
            try { client.close(); } catch (Exception ignored) {}
        }
    }

    private void sendResponse(OutputStream out, int statusCode, String contentType, String body) throws IOException {
        String statusLine;
        switch (statusCode) {
            case 200: statusLine = "200 OK"; break;
            case 400: statusLine = "400 Bad Request"; break;
            case 404: statusLine = "404 Not Found"; break;
            default:  statusLine = statusCode + " Unknown"; break;
        }
        byte[] bodyBytes = body.getBytes(StandardCharsets.UTF_8);
        String header = "HTTP/1.1 " + statusLine + "\r\n"
                + "Content-Type: " + contentType + "\r\n"
                + "Content-Length: " + bodyBytes.length + "\r\n"
                + "Connection: close\r\n"
                + "Access-Control-Allow-Origin: *\r\n"
                + "\r\n";
        out.write(header.getBytes(StandardCharsets.US_ASCII));
        out.write(bodyBytes);
        out.flush();
    }

    private String buildSuccessHtml(String code, Map<String, String> params) {
        return buildHtml(true, "认证成功！", "授权码已成功接收，您可关闭此页面返回启动器。", code, params);
    }

    private String buildErrorHtml(String title, String message, Map<String, String> params) {
        return buildHtml(false, title, message, null, params);
    }

    private String buildHtml(boolean success, String title, String message, String code, Map<String, String> params) {
        String color = success ? "#059669" : "#dc2626";
        String bgColor = success ? "#ecfdf5" : "#fef2f2";
        String h1Color = success ? "#059669" : "#dc2626";
        String icon = success
                ? "<svg width='48' height='48' viewBox='0 0 24 24' fill='none' stroke='#10b981' stroke-width='2' stroke-linecap='round' stroke-linejoin='round'><path d='M22 11.08V12a10 10 0 1 1-5.93-9.14'/><polyline points='22 4 12 14.01 9 11.01'/></svg>"
                : "<svg width='48' height='48' viewBox='0 0 24 24' fill='none' stroke='#ef4444' stroke-width='2' stroke-linecap='round' stroke-linejoin='round'><circle cx='12' cy='12' r='10'/><line x1='15' y1='9' x2='9' y2='15'/><line x1='9' y1='9' x2='15' y2='15'/></svg>";

        StringBuilder sb = new StringBuilder(4096);
        sb.append("<!DOCTYPE html><html lang='zh-CN'><head><meta charset='UTF-8'><meta name='viewport' content='width=device-width,initial-scale=1'>")
          .append("<title>HiBerNET SSO</title>")
          .append("<style>*{margin:0;padding:0;box-sizing:border-box}")
          .append("body{font-family:-apple-system,BlinkMacSystemFont,'Segoe UI','PingFang SC','Microsoft YaHei',sans-serif;display:flex;justify-content:center;align-items:center;min-height:100vh;background:linear-gradient(135deg,#f0f4ff 0%,#e8ecf8 100%)}")
          .append(".card{background:#fff;border-radius:20px;padding:0;text-align:center;box-shadow:0 8px 40px rgba(0,0,0,.10);max-width:520px;width:90%;overflow:hidden}")
          .append(".head{padding:32px 36px 24px;background:").append(bgColor).append(";border-bottom:1px solid rgba(0,0,0,.06)}")
          .append(".icon-w{width:64px;height:64px;border-radius:32px;background:#fff;display:inline-flex;align-items:center;justify-content:center;box-shadow:0 2px 8px rgba(0,0,0,.06)}")
          .append("h1{font-size:22px;margin:16px 0 4px;color:").append(h1Color).append(";font-weight:700}")
          .append("p{color:#6b7280;margin:0 0 4px;line-height:1.6;font-size:14px}")
          .append(".body{padding:24px 36px 32px;text-align:left}")
          .append(".st{font-size:13px;font-weight:600;color:#374151;text-transform:uppercase;letter-spacing:.5px;margin:20px 0 10px}")
          .append("table{width:100%;border-collapse:collapse;background:#f9fafb;border-radius:10px;overflow:hidden}")
          .append("tr:not(:last-child){border-bottom:1px solid #e5e7eb}")
          .append("td{padding:10px 14px;font-size:13px;vertical-align:top}")
          .append("td.k{color:#6b7280;font-weight:500;white-space:nowrap;width:100px}")
          .append("td.v{color:#111827;font-family:monospace;word-break:break-all}")
          .append(".act{padding:0 36px 32px;text-align:center}")
          .append(".btn{display:inline-flex;align-items:center;gap:8px;padding:10px 28px;border-radius:12px;background:")
          .append(color).append(";color:#fff;border:none;font-size:14px;font-weight:500;cursor:pointer;transition:opacity .2s}")
          .append(".btn:hover{opacity:.9}")
          .append("@media(prefers-color-scheme:dark){body{background:linear-gradient(135deg,#1e1e2e 0%,#181825 100%)}")
          .append(".card{background:#2a2a3e}")
          .append(".head{background:").append(success ? "#064e3b" : "#450a0a").append("}")
          .append("h1{color:").append(success ? "#34d399" : "#f87171").append("}")
          .append("p,.st{color:#9ca3af}table{background:#1e1e30}tr:not(:last-child){border-bottom-color:#374151}")
          .append("td.k{color:#9ca3af}td.v{color:#e5e7eb}}")
          .append("</style></head><body><div class='card'>")
          .append("<div class='head'><div class='icon-w'>").append(icon).append("</div>")
          .append("<h1>").append(h(title)).append("</h1><p>").append(h(message)).append("</p></div>")
          .append("<div class='body'><div class='st'>回调参数</div><table>");

        if (params != null) {
            for (Map.Entry<String, String> e : params.entrySet()) {
                sb.append("<tr><td class='k'>").append(h(e.getKey()))
                  .append("</td><td class='v'>").append(h(e.getValue())).append("</td></tr>");
            }
        }
        sb.append("</table>");
        if (code != null) {
            sb.append("<div class='st'>授权码</div><table><tr><td class='k'>code</td>")
              .append("<td class='v'><code>").append(h(code)).append("</code></td></tr></table>");
        }
        sb.append("</div></div><div class='act'><button class='btn' onclick='window.close()'>")
          .append("<svg viewBox='0 0 24 24' width='18' height='18'><path d='M18 6L6 18M6 6l12 12'/></svg>关闭窗口</button></div>")
          .append("<script>try{window.close()}catch(e){}</script></body></html>");
        return sb.toString();
    }

    private static String h(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#039;");
    }

    private static String mask(String s) {
        return s == null ? "null" : s.substring(0, Math.min(10, s.length())) + "...";
    }

    public String getRedirectUri() {
        return "http://localhost:" + PORT + "/auth-response";
    }

    public String getCodeVerifier() { return codeVerifier; }
    public String getState() { return state; }

    public String waitForAuthorizationCode() throws InterruptedException {
        LOG.info("[HIBERNET-DEBUG] waitForAuthorizationCode: 等待...");
        try {
            String code = future.get();
            LOG.info("[HIBERNET-DEBUG] waitForAuthorizationCode: 收到 code=" + mask(code));
            return code;
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException) throw (RuntimeException) cause;
            throw new RuntimeException("OIDC callback failed", cause);
        }
    }

    @Override
    public void close() {
        LOG.info("[HIBERNET-DEBUG] close: 关闭服务器");
        running = false;
        if (!future.isDone()) {
            future.completeExceptionally(new RuntimeException("Server closed"));
        }
        try { if (serverSocket != null) serverSocket.close(); } catch (Exception ignored) {}
        serverThread = null;
        LOG.info("[HIBERNET-DEBUG] close: 服务器已关闭");
    }
}
