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
package com.hibernet.flfmod.auth.mixin;

import com.hibernet.flfmod.auth.HiBerNETAccount;
import com.hibernet.flfmod.auth.HiBerNETAccountFactory;
import com.hibernet.flfmod.auth.HiBerNETFactoryRegistry;
import org.jackhuang.hmcl.auth.Account;
import org.jackhuang.hmcl.auth.AccountFactory;
import org.jackhuang.hmcl.setting.Accounts;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Map;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/// Mixin that registers the HiBerNET SSO account factory into HMCL's Accounts system.
///
/// HMCL 的 `Accounts.FACTORIES` 是 `static final` 的不可变列表，
/// 这里用 Mixin 的 `@Mutable` 影子字段整体替换，而不是反射改写 final 字段
/// —— JDK 25 起反射写 static final 会抛 `IllegalAccessException`。
@Mixin(value = Accounts.class, remap = false)
public abstract class MixinAccounts {

    private static final Logger LOG = LogManager.getLogger(MixinAccounts.class);

    static {
        LOG.info("[HiBerNET-SSO-DEBUG] MixinAccounts 类加载");
    }

    /// HMCL 的账户工厂列表（不可变），用 @Mutable 允许整体替换。
    @Shadow
    @Final
    @Mutable
    private static List<AccountFactory<?>> FACTORIES;

    /// 登录类型 → 工厂 映射（Map 本身可变，直接 put）。
    @Shadow
    @Final
    private static Map<String, AccountFactory<?>> type2factory;

    /// 工厂 → 登录类型 映射。
    @Shadow
    @Final
    private static Map<AccountFactory<?>, String> factory2type;

    /// Injected at the start of `getLoginType` to ensure the factory is registered.
    @Inject(method = "getLoginType", at = @At("HEAD"), remap = false, require = 1)
    private static void ensureFactoryRegistered(AccountFactory<?> factory, CallbackInfoReturnable<String> cir) {
        ensureRegistered();
    }

    /// Injected at the start of `getAccountFactory(String)` to ensure our type is recognized.
    @Inject(method = "getAccountFactory(Ljava/lang/String;)Lorg/jackhuang/hmcl/auth/AccountFactory;", at = @At("HEAD"), remap = false, require = 1)
    private static void ensureTypeRegistered(String loginType, CallbackInfoReturnable<AccountFactory<?>> cir) {
        ensureRegistered();
    }

    /// Injected to handle account factory resolution for HiBerNETAccount instances.
    @Inject(method = "getAccountFactory(Lorg/jackhuang/hmcl/auth/Account;)Lorg/jackhuang/hmcl/auth/AccountFactory;", at = @At("HEAD"), remap = false, require = 1, cancellable = true)
    private static void handleHiBERNETAccount(Account account, CallbackInfoReturnable<AccountFactory<?>> cir) {
        if (account instanceof HiBerNETAccount) {
            ensureRegistered();
            cir.setReturnValue(HiBerNETFactoryRegistry.get());
        }
    }

    /// 幂等注册：把 HiBerNET 工厂加入 HMCL 的静态结构。
    @Unique
    private static void ensureRegistered() {
        if (HiBerNETFactoryRegistry.get() != null) {
            return;
        }
        try {
            List<AccountFactory<?>> updated = HiBerNETFactoryRegistry.register(FACTORIES, type2factory, factory2type);
            if (updated != null) {
                FACTORIES = updated;
            }
        } catch (Throwable e) {
            LOG.error("[HiBerNET-SSO-DEBUG] 工厂注册失败: " + e.getMessage(), e);
        }
    }
}
