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

import org.jetbrains.annotations.NotNullByDefault;

/// OIDC configuration constants for HiBerNET SSO.
@NotNullByDefault
public final class HiBerNETConstants {
    private HiBerNETConstants() {
    }

    /// The login type identifier used in account storage.
    public static final String LOGIN_TYPE = "hibernetSSO";

    /// Display name of this SSO provider.
    public static final String DISPLAY_NAME = "HiBerNET SSO";

    /// OIDC Issuer URL.
    public static final String ISSUER = "https://sso.hibernet.top/oidc";

    /// OIDC Authorization Endpoint.
    public static final String AUTHORIZATION_URL = ISSUER + "/auth";

    /// OIDC Token Endpoint.
    public static final String TOKEN_URL = ISSUER + "/token";

    /// OIDC UserInfo Endpoint.
    public static final String USER_INFO_URL = ISSUER + "/me";

    /// OIDC Logout Endpoint.
    public static final String LOGOUT_URL = ISSUER + "/session/end";

    /// OIDC JWKs Endpoint.
    public static final String JWKS_URL = ISSUER + "/jwks";

    /// OIDC Client ID.
    public static final String CLIENT_ID = "c22FUljpLTZBPGLo";

    /// OIDC Client Secret.
    public static final String CLIENT_SECRET = "OlKXDQT0H-v1OJG_d32ncceXw8YSqzIP";

    /// OIDC Scope. 必须包含 offline_access 才能获得 refresh_token。
    public static final String SCOPE = "openid email profile groups offline_access";

    /// OAuth grant type — the SSO server does not support device code flow.
    /// We only use Authorization Code flow with browser callback.
}
