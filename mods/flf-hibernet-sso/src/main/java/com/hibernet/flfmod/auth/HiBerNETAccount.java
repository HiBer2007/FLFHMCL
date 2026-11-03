package com.hibernet.flfmod.auth;

import org.jackhuang.hmcl.auth.*;

import java.util.*;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/// Self-contained OIDC account for HiBerNET SSO.
/// Completely independent of HMCL's internal AccountID system.
public final class HiBerNETAccount extends OAuthAccount {

    private static final Logger LOG = LogManager.getLogger(HiBerNETAccount.class);

    private final HiBerNETService service;

    private boolean authenticated = false;
    private HiBerNETSession session;

    /// Creates a new account from a fresh OIDC authentication.
    protected HiBerNETAccount(HiBerNETService service, String authorizationCode, String redirectUri, String codeVerifier) throws AuthenticationException {
        super();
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
    protected HiBerNETAccount(HiBerNETService service, HiBerNETSession session) {
        super();
        this.service = Objects.requireNonNull(service);
        this.session = Objects.requireNonNull(session);
        this.authenticated = session.isValid();
        LOG.info("[HiBerNET-SSO-DEBUG] HiBerNETAccount 反序列化: 用户名=" + session.getUsername()
                + ", isValid=" + session.isValid());
    }

    @Override
    public String getUsername() {
        return session.getUsername();
    }

    @Override
    public String getCharacter() {
        return session.getUsername();
    }

    @Override
    public UUID getUUID() {
        return session.getProfileUUID();
    }

    public HiBerNETSession getSessionForSerialization() {
        return session;
    }

    @Override
    public String getIdentifier() {
        return "hibernet_" + session.getProfileUUID().toString();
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

    /// Serialize to storage Map (HMCL 3.15.2 compatible).
    @Override
    public Map<Object, Object> toStorage() {
        Map<Object, Object> storage = new LinkedHashMap<>();
        storage.put("username", session.getUsername());
        storage.put("profileUUID", session.getProfileUUID().toString());
        storage.put("accessToken", session.getAccessToken());
        storage.put("refreshToken", session.getRefreshToken() != null ? session.getRefreshToken() : "");
        storage.put("idToken", session.getIdToken() != null ? session.getIdToken() : "");
        storage.put("expiresAt", session.getExpiresAt());
        LOG.info("[HiBerNET-SSO-DEBUG] toStorage: 存储账户数据, username=" + session.getUsername());
        return storage;
    }

    /// Restore from storage Map.
    public static HiBerNETAccount fromStorage(HiBerNETService service, Map<?, ?> storage) {
        LOG.info("[HiBerNET-SSO-DEBUG] fromStorage: 从Map反序列化");
        String username = (String) storage.get("username");
        String profileUUIDStr = (String) storage.get("profileUUID");
        String accessToken = (String) storage.get("accessToken");
        String refreshToken = (String) storage.get("refreshToken");
        String idToken = (String) storage.get("idToken");
        long expiresAt = storage.containsKey("expiresAt") ? ((Number) storage.get("expiresAt")).longValue() : 0L;

        if (username == null || profileUUIDStr == null || accessToken == null) {
            LOG.warn("[HiBerNET-SSO-DEBUG] fromStorage: 关键字段缺失");
            return null;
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
        return new HiBerNETAccount(service, session);
    }

    @Override
    public void clearCache() {
        authenticated = false;
    }

    @Override
    public String toString() {
        return "HiBerNETAccount[name=" + session.getUsername() + ", uuid=" + session.getProfileUUID() + "]";
    }
}
