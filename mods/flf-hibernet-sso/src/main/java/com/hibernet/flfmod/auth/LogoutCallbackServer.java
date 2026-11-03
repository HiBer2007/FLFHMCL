package com.hibernet.flfmod.auth;

import java.net.ServerSocket;
import java.net.Socket;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * 登出回调 HTTP 服务器。
 * 在 localhost 监听固定端口，等待 OIDC 登出后浏览器重定向回来。
 */
final class LogoutCallbackServer implements AutoCloseable {

    private static final int PORT = 29122;
    private static final Logger LOG = LogManager.getLogger(LogoutCallbackServer.class);

    private volatile ServerSocket serverSocket;
    private volatile Thread serverThread;
    private volatile boolean running = false;

    LogoutCallbackServer() throws java.io.IOException {
        serverSocket = new ServerSocket();
        serverSocket.setReuseAddress(true);
        serverSocket.bind(new java.net.InetSocketAddress("127.0.0.1", PORT));
        running = true;

        serverThread = new Thread(() -> {
            LOG.info("[HIBERNET-DEBUG] LogoutCallbackServer 已启动, 端口 " + PORT);
            while (running && !serverSocket.isClosed()) {
                try (Socket client = serverSocket.accept()) {
                    client.setSoTimeout(5000);
                    InputStream in = client.getInputStream();
                    OutputStream out = client.getOutputStream();

                    byte[] buf = new byte[4096];
                    int n = in.read(buf);
                    if (n <= 0) continue;

                    String request = new String(buf, 0, n, StandardCharsets.UTF_8);
                    String firstLine = request.split("\r\n")[0];
                    String path = firstLine.split(" ").length > 1 ? firstLine.split(" ")[1] : "/";

                    if (path.startsWith("/logout-callback")) {
                        // 登出成功回调 — 显示成功页面
                        String body = "<!DOCTYPE html><html><head><meta charset='UTF-8'><title>HiBerNET SSO - 已登出</title>"
                                + "<style>body{font-family:sans-serif;display:flex;justify-content:center;align-items:center;min-height:100vh;"
                                + "background:linear-gradient(135deg,#f0f4ff,#e8ecf8)}"
                                + ".card{background:#fff;border-radius:20px;padding:40px;text-align:center;box-shadow:0 8px 40px rgba(0,0,0,.1);max-width:420px}"
                                + "h1{color:#059669;margin:0 0 8px}.btn{margin-top:16px;padding:10px 24px;border-radius:12px;background:#059669;color:#fff;border:none;cursor:pointer}"
                                + "</style></head><body><div class='card'>"
                                + "<h1>✅ 已退出登录</h1>"
                                + "<p>您已成功登出 HiBerNET SSO。您可以关闭此页面。</p>"
                                + "<button class='btn' onclick='window.close()'>关闭窗口</button>"
                                + "<script>try{window.close()}catch(e){}</script>"
                                + "</div></body></html>";

                        String response = "HTTP/1.1 200 OK\r\n"
                                + "Content-Type: text/html; charset=UTF-8\r\n"
                                + "Content-Length: " + body.getBytes(StandardCharsets.UTF_8).length + "\r\n"
                                + "Connection: close\r\n"
                                + "\r\n" + body;
                        out.write(response.getBytes(StandardCharsets.UTF_8));
                        out.flush();
                    }
                } catch (java.net.SocketException e) {
                    if (!running) break;
                } catch (Exception e) {
                    if (!running) break;
                }
            }
            LOG.info("[HIBERNET-DEBUG] LogoutCallbackServer 已停止");
        }, "LogoutCallbackServer");
        serverThread.setDaemon(true);
        serverThread.start();
    }

    String getRedirectUri() {
        return "http://localhost:" + PORT + "/logout-callback";
    }

    @Override
    public void close() {
        running = false;
        try { if (serverSocket != null) serverSocket.close(); } catch (Exception ignored) {}
        LOG.info("[HIBERNET-DEBUG] LogoutCallbackServer 已关闭");
    }
}
