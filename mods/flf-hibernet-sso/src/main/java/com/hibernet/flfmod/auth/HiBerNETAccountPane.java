package com.hibernet.flfmod.auth;

import com.google.gson.Gson;
import com.jfoenix.controls.JFXButton;
import com.jfoenix.controls.JFXDialogLayout;
import com.jfoenix.controls.JFXSpinner;
import javafx.application.Platform;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.jackhuang.hmcl.ui.Controllers;
import org.jackhuang.hmcl.ui.construct.DialogCloseEvent;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * 完整账户详情面板：用户信息显示、刷新密钥(带旋转加载)、退出登录(日志+UI刷新)。
 */
public final class HiBerNETAccountPane extends JFXDialogLayout {

    private static final Logger LOG = LogManager.getLogger(HiBerNETAccountPane.class);

    private final String accessToken;
    private final String refreshToken;
    private final Label userInfoLabel;
    private final StackPane btnRefreshWrap;
    private final JFXButton btnRefresh;
    private final JFXSpinner refreshSpinner;
    private final JFXButton btnLogout;
    private final JFXButton btnClose;

    public HiBerNETAccountPane(String username, String accessToken, String refreshToken) {
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;

        LOG.info("[HIBERNET-DEBUG] HiBerNETAccountPane: 创建, 用户名=" + username
                + ", accessToken存在=" + (accessToken != null)
                + ", refreshToken存在=" + (refreshToken != null));

        getStyleClass().add("hibernet-account-dialog");

        Label heading = new Label("HiBerNET SSO - 账户管理");
        heading.getStyleClass().add("header-label");
        setHeading(heading);

        VBox body = new VBox(12);
        body.setStyle("-fx-padding: 16 24 16 24;");

        Label userLabel = new Label("当前账户: " + username);
        userLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        body.getChildren().add(userLabel);

        userInfoLabel = new Label("正在获取详情...");
        userInfoLabel.setStyle("-fx-font-size: 13px; -fx-text-fill: #6b7280; -fx-line-spacing: 4px;");
        userInfoLabel.setWrapText(true);
        body.getChildren().add(userInfoLabel);

        // 刷新按钮 + 旋转加载
        btnRefresh = new JFXButton("刷新密钥");
        btnRefresh.getStyleClass().add("dialog-accept");

        refreshSpinner = new JFXSpinner();
        refreshSpinner.setPrefSize(18, 18);
        refreshSpinner.setVisible(false);

        btnRefreshWrap = new StackPane();
        btnRefreshWrap.getChildren().addAll(btnRefresh, refreshSpinner);

        btnLogout = new JFXButton("退出登录");
        btnLogout.setStyle("-fx-background-color: #dc2626; -fx-text-fill: white;");

        btnClose = new JFXButton("关闭");
        btnClose.getStyleClass().add("dialog-cancel");

        setActions(btnRefreshWrap, btnLogout, btnClose);
        setMaxWidth(500);

        btnRefresh.setOnAction(e -> refreshTokenOnServer());
        btnLogout.setOnAction(e -> performLogout());
        btnClose.setOnAction(e -> fireEvent(new DialogCloseEvent()));

        try {
            loadUserInfo();
        } catch (Exception e) {
            LOG.error("[HIBERNET-DEBUG] 构造函数内 loadUserInfo 异常: " + e.getClass().getName() + ": " + e.getMessage());
            userInfoLabel.setText("加载用户信息失败: " + e.getMessage());
        }
    }

    // ==================== 1. 用户信息加载 ====================

    private void loadUserInfo() {
        LOG.info("[HIBERNET-DEBUG] loadUserInfo: 开始获取, URL=" + HiBerNETConstants.USER_INFO_URL);
        CompletableFuture.runAsync(() -> {
            try {
                HttpClient c = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
                HttpRequest r = HttpRequest.newBuilder()
                        .uri(URI.create(HiBerNETConstants.USER_INFO_URL))
                        .header("Authorization", "Bearer " + accessToken)
                        .header("Accept", "application/json").GET()
                        .timeout(Duration.ofSeconds(5)).build();
                LOG.info("[HIBERNET-DEBUG] loadUserInfo: 发送请求...");
                HttpResponse<String> resp = c.send(r, HttpResponse.BodyHandlers.ofString());
                LOG.info("[HIBERNET-DEBUG] loadUserInfo: 响应 " + resp.statusCode());
                if (resp.statusCode() == 200) {
                    String body = resp.body();
                    LOG.info("[HIBERNET-DEBUG] loadUserInfo: body前100=" + body.substring(0, Math.min(100, body.length())));
                    Gson g = new Gson();
                    UserInfo info = g.fromJson(body, UserInfo.class);
                    LOG.info("[HIBERNET-DEBUG] loadUserInfo: 解析成功, sub=" + info.sub
                            + ", preferredUsername=" + info.preferredUsername
                            + ", email=" + info.email);
                    Platform.runLater(() -> updateUserInfoUI(info));
                } else {
                    String respBody = resp.body();
                    LOG.warn("[HIBERNET-DEBUG] loadUserInfo: 失败 HTTP " + resp.statusCode() + " body=" + respBody);
                    Platform.runLater(() -> userInfoLabel.setText("获取详情失败 (HTTP " + resp.statusCode() + ")"));
                }
            } catch (Exception e) {
                LOG.error("[HIBERNET-DEBUG] loadUserInfo 异常: " + e.getClass().getName() + ": " + e.getMessage(), e);
                Platform.runLater(() -> userInfoLabel.setText("连接失败: " + e.getMessage()));
            }
        });
    }

    private void updateUserInfoUI(UserInfo info) {
        StringBuilder sb = new StringBuilder();
        sb.append("用户名: ").append(nvl(info.preferredUsername, info.sub)).append("\n");
        if (info.email != null) sb.append("邮箱: ").append(info.email).append("\n");
        if (info.name != null) sb.append("昵称: ").append(info.name).append("\n");
        if (info.groups != null && !info.groups.isEmpty())
            sb.append("组: ").append(String.join(", ", info.groups)).append("\n");
        userInfoLabel.setText(sb.toString());
        LOG.info("[HIBERNET-DEBUG] updateUserInfoUI: 已更新文本=" + sb.toString().replace("\n", " | "));
    }

    // ==================== 2. 刷新密钥 ====================

    private void refreshTokenOnServer() {
        if (refreshToken == null || refreshToken.isEmpty()) {
            LOG.warn("[HIBERNET-DEBUG] refreshTokenOnServer: refreshToken 为空, 无法刷新");
            Platform.runLater(() -> {
                Controllers.showToast("无 refresh_token，请重新登录");
                userInfoLabel.setText("无 refresh_token，请重新登录");
                btnRefresh.setVisible(true);
                refreshSpinner.setVisible(false);
            });
            return;
        }
        LOG.info("[HIBERNET-DEBUG] refreshTokenOnServer: 开始刷新, refreshToken存在=true");
        btnRefresh.setVisible(false);
        refreshSpinner.setVisible(true);

        CompletableFuture.runAsync(() -> {
            try {
                String assertion = HiBerNETService.createClientAssertion();
                String form = "grant_type=refresh_token&refresh_token="
                        + java.net.URLEncoder.encode(refreshToken, StandardCharsets.UTF_8)
                        + "&client_id=" + java.net.URLEncoder.encode(HiBerNETConstants.CLIENT_ID, StandardCharsets.UTF_8)
                        + "&client_assertion_type=urn:ietf:params:oauth:client-assertion-type:jwt-bearer"
                        + "&client_assertion=" + java.net.URLEncoder.encode(assertion, StandardCharsets.UTF_8);

                LOG.info("[HIBERNET-DEBUG] refreshTokenOnServer: POST " + HiBerNETConstants.TOKEN_URL);
                HttpClient c = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
                HttpRequest r = HttpRequest.newBuilder()
                        .uri(URI.create(HiBerNETConstants.TOKEN_URL))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(form))
                        .timeout(Duration.ofSeconds(10)).build();
                HttpResponse<String> resp = c.send(r, HttpResponse.BodyHandlers.ofString());
                LOG.info("[HIBERNET-DEBUG] refreshTokenOnServer: 响应 " + resp.statusCode());

                if (resp.statusCode() == 200) {
                    Gson g = new Gson();
                    HiBerNETService.TokenResponse tr = g.fromJson(resp.body(), HiBerNETService.TokenResponse.class);
                    if (tr.accessToken != null) {
                        saveTokens(tr.accessToken, tr.refreshToken);
                        LOG.info("[HIBERNET-DEBUG] refreshTokenOnServer: 成功");
                        Platform.runLater(() -> {
                            Controllers.showToast("密钥刷新成功");
                            userInfoLabel.setText("密钥刷新成功！");
                            btnRefresh.setVisible(true);
                            refreshSpinner.setVisible(false);
                        });
                        return;
                    }
                }
                String err = "HTTP " + resp.statusCode();
                LOG.warn("[HIBERNET-DEBUG] refreshTokenOnServer: 失败 " + err);
                Platform.runLater(() -> {
                    Controllers.showToast("刷新失败");
                    userInfoLabel.setText("刷新失败 (" + err + ")");
                    btnRefresh.setVisible(true);
                    refreshSpinner.setVisible(false);
                });
            } catch (Exception e) {
                LOG.warn("[HIBERNET-DEBUG] refreshTokenOnServer 异常: " + e.getClass().getName() + ": " + e.getMessage());
                Platform.runLater(() -> {
                    Controllers.showToast("刷新异常");
                    userInfoLabel.setText("刷新异常: " + e.getMessage());
                    btnRefresh.setVisible(true);
                    refreshSpinner.setVisible(false);
                });
            }
        });
    }

    private void saveTokens(String newAccessToken, String newRefreshToken) {
        try {
            var p = Paths.get("").toAbsolutePath().normalize().resolve(".hmcl/config/hibernet_account.json");
            if (Files.exists(p)) {
                Gson g = new Gson();
                StoredAccount s = g.fromJson(Files.readString(p, StandardCharsets.UTF_8), StoredAccount.class);
                if (s != null) {
                    s.accessToken = newAccessToken;
                    if (newRefreshToken != null) s.refreshToken = newRefreshToken;
                    Files.writeString(p, g.toJson(s), StandardCharsets.UTF_8);
                    LOG.info("[HIBERNET-DEBUG] saveTokens: 已保存");
                }
            }
        } catch (Exception e) { LOG.warn("[HIBERNET-DEBUG] saveTokens 失败: " + e.getMessage()); }
    }

    // ==================== 3. 退出登录（浏览器重定向） ====================

    private void performLogout() {
        LOG.info("[HIBERNET-DEBUG] performLogout: 开始, accessToken存在=" + (accessToken != null));
        btnLogout.setDisable(true);
        btnLogout.setText("退出中...");

        // 启动回调服务器
        LogoutCallbackServer callbackServer;
        try {
            callbackServer = new LogoutCallbackServer();
        } catch (java.io.IOException e) {
            LOG.warn("[HIBERNET-DEBUG] performLogout: 启动回调服务器失败: " + e.getMessage());
            Platform.runLater(() -> Controllers.showToast("启动登出回调服务器失败"));
            btnLogout.setDisable(false);
            btnLogout.setText("退出登录");
            return;
        }
        final LogoutCallbackServer srv = callbackServer;

        CompletableFuture.runAsync(() -> {
            // 使用 id_token_hint（如果有）或 access_token_hint 构造登出 URL
            try {
                var p = Paths.get("").toAbsolutePath().normalize().resolve(".hmcl/config/hibernet_account.json");
                String idTokenHint = "";
                if (Files.exists(p)) {
                    Gson g = new Gson();
                    StoredAccount s = g.fromJson(Files.readString(p, StandardCharsets.UTF_8), StoredAccount.class);
                    if (s != null && s.idToken != null && !s.idToken.isEmpty())
                        idTokenHint = "&id_token_hint=" + java.net.URLEncoder.encode(s.idToken, StandardCharsets.UTF_8);
                }

                String logoutUrl = HiBerNETConstants.LOGOUT_URL
                        + "?client_id=" + java.net.URLEncoder.encode(HiBerNETConstants.CLIENT_ID, StandardCharsets.UTF_8)
                        + "&post_logout_redirect_uri=" + java.net.URLEncoder.encode(srv.getRedirectUri(), StandardCharsets.UTF_8)
                        + idTokenHint;
                LOG.info("[HIBERNET-DEBUG] performLogout: 浏览器登出 URL=" + logoutUrl);

                // 打开浏览器进行登出重定向
                Platform.runLater(() -> org.jackhuang.hmcl.ui.FXUtils.openLink(logoutUrl));

                // 等待一小会儿让登出请求处理，然后清除本地存储
                try { Thread.sleep(3000); } catch (InterruptedException ignored) {}

                // 清除本地存储（无论服务器端是否成功）
                boolean d = Files.deleteIfExists(p);
                LOG.info("[HIBERNET-DEBUG] performLogout: 本地存储删除" + (d ? "成功" : "不存在"));

            } catch (Exception e) {
                LOG.warn("[HIBERNET-DEBUG] performLogout: 清理过程异常: " + e.getMessage());
                try {
                    var p = Paths.get("").toAbsolutePath().normalize().resolve(".hmcl/config/hibernet_account.json");
                    Files.deleteIfExists(p);
                } catch (Exception ex) { /* ignore */ }
            } finally {
                // 关闭回调服务器
                try { srv.close(); } catch (Exception ignored) {}
            }

            LOG.info("[HIBERNET-DEBUG] performLogout: 触发退出后 UI 刷新");
            Platform.runLater(() -> { fireEvent(new DialogCloseEvent()); Controllers.showToast("已退出登录"); });
            HiBerNETLoginEvent.fireLoggedIn(null);
        });
    }

    // ==================== 4. 静态入口 ====================

    public static void show() {
        Gson g = new Gson();
        try {
            var p = Paths.get("").toAbsolutePath().normalize().resolve(".hmcl/config/hibernet_account.json");
            if (!Files.exists(p)) { Platform.runLater(() -> Controllers.dialog(new HiBerNETLoginPane())); return; }
            StoredAccount s = g.fromJson(Files.readString(p, StandardCharsets.UTF_8), StoredAccount.class);
            if (s == null || s.username == null || s.accessToken == null) {
                Platform.runLater(() -> Controllers.dialog(new HiBerNETLoginPane())); return;
            }
            LOG.info("[HIBERNET-DEBUG] HiBerNETAccountPane.show: " + s.username);
            Platform.runLater(() -> Controllers.dialog(new HiBerNETAccountPane(s.username, s.accessToken, s.refreshToken)));
        } catch (Exception e) { Platform.runLater(() -> Controllers.dialog(new HiBerNETLoginPane())); }
    }

    private static String nvl(String a, String b) { return a != null ? a : b; }

    @SuppressWarnings("unused")
    private static class StoredAccount { String username; String accessToken; String refreshToken; String idToken; }
    @SuppressWarnings("unused")
    private static class UserInfo {
        String sub;
        String email;
        String name;
        @com.google.gson.annotations.SerializedName("preferred_username")
        String preferredUsername;
        java.util.List<String> groups;
    }
}
