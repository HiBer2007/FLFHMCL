package com.hibernet.flfmod.auth;

import com.google.gson.JsonObject;
import org.jackhuang.hmcl.auth.*;

import java.util.Objects;
import java.util.UUID;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/// Self-contained OIDC account for HiBerNET SSO.
///
/// 基于 HMCL 3.16 账户 API：账户元数据（metadata）与私有凭据（privateData）分开序列化，
/// 账户记录由 `AccountID` 唯一标识。
public final class HiBerNETAccount extends OAuthAccount {

    private static final Logger LOG = LogManager.getLogger(HiBerNETAccount.class);

    private static final String KEY_PROFILE_ID = "profileID";
    private static final String KEY_PROFILE_NAME = "profileName";
    private static final String KEY_ACCESS_TOKEN = "accessToken";
    private static final String KEY_REFRESH_TOKEN = "refreshToken";
    private static final String KEY_ID_TOKEN = "idToken";
    private static final String KEY_EXPIRES_AT = "expiresAt";

    private final HiBerNETService service;

    private boolean authenticated = false;
    private HiBerNETSession session;

    /// Creates a new account from a fresh OIDC authentication.
    protected HiBerNETAccount(HiBerNETService service, String authorizationCode, String redirectUri, String codeVerifier) throws AuthenticationException {
        super(AccountID.generate());
        this.service = Objects.requireNonNull(service);
        LOG.info("[HiBerNET-SSO-DEBUG] HiBerNETAccount构造函数: super()完毕");

        LOG.info("[HiBerNET-SSO-DEBUG] HiBerNETAccount构造函数: 即将调用 service.authenticate("
                + "authCode长度=" + (authorizationCode != null ? authorizationCode.length() : "null")
                + ", codeVerifier长度=" + (codeVerifier != null ? codeVerifier.length() : "null") + ")");
        try {
            HiBerNETSession acquiredSession = service.authenticate(authorizationCode, redirectUri, codeVerifier);
            this.session = Objects.requireNonNull(acquiredSession);
            this.authenticated = true;
            LOG.info("[HiBerNET-SSO-DEBUG] HiBerNETAccount构造函数: 认证成功, 用户名=" + acquiredSession.getUsername()
                    + ", uuid=" + acquiredSession.getProfileUUID());
        } catch (Throwable t) {
            LOG.error("[HiBerNET-SSO-DEBUG] HiBerNETAccount构造函数: service.authenticate()失败! " + t.getClass().getName() + ": " + t.getMessage());
            java.io.StringWriter sw = new java.io.StringWriter(); t.printStackTrace(new java.io.PrintWriter(sw)); LOG.error(sw.toString());
            if (t instanceof AuthenticationException) throw (AuthenticationException)t;
            if (t instanceof RuntimeException) throw (RuntimeException)t;
            throw new RuntimeException(t);
        }
    }

    /// Restores an account from serialized storage.
    protected HiBerNETAccount(AccountID accountID, HiBerNETService service, HiBerNETSession session) {
        super(Objects.requireNonNull(accountID));
        this.service = Objects.requireNonNull(service);
        this.session = Objects.requireNonNull(session);
        this.authenticated = session.isValid();
        LOG.info("[HiBerNET-SSO-DEBUG] HiBerNETAccount 反序列化: 用户名=" + session.getUsername()
                + ", isValid=" + session.isValid());
    }

    @Override
    public String getProfileName() {
        return session.getUsername();
    }

    @Override
    public UUID getProfileID() {
        return session.getProfileUUID();
    }

    public HiBerNETSession getSessionForSerialization() {
        return session;
    }

    @Override
    public AuthInfo logIn() throws AuthenticationException {
        LOG.info("[HiBerNET-SSO-DEBUG] logIn: 开始, authenticated=" + authenticated
                + ", session isValid=" + (session != null ? session.isValid() : "null"));
        if (!authenticated || !session.isValid()) {
            if (session.getRefreshToken() != null) {
                LOG.info("[HiBerNET-SSO-DEBUG] logIn: 需要刷新token");
                try {
                    HiBerNETSession refreshedSession = service.refresh(session.getRefreshToken());
                    this.session = refreshedSession;
                    this.authenticated = true;
                    LOG.info("[HiBerNET-SSO-DEBUG] logIn: 刷新成功");
                    invalidate();
                } catch (AuthenticationException e) {
                    LOG.warn("[HiBerNET-SSO-DEBUG] logIn: 刷新失败: " + e.getMessage());
                    throw new CredentialExpiredException(e);
                }
            } else {
                LOG.warn("[HiBerNET-SSO-DEBUG] logIn: 无refreshToken可用");
                throw new CredentialExpiredException("No refresh token available");
            }
        }
        LOG.info("[HiBerNET-SSO-DEBUG] logIn: 返回AuthInfo, 用户名=" + session.getUsername());
        return session.toAuthInfo();
    }

    @Override
    public AuthInfo logInWhenCredentialsExpired() throws AuthenticationException {
        throw new CredentialExpiredException("Session expired, please log in again.");
    }

    @Override
    public AuthInfo playOffline() throws AuthenticationException {
        if (session.getUsername() == null || session.getUsername().isEmpty()) {
            throw new CredentialExpiredException("No username cached for offline play");
        }
        return session.toAuthInfo();
    }

    /// 公开元数据：写入 `accounts.json`，不得包含凭据。
    @Override
    public void writeMetadata(JsonObject metadata) {
        super.writeMetadata(metadata);
        metadata.addProperty(KEY_PROFILE_ID, getProfileID().toString());
        metadata.addProperty(KEY_PROFILE_NAME, getProfileName());
        LOG.info("[HiBerNET-SSO-DEBUG] writeMetadata: profileName=" + getProfileName()
                + ", profileID=" + getProfileID());
    }

    /// 私有数据：令牌等凭据单独存放。
    @Override
    public void writePrivateData(JsonObject privateData) {
        super.writePrivateData(privateData);
        privateData.addProperty(KEY_ACCESS_TOKEN, session.getAccessToken());
        privateData.addProperty(KEY_REFRESH_TOKEN, session.getRefreshToken() != null ? session.getRefreshToken() : "");
        privateData.addProperty(KEY_ID_TOKEN, session.getIdToken() != null ? session.getIdToken() : "");
        privateData.addProperty(KEY_EXPIRES_AT, session.getExpiresAt());
        LOG.info("[HiBerNET-SSO-DEBUG] writePrivateData: 已写入令牌, username=" + session.getUsername());
    }

    /// Restores an account from HMCL 3.16 metadata / privateData.
    static HiBerNETAccount fromStorage(HiBerNETService service, JsonObject metadata, JsonObject privateData) {
        LOG.info("[HiBerNET-SSO-DEBUG] fromStorage: 从 metadata/privateData 反序列化");

        AccountID accountID = Account.readAccountID(metadata);

        String username = getString(metadata, KEY_PROFILE_NAME);
        String profileUUIDStr = getString(metadata, KEY_PROFILE_ID);
        String accessToken = getString(privateData, KEY_ACCESS_TOKEN);
        String refreshToken = getString(privateData, KEY_REFRESH_TOKEN);
        String idToken = getString(privateData, KEY_ID_TOKEN);

        // 兼容旧版（3.15 时代）把用户名/UUID 存在私有数据里的记录
        if (username == null) username = getString(privateData, "username");
        if (profileUUIDStr == null) profileUUIDStr = getString(privateData, "profileUUID");

        long expiresAt = 0L;
        if (privateData.has(KEY_EXPIRES_AT) && !privateData.get(KEY_EXPIRES_AT).isJsonNull()) {
            expiresAt = privateData.get(KEY_EXPIRES_AT).getAsLong();
        }

        if (username == null || profileUUIDStr == null || accessToken == null) {
            LOG.warn("[HiBerNET-SSO-DEBUG] fromStorage: 关键字段缺失");
            throw new IllegalArgumentException("Failed to deserialize HiBerNET SSO session");
        }

        UUID profileUUID = UUID.fromString(profileUUIDStr);
        HiBerNETSession session = new HiBerNETSession(
                accessToken,
                (refreshToken != null && !refreshToken.isEmpty()) ? refreshToken : null,
                (idToken != null && !idToken.isEmpty()) ? idToken : null,
                username,
                profileUUID,
                expiresAt
        );
        return new HiBerNETAccount(accountID, service, session);
    }

    private static String getString(JsonObject object, String key) {
        if (object.has(key) && !object.get(key).isJsonNull()) {
            return object.get(key).getAsString();
        }
        return null;
    }

    @Override
    public void clearCache() {
        authenticated = false;
    }

    @Override
    public String toString() {
        return "HiBerNETAccount[accountID=" + getAccountID()
                + ", name=" + session.getUsername()
                + ", profileID=" + session.getProfileUUID() + "]";
    }
}
