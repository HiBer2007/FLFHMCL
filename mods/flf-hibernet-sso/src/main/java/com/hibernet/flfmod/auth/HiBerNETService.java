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

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.annotations.SerializedName;
import org.jackhuang.hmcl.auth.*;
import org.jackhuang.hmcl.util.StringUtils;
import org.jackhuang.hmcl.util.io.HttpRequest;
import org.jackhuang.hmcl.util.io.NetworkUtils;
import org.jetbrains.annotations.NotNullByDefault;
import org.jetbrains.annotations.Nullable;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

import static org.jackhuang.hmcl.util.Lang.mapOf;
import static org.jackhuang.hmcl.util.Pair.pair;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;


/// OIDC authentication service for HiBerNET SSO.
///
/// Handles the Authorization Code flow with PKCE (S256).
/// Supports token refresh and user info retrieval.
@NotNullByDefault
public final class HiBerNETService {

    // Use a simple logger since we can't import org.jackhuang.hmcl.util.logging easily
    private static final Logger LOG = LogManager.getLogger(HiBerNETService.class);

    private static final Gson GSON = new GsonBuilder().create();

    /// Creates a new HiBerNET service.
    public HiBerNETService() {
    }

    // ---- Client Secret JWT 工具 ----

    /// 按 OIDC Client Secret JWT 规范生成 client_assertion（HS256 签名）。
    public static String createClientAssertion() throws AuthenticationException {
        try {
            long now = System.currentTimeMillis();
            long exp = now + 300_000; // 5 分钟后过期
            String jti = UUID.randomUUID().toString();
            String aud = HiBerNETConstants.TOKEN_URL;

            // Header: {"alg":"HS256","typ":"JWT"}
            String header = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));

            // Payload: {"iss":"<client_id>","sub":"<client_id>","aud":"<token_url>","jti":"<uuid>","exp":<ts>,"iat":<ts>}
            String payloadJson = "{\"iss\":\"" + HiBerNETConstants.CLIENT_ID
                    + "\",\"sub\":\"" + HiBerNETConstants.CLIENT_ID
                    + "\",\"aud\":\"" + aud
                    + "\",\"jti\":\"" + jti
                    + "\",\"exp\":" + (exp / 1000)
                    + ",\"iat\":" + (now / 1000) + "}";
            String payload = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));

            // Sign with HS256
            String signingInput = header + "." + payload;
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec keySpec = new SecretKeySpec(
                    HiBerNETConstants.CLIENT_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(keySpec);
            byte[] signature = mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8));
            String sig = Base64.getUrlEncoder().withoutPadding().encodeToString(signature);

            return signingInput + "." + sig;
        } catch (Exception e) {
            throw new AuthenticationException("Failed to create client assertion JWT", e);
        }
    }

    /// Performs the Authorization Code + PKCE flow.
    ///
    /// @param authorizationCode the authorization code from the OIDC callback
    /// @param redirectUri the redirect URI used in the authorization request
    /// @return the authenticated session
    /// @throws AuthenticationException if authentication fails
    public HiBerNETSession authenticate(String authorizationCode, String redirectUri, String codeVerifier) throws AuthenticationException {
        LOG.info("[HiBerNET-SSO-DEBUG] authenticate: 开始交换授权码, redirectUri=" + redirectUri
                + ", codeVerifier长度=" + (codeVerifier != null ? codeVerifier.length() : "null"));
        try {
            // Exchange authorization code for tokens
            LOG.info("[HiBerNET-SSO-DEBUG] authenticate: 请求 TOKEN_URL=" + HiBerNETConstants.TOKEN_URL);
            String clientAssertion = createClientAssertion();
            LOG.info("[HIBERNET-DEBUG] authenticate: JWT已生成, 长度=" + clientAssertion.length());

            // 构建请求参数
            Map<String, String> formData = new java.util.LinkedHashMap<>();
            formData.put("grant_type", "authorization_code");
            formData.put("code", authorizationCode);
            formData.put("redirect_uri", redirectUri);
            formData.put("client_id", HiBerNETConstants.CLIENT_ID);
            formData.put("client_assertion_type", "urn:ietf:params:oauth:client-assertion-type:jwt-bearer");
            formData.put("client_assertion", clientAssertion);
            // 显式请求 offline_access，确保服务端返回 refresh_token
            formData.put("scope", HiBerNETConstants.SCOPE);
            if (codeVerifier != null) {
                formData.put("code_verifier", codeVerifier);
                LOG.info("[HIBERNET-DEBUG] authenticate: 添加了code_verifier");
            }

            // 动态构建 pair 数组
            org.jackhuang.hmcl.util.Pair<String, String>[] pairs = new org.jackhuang.hmcl.util.Pair[formData.size()];
            int i = 0;
            for (Map.Entry<String, String> e : formData.entrySet()) {
                pairs[i++] = pair(e.getKey(), e.getValue());
            }

            TokenResponse tokenResponse = HttpRequest.POST(HiBerNETConstants.TOKEN_URL)
                    .form(pairs)
                    .accept("application/json")
                    .ignoreHttpCode()
                    .retry(3)
                    .getJson(TokenResponse.class);

            LOG.info("[HiBerNET-SSO-DEBUG] authenticate: token响应收到, error=" + tokenResponse.error
                    + ", accessToken=" + (tokenResponse.accessToken != null ? "存在" : "null")
                    + ", refreshToken=" + (tokenResponse.refreshToken != null ? "存在" : "null")
                    + ", idToken=" + (tokenResponse.idToken != null ? "存在" : "null")
                    + ", expiresIn=" + tokenResponse.expiresIn);

            if (tokenResponse.error != null) {
                throw new AuthenticationException("OIDC token error: " + tokenResponse.error
                        + (tokenResponse.errorDescription != null ? " - " + tokenResponse.errorDescription : ""));
            }
            if (tokenResponse.accessToken == null) {
                throw new ServerResponseMalformedException("No access token in OIDC response");
            }

            // Get user info from ID token or UserInfo endpoint
            String username;
            UUID profileUUID;

            if (tokenResponse.idToken != null) {
                // Decode ID token JWT payload to get user info
                IdTokenPayload idTokenPayload = decodeIdToken(tokenResponse.idToken);
                username = idTokenPayload.preferredUsername != null
                        ? idTokenPayload.preferredUsername
                        : (idTokenPayload.email != null ? idTokenPayload.email : idTokenPayload.sub);
                profileUUID = uuidFromString(idTokenPayload.sub);
                LOG.info("[HiBerNET-SSO-DEBUG] authenticate: 从ID Token解析用户, username=" + username + ", uuid=" + profileUUID);
            } else {
                // Fallback to UserInfo endpoint
                UserInfoResponse userInfo = fetchUserInfo(tokenResponse.accessToken);
                username = userInfo.preferredUsername != null
                        ? userInfo.preferredUsername
                        : (userInfo.email != null ? userInfo.email : userInfo.sub);
                profileUUID = uuidFromString(userInfo.sub);
                LOG.info("[HiBerNET-SSO-DEBUG] authenticate: 从UserInfo端点解析用户, username=" + username + ", uuid=" + profileUUID);
            }

            long expiresAt = tokenResponse.expiresIn > 0
                    ? System.currentTimeMillis() + (tokenResponse.expiresIn * 1000L)
                    : System.currentTimeMillis() + 3600_000L; // default 1 hour

            LOG.info("[HiBerNET-SSO-DEBUG] authenticate: session创建成功, expiresAt=" + new java.util.Date(expiresAt));

            return new HiBerNETSession(
                    tokenResponse.accessToken,
                    tokenResponse.refreshToken,
                    tokenResponse.idToken,
                    username,
                    profileUUID,
                    expiresAt
            );
        } catch (IOException e) {
            LOG.error("[HiBerNET-SSO-DEBUG] authenticate: IO异常: " + e.getMessage(), e);
            throw new ServerDisconnectException("Failed to connect to OIDC provider: " + e.getMessage(), e);
        }
    }

    /// Refreshes an expired session.
    ///
    /// @param refreshToken the refresh token
    /// @return a new session with fresh tokens
    /// @throws AuthenticationException if refresh fails
    public HiBerNETSession refresh(String refreshToken) throws AuthenticationException {
        LOG.info("[HiBerNET-SSO-DEBUG] refresh: 尝试刷新Token");
        try {
            TokenResponse tokenResponse = HttpRequest.POST(HiBerNETConstants.TOKEN_URL)
                    .form(
                            pair("client_id", HiBerNETConstants.CLIENT_ID),
                            pair("client_secret", HiBerNETConstants.CLIENT_SECRET),
                            pair("refresh_token", refreshToken),
                            pair("grant_type", "refresh_token"))
                    .accept("application/json")
                    .ignoreHttpCode()
                    .retry(3)
                    .getJson(TokenResponse.class);

            LOG.info("[HiBerNET-SSO-DEBUG] refresh: 响应收到, error=" + tokenResponse.error
                    + ", accessToken=" + (tokenResponse.accessToken != null ? "存在" : "null"));

            if (tokenResponse.error != null) {
                throw new CredentialExpiredException("Token refresh failed: " + tokenResponse.error
                        + (tokenResponse.errorDescription != null ? " - " + tokenResponse.errorDescription : ""));
            }
            if (tokenResponse.accessToken == null) {
                throw new ServerResponseMalformedException("No access token in refresh response");
            }

            // Re-decode ID token if present
            String username;
            UUID profileUUID;

            if (tokenResponse.idToken != null) {
                IdTokenPayload idTokenPayload = decodeIdToken(tokenResponse.idToken);
                username = idTokenPayload.preferredUsername != null
                        ? idTokenPayload.preferredUsername
                        : (idTokenPayload.email != null ? idTokenPayload.email : idTokenPayload.sub);
                profileUUID = uuidFromString(idTokenPayload.sub);
                LOG.info("[HiBerNET-SSO-DEBUG] refresh: 用户名=" + username + ", uuid=" + profileUUID);
            } else {
                UserInfoResponse userInfo = fetchUserInfo(tokenResponse.accessToken);
                username = userInfo.preferredUsername != null
                        ? userInfo.preferredUsername
                        : (userInfo.email != null ? userInfo.email : userInfo.sub);
                profileUUID = uuidFromString(userInfo.sub);
                LOG.info("[HiBerNET-SSO-DEBUG] refresh: 从UserInfo获取, 用户名=" + username + ", uuid=" + profileUUID);
            }

            long expiresAt = tokenResponse.expiresIn > 0
                    ? System.currentTimeMillis() + (tokenResponse.expiresIn * 1000L)
                    : System.currentTimeMillis() + 3600_000L;

            LOG.info("[HiBerNET-SSO-DEBUG] refresh: 新session创建成功, expiresAt=" + new java.util.Date(expiresAt));

            return new HiBerNETSession(
                    tokenResponse.accessToken,
                    tokenResponse.refreshToken,
                    tokenResponse.idToken,
                    username,
                    profileUUID,
                    expiresAt
            );
        } catch (IOException e) {
            LOG.error("[HiBerNET-SSO-DEBUG] refresh: IO异常: " + e.getMessage(), e);
            throw new ServerDisconnectException("Failed to refresh token: " + e.getMessage(), e);
        }
    }

    /// Fetches user info from the UserInfo endpoint.
    private UserInfoResponse fetchUserInfo(String accessToken) throws IOException, AuthenticationException {
        try {
            return HttpRequest.GET(HiBerNETConstants.USER_INFO_URL)
                    .authorization("Bearer", accessToken)
                    .accept("application/json")
                    .ignoreHttpCode()
                    .getJson(UserInfoResponse.class);
        } catch (IOException e) {
            throw e;
        }
    }

    /// Decodes an ID token JWT and extracts the payload.
    private IdTokenPayload decodeIdToken(String idToken) throws AuthenticationException {
        LOG.info("[HiBerNET-SSO-DEBUG] decodeIdToken: 开始解码ID Token");
        if (idToken == null) {
            throw new AuthenticationException("ID token is null");
        }

        String[] parts = idToken.split("\\.");
        if (parts.length < 2) {
            throw new ServerResponseMalformedException("Invalid ID token format");
        }

        try {
            byte[] payload = Base64.getUrlDecoder().decode(parts[1]);
            String json = new String(payload, StandardCharsets.UTF_8);
            return GSON.fromJson(json, IdTokenPayload.class);
        } catch (Exception e) {
            throw new ServerResponseMalformedException("Failed to decode ID token payload", e);
        }
    }

    /// Deterministically maps an OIDC sub claim (string) to a UUID v5.
    private static UUID uuidFromString(String sub) {
        // Use UUID v5 (SHA-1 based) to get a stable UUID from the sub claim
        return stableUUID(sub);
    }

    /// Creates a stable UUID from any string using SHA-256 hashing.
    private static UUID stableUUID(String input) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(input.getBytes(StandardCharsets.UTF_8));
            // Use first 16 bytes as UUID
            long msb = 0;
            long lsb = 0;
            for (int i = 0; i < 8; i++) {
                msb = (msb << 8) | (hash[i] & 0xFF);
            }
            for (int i = 8; i < 16; i++) {
                lsb = (lsb << 8) | (hash[i] & 0xFF);
            }
            // Set version to 4 (random) bits
            msb = (msb & 0xffffffffffff0fffL) | 0x0000000000004000L;
            // Set variant bits
            lsb = (lsb & 0x3fffffffffffffffL) | 0x8000000000000000L;
            return new UUID(msb, lsb);
        } catch (Exception e) {
            // Fallback: use random UUID
            return UUID.randomUUID();
        }
    }

    // ---- Token Response Models ----

    /// Response from the OIDC token endpoint.
    public static class TokenResponse {
        @SerializedName("access_token")
        @Nullable String accessToken;

        @SerializedName("refresh_token")
        @Nullable String refreshToken;

        @SerializedName("id_token")
        @Nullable String idToken;

        @SerializedName("token_type")
        @Nullable String tokenType;

        @SerializedName("expires_in")
        int expiresIn;

        @Nullable String error;

        @SerializedName("error_description")
        @Nullable String errorDescription;
    }

    /// Payload of the JWT ID token (decoded from base64).
    @SuppressWarnings("unused")
    private static class IdTokenPayload {
        @Nullable String sub;
        @Nullable String email;
        @Nullable String name;
        @SerializedName("preferred_username")
        @Nullable String preferredUsername;
        @Nullable String iss;
        @Nullable String aud;

        @SerializedName("email_verified")
        @Nullable Boolean emailVerified;

        @Nullable Long iat;
        @Nullable Long exp;
    }

    /// Response from the OIDC UserInfo endpoint.
    @SuppressWarnings("unused")
    private static class UserInfoResponse {
        @Nullable String sub;
        @Nullable String email;
        @Nullable String name;
        @SerializedName("preferred_username")
        @Nullable String preferredUsername;
    }
}
