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

import org.jackhuang.hmcl.auth.*;
import org.jetbrains.annotations.NotNullByDefault;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Map;
import java.util.Objects;

/// Account factory for HiBerNET SSO OIDC accounts.
///
/// Uses the Authorization Code flow (no device code support).
/// The `additionalData` parameter in `create()` must be a `String[]` containing
/// the authorization code and redirect URI.
@NotNullByDefault
public final class HiBerNETAccountFactory extends AccountFactory<HiBerNETAccount> {

    private static final Logger LOG = LogManager.getLogger(HiBerNETAccountFactory.class);

    static {
        LOG.info("[HiBerNET-SSO-DEBUG] HiBerNETAccountFactory 类已加载");
    }

    private final HiBerNETService service;

    /// Creates the factory.
    public HiBerNETAccountFactory(HiBerNETService service) {
        this.service = service;
    }

    @Override
    public AccountLoginType getLoginType() {
        return AccountLoginType.NONE;
    }

    /// Creates a new account via OIDC authorization code flow.
    ///
    /// @param selector ignored (no character selection for SSO)
    /// @param username ignored
    /// @param password ignored
    /// @param progressCallback ignored
    /// @param additionalData must be a {@link OAuthFlowData} containing the auth code and redirect URI
    /// @return the authenticated account
    /// @throws AuthenticationException if authentication fails
    @Override
    public HiBerNETAccount create(CharacterSelector selector,
                                   String username,
                                   String password,
                                   ProgressCallback progressCallback,
                                   Object additionalData) throws AuthenticationException {
        LOG.info("[HiBerNET-SSO-DEBUG] HiBerNETAccountFactory.create: 被调用");
        if (!(additionalData instanceof OAuthFlowData flowData)) {
            LOG.warn("[HiBerNET-SSO-DEBUG] create: additionalData类型错误, 需要 OAuthFlowData");
            throw new AuthenticationException("HiBerNET SSO requires OAuthFlowData with authorization code and redirect URI");
        }
        LOG.info("[HiBerNET-SSO-DEBUG] create: 使用OAuthFlowData创建账户");
        return new HiBerNETAccount(service, flowData.authorizationCode(), flowData.redirectUri(), null);
    }

    @Override
    @SuppressWarnings("unchecked")
    public HiBerNETAccount fromStorage(Map<Object, Object> storage) {
        LOG.info("[HiBerNET-SSO-DEBUG] HiBerNETAccountFactory.fromStorage: 开始反序列化");
        Objects.requireNonNull(storage);
        HiBerNETAccount account = HiBerNETAccount.fromStorage(service, storage);
        if (account == null) {
            LOG.warn("[HiBerNET-SSO-DEBUG] fromStorage: 反序列化失败");
            throw new IllegalArgumentException("Failed to deserialize HiBerNET SSO session");
        }
        LOG.info("[HiBerNET-SSO-DEBUG] fromStorage: 成功, 用户名=" + account.getUsername());
        return account;
    }

    /// Data object passed to {@link #create} for the OAuth flow.
    public record OAuthFlowData(String authorizationCode, String redirectUri) {
    }
}
