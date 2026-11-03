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

import org.jackhuang.hmcl.auth.AuthInfo;
import org.jetbrains.annotations.NotNullByDefault;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/// OIDC session data for HiBerNET SSO.
///
/// Stores the tokens, user info, and Minecraft profile data obtained from
/// the OIDC authorization server.
@NotNullByDefault
public final class HiBerNETSession {

    /// Key for serializing the access token.
    private static final String KEY_ACCESS_TOKEN = "accessToken";

    /// Key for serializing the refresh token.
    private static final String KEY_REFRESH_TOKEN = "refreshToken";

    /// Key for serializing the ID token.
    private static final String KEY_ID_TOKEN = "idToken";

    private static final Logger LOG = LogManager.getLogger(HiBerNETSession.class);

    static {
        LOG.info("[HiBerNET-SSO-DEBUG] HiBerNETSession 类已加载");
    }

    /// Key for serializing the username.
    private static final String KEY_USERNAME = "username";

    /// Key for serializing the profile UUID.
    private static final String KEY_PROFILE_UUID = "profileUUID";

    /// Key for serializing the token expiry.
    private static final String KEY_EXPIRES_AT = "expiresAt";

    private final String accessToken;
    private final @Nullable String refreshToken;
    private final @Nullable String idToken;
    private final String username;
    private final UUID profileUUID;
    private final long expiresAt;

    /// Creates a HiBerNET session.
    public HiBerNETSession(
            String accessToken,
            @Nullable String refreshToken,
            @Nullable String idToken,
            String username,
            UUID profileUUID,
            long expiresAt) {
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
        this.idToken = idToken;
        this.username = username;
        this.profileUUID = profileUUID;
        this.expiresAt = expiresAt;
        LOG.info("[HiBerNET-SSO-DEBUG] HiBerNETSession 创建: 用户名=" + username
                + ", uuid=" + profileUUID
                + ", refresehToken=" + (refreshToken != null ? "存在" : "null")
                + ", expires=" + new java.util.Date(expiresAt));
    }

    /// Returns the OAuth access token.
    public String getAccessToken() {
        return accessToken;
    }

    /// Returns the OAuth refresh token, or null if not provided.
    public @Nullable String getRefreshToken() {
        return refreshToken;
    }

    /// Returns the OIDC ID token, or null if not provided.
    public @Nullable String getIdToken() {
        return idToken;
    }

    /// Returns the display name / preferred username from OIDC.
    public String getUsername() {
        return username;
    }

    /// Returns the UUID derived from OIDC sub claim.
    public UUID getProfileUUID() {
        return profileUUID;
    }

    /// Returns the absolute time in milliseconds when this session expires.
    public long getExpiresAt() {
        return expiresAt;
    }

    /// Converts this session to an AuthInfo for game launching.
    public AuthInfo toAuthInfo() {
        return new AuthInfo(
                username,
                profileUUID,
                accessToken,
                "msa", // reuse MSA user type for compatibility
                "{}"
        );
    }

    /// Checks whether this session has a valid (non-expired) access token.
    public boolean isValid() {
        return System.currentTimeMillis() < expiresAt;
    }
}
