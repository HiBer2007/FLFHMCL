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

import org.jackhuang.hmcl.auth.AccountFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/// 负责把 HiBerNET SSO 账户工厂注册进 HMCL 的 `Accounts` 静态结构。
///
/// 从 Mixin 中抽出来单独实现，避免在 Mixin 类里堆积状态与逻辑；
/// 调用方（`MixinAccounts`）负责把更新后的 `FACTORIES` 列表写回影子字段。
public final class HiBerNETFactoryRegistry {

    private static final Logger LOG = LogManager.getLogger(HiBerNETFactoryRegistry.class);

    private static volatile HiBerNETAccountFactory factory;
    private static volatile boolean registered = false;

    private HiBerNETFactoryRegistry() {
    }

    /// 返回已注册的工厂；未注册时返回 null。
    public static HiBerNETAccountFactory get() {
        return factory;
    }

    /// 注册工厂。
    ///
    /// @param factories    当前的账户工厂列表（HMCL 的 `Accounts.FACTORIES`）
    /// @param type2factory 登录类型 → 工厂
    /// @param factory2type 工厂 → 登录类型
    /// @return 追加了 HiBerNET 工厂的新列表；若已注册过则返回 null
    public static synchronized List<AccountFactory<?>> register(
            List<AccountFactory<?>> factories,
            Map<String, AccountFactory<?>> type2factory,
            Map<AccountFactory<?>, String> factory2type) {
        if (registered) {
            return null;
        }
        registered = true;

        factory = new HiBerNETAccountFactory(new HiBerNETService());
        type2factory.put(HiBerNETConstants.LOGIN_TYPE, factory);
        factory2type.put(factory, HiBerNETConstants.LOGIN_TYPE);

        List<AccountFactory<?>> newList = new ArrayList<>(factories);
        newList.add(factory);
        LOG.info("[HiBerNET-SSO-DEBUG] 工厂注册成功");
        return Collections.unmodifiableList(newList);
    }
}
