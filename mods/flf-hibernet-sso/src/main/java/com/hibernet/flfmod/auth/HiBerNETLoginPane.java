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

import com.jfoenix.controls.JFXButton;
import com.jfoenix.controls.JFXDialogLayout;
import com.jfoenix.controls.JFXSpinner;
import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import com.jfoenix.controls.JFXButton;
import com.jfoenix.controls.JFXDialogLayout;
import com.jfoenix.controls.JFXSpinner;
import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import static org.jackhuang.hmcl.ui.FXUtils.onEscPressed;
import org.jackhuang.hmcl.task.Schedulers;
import org.jackhuang.hmcl.task.Task;
import org.jackhuang.hmcl.task.TaskExecutor;
import org.jackhuang.hmcl.ui.Controllers;
import org.jackhuang.hmcl.ui.FXUtils;
import org.jackhuang.hmcl.ui.construct.DialogAware;
import org.jackhuang.hmcl.ui.construct.DialogCloseEvent;
import org.jackhuang.hmcl.ui.construct.HintPane;
import org.jackhuang.hmcl.ui.construct.MessageDialogPane;
import org.jackhuang.hmcl.ui.construct.SpinnerPane;
import org.jetbrains.annotations.NotNullByDefault;
import org.jetbrains.annotations.Nullable;

import java.util.Base64;
import java.util.concurrent.CancellationException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import static org.jackhuang.hmcl.util.i18n.I18n.i18n;

/// Login dialog for HiBerNET SSO.
@NotNullByDefault
public final class HiBerNETLoginPane extends JFXDialogLayout implements DialogAware {

    private final ObjectProperty<Step> step = new SimpleObjectProperty<>();
    private TaskExecutor loginTaskExecutor;
    private volatile IndependentCallbackServer activeServer;

    private final JFXButton btnLogin;
    private final SpinnerPane loginButtonSpinner;

    /// Creates a HiBerNET SSO login pane.
    public HiBerNETLoginPane(@Nullable HiBerNETAccount accountToRelogin, boolean bodyonly) {
        getStyleClass().add("hibernet-login-dialog");

        if (!bodyonly) {
            Label heading = new Label(accountToRelogin != null
                    ? i18n("account.login.refresh")
                    : HiBerNETConstants.DISPLAY_NAME + " " + i18n("account.login"));
            heading.getStyleClass().add("header-label");
            setHeading(heading);
        }

        this.setMaxWidth(650);
        onEscPressed(this, this::onCancel);

        btnLogin = new JFXButton(i18n("account.login"));
        btnLogin.getStyleClass().add("dialog-accept");

        loginButtonSpinner = new SpinnerPane();
        loginButtonSpinner.getStyleClass().add("small-spinner-pane");
        loginButtonSpinner.setContent(btnLogin);
        loginButtonSpinner.setLoading(false);

        JFXButton btnCancel = new JFXButton(i18n("button.cancel"));
        btnCancel.getStyleClass().add("dialog-cancel");
        btnCancel.setOnAction(e -> onCancel());

        setActions(loginButtonSpinner, btnCancel);

        this.step.set(new Step.Init());
        FXUtils.onChangeAndOperate(step, this::onStep);
    }

    /// Convenience constructor for a new account login.
    public HiBerNETLoginPane() {
        this(null, false);
    }

    private void onStep(Step currentStep) {
        VBox rootContainer = new VBox(10);
        setBody(rootContainer);
        rootContainer.setAlignment(Pos.TOP_CENTER);

        if (currentStep instanceof Step.Init) {
            btnLogin.setOnAction(e -> this.step.set(new Step.StartAuthorizationCodeLogin()));
            loginButtonSpinner.setLoading(false);

            var hintPane = new HintPane(MessageDialogPane.MessageType.INFO);
            hintPane.setText("使用 " + HiBerNETConstants.DISPLAY_NAME + " 进行 OIDC 身份认证。点击下方按钮将在浏览器中打开登录页面。");
            rootContainer.getChildren().add(hintPane);

        } else if (currentStep instanceof Step.StartAuthorizationCodeLogin) {
            loginButtonSpinner.setLoading(true);
            cancelTask();

            rootContainer.getChildren().add(new JFXSpinner());

            loginTaskExecutor = Task.supplyAsync(() -> performOidcAuthorization())
                    .whenComplete(Schedulers.javafx(), this::onLoginCompleted)
                    .executor(true);

        } else if (currentStep instanceof Step.WaitForOpenBrowser wait) {
            loginButtonSpinner.setLoading(true);
            btnLogin.setOnAction(e -> FXUtils.openLink(wait.url()));

            HintPane hintPane = new HintPane(MessageDialogPane.MessageType.INFO);
            hintPane.setText("请在浏览器中完成登录。如果浏览器未自动打开，请复制下方链接：");

            var urlLabel = new Label(wait.url());
            urlLabel.setWrapText(true);
            urlLabel.setCursor(Cursor.HAND);
            urlLabel.getStyleClass().add("url-label");
            urlLabel.setOnMouseClicked(e -> {
                ClipboardContent content = new ClipboardContent();
                content.putString(wait.url());
                Clipboard.getSystemClipboard().setContent(content);
                Controllers.showToast("链接已复制到剪贴板");
            });

            rootContainer.getChildren().addAll(hintPane, urlLabel);

        } else if (currentStep instanceof Step.LoginFailed failed) {
            btnLogin.setText("重试");
            btnLogin.setOnAction(e -> this.step.set(new Step.Init()));
            loginButtonSpinner.setLoading(false);
            cancelTask();

            HintPane errHintPane = new HintPane(MessageDialogPane.MessageType.ERROR);
            errHintPane.setSegment(failed.message());
            rootContainer.getChildren().add(errHintPane);
        }

        var linkBox = new FlowPane(8, 8);
        linkBox.setAlignment(Pos.CENTER_LEFT);
        linkBox.setPrefWrapLength(500);

        if (currentStep instanceof Step.Init || currentStep instanceof Step.StartAuthorizationCodeLogin
                || currentStep instanceof Step.WaitForOpenBrowser) {
            var retryLink = new Hyperlink("重新开始登录");
            retryLink.setOnAction(e -> this.step.set(new Step.Init()));
            linkBox.getChildren().add(retryLink);
        }

        rootContainer.getChildren().add(linkBox);
        setBody(rootContainer);
    }

    @SuppressWarnings("CallToPrintStackTrace")
    private OidcAuthResult performOidcAuthorization() {
        LOG.info("[HiBerNET-SSO-DEBUG] performOidcAuthorization: 开始OIDC授权流程");
        IndependentCallbackServer server = null;
        try {
            server = new IndependentCallbackServer();
            activeServer = server;
            String redirectUri = server.getRedirectUri();
            LOG.info("[HiBerNET-SSO-DEBUG] performOidcAuthorization: 回调服务器已启动, redirectUri=" + redirectUri);

            String codeVerifier = server.getCodeVerifier();
            String codeChallenge = generateCodeChallenge(codeVerifier);
            String state = server.getState();

            String authUrl = HiBerNETConstants.AUTHORIZATION_URL
                    + "?client_id=" + java.net.URLEncoder.encode(HiBerNETConstants.CLIENT_ID, "UTF-8")
                    + "&response_type=code"
                    + "&redirect_uri=" + java.net.URLEncoder.encode(redirectUri, "UTF-8")
                    + "&scope=" + java.net.URLEncoder.encode(HiBerNETConstants.SCOPE, "UTF-8")
                    + "&code_challenge=" + java.net.URLEncoder.encode(codeChallenge, "UTF-8")
                    + "&code_challenge_method=S256"
                    + "&state=" + java.net.URLEncoder.encode(state, "UTF-8")
                    + "&prompt=select_account";
            LOG.info("[HiBerNET-SSO-DEBUG] performOidcAuthorization: 授权URL已构造, 切换到 WaitForOpenBrowser");

            Platform.runLater(() -> this.step.set(new Step.WaitForOpenBrowser(authUrl)));
            FXUtils.openLink(authUrl);
            LOG.info("[HiBerNET-SSO-DEBUG] performOidcAuthorization: 浏览器已打开, 等待用户授权...");

            String authorizationCode = server.waitForAuthorizationCode();
            LOG.info("[HiBerNET-SSO-DEBUG] performOidcAuthorization: 收到授权码, 开始创建Service和Account");

            // ========== 步骤A: new HiBerNETService() ==========
            LOG.info("[HiBerNET-SSO-DEBUG] performOidcAuthorization: 即将执行 new HiBerNETService()");
            HiBerNETService service;
            try {
                service = new HiBerNETService();
                LOG.info("[HiBerNET-SSO-DEBUG] performOidcAuthorization: new HiBerNETService() 成功");
            } catch (Throwable t) {
                LOG.error("[HiBerNET-SSO-DEBUG] performOidcAuthorization: new HiBerNETService() 失败! " + t.getClass().getName() + ": " + t.getMessage(), t);
                if (t instanceof RuntimeException) throw (RuntimeException) t;
                if (t instanceof Error) throw (Error) t;
                throw new RuntimeException(t);
            }

            // ========== 步骤B: new HiBerNETAccount() ==========
            LOG.info("[HiBerNET-SSO-DEBUG] performOidcAuthorization: 即将执行 new HiBerNETAccount(service, authCode, redirectUri, codeVerifier)");
            LOG.info("[HiBerNET-SSO-DEBUG] performOidcAuthorization:   authorizationCode长度=" + (authorizationCode != null ? authorizationCode.length() : "null"));
            LOG.info("[HiBerNET-SSO-DEBUG] performOidcAuthorization:   codeVerifier长度=" + (codeVerifier != null ? codeVerifier.length() : "null"));
            LOG.info("[HiBerNET-SSO-DEBUG] performOidcAuthorization:   redirectUri=" + redirectUri);
            HiBerNETAccount account;
            try {
                account = new HiBerNETAccount(service, authorizationCode, redirectUri, codeVerifier);
                LOG.info("[HiBerNET-SSO-DEBUG] performOidcAuthorization: new HiBerNETAccount() 成功");
            } catch (Throwable t) {
                LOG.error("[HiBerNET-SSO-DEBUG] performOidcAuthorization: new HiBerNETAccount() 失败! " + t.getClass().getName() + ": " + t.getMessage(), t);
                if (t instanceof RuntimeException) throw (RuntimeException) t;
                if (t instanceof Error) throw (Error) t;
                throw new RuntimeException(t);
            }
            LOG.info("[HiBerNET-SSO-DEBUG] performOidcAuthorization: Account创建成功");

            return new OidcAuthResult(account, null);

        } catch (java.io.IOException e) {
            LOG.error("[HiBerNET-SSO-DEBUG] performOidcAuthorization: IO异常=" + e.getMessage(), e);
            return new OidcAuthResult(null, new RuntimeException("Failed to start OIDC callback server: " + e.getMessage(), e));
        } catch (InterruptedException e) {
            LOG.warn("[HiBerNET-SSO-DEBUG] performOidcAuthorization: 中断异常", e);
            return new OidcAuthResult(null, null);
        } catch (RuntimeException e) {
            LOG.error("[HiBerNET-SSO-DEBUG] performOidcAuthorization: 异常=" + e.getMessage(), e);
            return new OidcAuthResult(null, e);
        } finally {
            // 关闭独立回调服务器
            if (server != null) {
                try { server.close(); } catch (Exception ignored) {}
            }
            LOG.info("[HiBerNET-SSO-DEBUG] performOidcAuthorization: 结束, activeServer置null");
            activeServer = null;
        }
    }

    private static String generateCodeChallenge(String codeVerifier) {
        try {
            byte[] bytes = codeVerifier.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(bytes);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate code challenge", e);
        }
    }

    private void cancelTask() {
        LOG.info("[HiBerNET-SSO-DEBUG] cancelTask: 开始取消任务");
        if (loginTaskExecutor != null) {
            LOG.info("[HiBerNET-SSO-DEBUG] cancelTask: 取消TaskExecutor");
            loginTaskExecutor.cancel();
            loginTaskExecutor = null;
        }
        IndependentCallbackServer srv = activeServer;
        if (srv != null) {
            LOG.info("[HiBerNET-SSO-DEBUG] cancelTask: 关闭回调服务器");
            try { srv.close(); } catch (Exception ignored) {}
            activeServer = null;
        }
        LOG.info("[HiBerNET-SSO-DEBUG] cancelTask: 完成");
    }

    private void onCancel() {
        LOG.info("[HiBerNET-SSO-DEBUG] onCancel: 用户取消登录");
        cancelTask();
        fireEvent(new DialogCloseEvent());
        LOG.info("[HiBerNET-SSO-DEBUG] onCancel: DialogCloseEvent 已触发");
    }

    private void onLoginCompleted(OidcAuthResult result, Exception exception) {
        LOG.info("[HiBerNET-SSO-DEBUG] onLoginCompleted: 登录完成回调, exception="
                + (exception != null ? exception.getClass().getSimpleName() + ": " + exception.getMessage() : "null")
                + ", account=" + (result != null && result.account != null ? result.account.getProfileName() : "null"));

        if (exception == null && result != null && result.account != null) {
            LOG.info("[HiBerNET-SSO-DEBUG] onLoginCompleted: 登录成功, 调用completeLogin");
            completeLogin(result.account);
        } else if (exception instanceof CancellationException || exception instanceof InterruptedException) {
            LOG.info("[HiBerNET-SSO-DEBUG] onLoginCompleted: 操作被取消, 关闭对话框");
            fireEvent(new DialogCloseEvent());
        } else if (result != null && result.error() == null && exception == null) {
            LOG.warn("[HiBerNET-SSO-DEBUG] onLoginCompleted: result为空但无异常, 关闭对话框");
            fireEvent(new DialogCloseEvent());
        } else {
            String message = exception != null
                    ? localizeErrorMessage(exception)
                    : (result != null && result.error != null
                    ? localizeErrorMessage(result.error)
                    : (exception != null ? exception.getMessage() : "未知错误"));
            LOG.warn("[HiBerNET-SSO-DEBUG] onLoginCompleted: 登录失败, 显示错误=" + message);
            this.step.set(new Step.LoginFailed(message));
        }
    }

    /// 独立本地化错误信息（不依赖 HMCL Accounts.localizeErrorMessage）
    private static String localizeErrorMessage(Throwable t) {
        if (t == null) return "未知错误";
        String msg = t.getMessage();
        return msg != null ? msg : t.getClass().getSimpleName();
    }

    /// 完成登录（独立保存，不依赖 HMCL Accounts）
    private void completeLogin(HiBerNETAccount account) {
        LOG.info("[HiBerNET-SSO-DEBUG] completeLogin: 登录成功, 用户名=" + account.getProfileName()
                + ", uuid=" + account.getProfileID());

        // 保存到独立存储
        saveAccountToStorage(account);

        // 触发登录事件，通知侧边栏刷新
        HiBerNETLoginEvent.fireLoggedIn(account.getProfileName());

        LOG.info("[HiBerNET-SSO-DEBUG] completeLogin: 触发DialogCloseEvent");
        fireEvent(new DialogCloseEvent());
        LOG.info("[HiBerNET-SSO-DEBUG] completeLogin: 完成");
    }

    /// 保存到 .hmcl/config/hibernet_account.json
    private static void saveAccountToStorage(HiBerNETAccount account) {
        try {
            java.nio.file.Path configDir = java.nio.file.Paths.get("").toAbsolutePath()
                    .normalize().resolve(".hmcl/config");
            java.nio.file.Files.createDirectories(configDir);
            java.nio.file.Path storagePath = configDir.resolve("hibernet_account.json");
            java.util.Map<String, Object> data = new java.util.LinkedHashMap<>();
            data.put("username", account.getProfileName());
            data.put("uuid", account.getProfileID().toString());
            data.put("accessToken", account.getSessionForSerialization().getAccessToken());
            data.put("refreshToken", account.getSessionForSerialization().getRefreshToken());
            data.put("idToken", account.getSessionForSerialization().getIdToken());
            data.put("expiresAt", account.getSessionForSerialization().getExpiresAt());
            com.google.gson.Gson gson = new com.google.gson.GsonBuilder().setPrettyPrinting().create();
            java.nio.file.Files.writeString(storagePath, gson.toJson(data), java.nio.charset.StandardCharsets.UTF_8);
            LOG.info("[HiBerNET-SSO-DEBUG] saveAccountToStorage: 已保存到 " + storagePath.toAbsolutePath());
        } catch (Exception e) {
            LOG.warn("[HiBerNET-SSO-DEBUG] saveAccountToStorage失败: " + e.getMessage());
        }
    }

    /// 从 .hmcl/config/hibernet_account.json 读取上次登录
    public static @Nullable String loadStoredUsername() {
        try {
            java.nio.file.Path storagePath = java.nio.file.Paths.get("").toAbsolutePath()
                    .normalize().resolve(".hmcl/config/hibernet_account.json");
            if (!java.nio.file.Files.exists(storagePath)) return null;
            String json = java.nio.file.Files.readString(storagePath, java.nio.charset.StandardCharsets.UTF_8);
            com.google.gson.JsonObject obj = com.google.gson.JsonParser.parseString(json).getAsJsonObject();
            String user = obj.get("username").getAsString();
            LOG.info("[HiBerNET-SSO-DEBUG] loadStoredUsername: 读取到 " + user);
            return user;
        } catch (Exception e) {
            LOG.warn("[HiBerNET-SSO-DEBUG] loadStoredUsername失败: " + e.getMessage());
            return null;
        }
    }

    // ---- Step definitions ----

    private sealed interface Step {
        final class Init implements Step {
        }

        final class StartAuthorizationCodeLogin implements Step {
        }

        record WaitForOpenBrowser(String url) implements Step {
        }

        record LoginFailed(String message) implements Step {
        }
    }

    /// Result of the OIDC authorization process.
    private record OidcAuthResult(@Nullable HiBerNETAccount account, @Nullable RuntimeException error) {
    }

    // Use a simple logger since we can't import org.jackhuang.hmcl.util.logging easily
    private static final Logger LOG = LogManager.getLogger(HiBerNETLoginPane.class);
}
