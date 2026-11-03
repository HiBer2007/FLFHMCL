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
import com.hibernet.flfmod.auth.HiBerNETConstants;
import com.hibernet.flfmod.auth.HiBerNETService;
import org.jackhuang.hmcl.auth.Account;
import org.jackhuang.hmcl.auth.AccountFactory;
import org.jackhuang.hmcl.auth.microsoft.MicrosoftAccount;
import org.jackhuang.hmcl.auth.offline.OfflineAccount;
import org.jackhuang.hmcl.setting.Accounts;
import org.spongepowered.asm.mixin.Mixin;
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
/// Since HMCL's `Accounts.FACTORIES`, `type2factory`, and `factory2type` are
/// `static final` and initialized in a `static` block, we must use @Inject
/// at a static initialization point to add our factory via reflection.
@Mixin(value = Accounts.class, remap = false)
public abstract class MixinAccounts {

    private static final Logger LOG = LogManager.getLogger(MixinAccounts.class);

    static {
        LOG.info("[HiBerNET-SSO-DEBUG] MixinAccounts 类加载");
    }

    /// Injected at the end of the `static {}` initializer to register the HiBerNET SSO factory.
    ///
    /// We use reflection to modify the unmodifiable lists/maps because they are
    /// declared as `static final` with `immutableListOf` and `HashMap` (for maps).
    @Inject(method = "getLoginType", at = @At("HEAD"), remap = false, require = 1)
    private static void ensureFactoryRegistered(AccountFactory<?> factory, CallbackInfoReturnable<String> cir) {
        // Ensure our factory is registered on first access
        registerHiBerNETFactoryOnce();
    }

    /// Injected at the start of `getAccountFactory(String)` to ensure our type is recognized.
    @Inject(method = "getAccountFactory(Ljava/lang/String;)Lorg/jackhuang/hmcl/auth/AccountFactory;", at = @At("HEAD"), remap = false, require = 1)
    private static void ensureTypeRegistered(String loginType, CallbackInfoReturnable<AccountFactory<?>> cir) {
        registerHiBerNETFactoryOnce();
    }

    /// Injected to handle account factory resolution for HiBerNETAccount instances.
    @Inject(method = "getAccountFactory(Lorg/jackhuang/hmcl/auth/Account;)Lorg/jackhuang/hmcl/auth/AccountFactory;", at = @At("HEAD"), remap = false, require = 1, cancellable = true)
    private static void handleHiBerNETAccount(Account account, CallbackInfoReturnable<AccountFactory<?>> cir) {
        if (account instanceof HiBerNETAccount) {
            registerHiBerNETFactoryOnce();
            cir.setReturnValue(getRegisteredFactory());
        }
    }

    @Unique
    private static volatile boolean factoryRegistered = false;

    @Unique
    private static HiBerNETAccountFactory registeredFactory = null;

    /// Registers the HiBerNET SSO factory into HMCL's Accounts static structures.
    @Unique
    @SuppressWarnings("unchecked")
    private static synchronized void registerHiBerNETFactoryOnce() {
        if (factoryRegistered) {
            LOG.info("[HiBerNET-SSO-DEBUG] registerHiBerNETFactoryOnce: 已注册, 跳过");
            return;
        }
        LOG.info("[HiBerNET-SSO-DEBUG] registerHiBerNETFactoryOnce: 开始注册");
        factoryRegistered = true;

        try {
            HiBerNETService service = new HiBerNETService();
            registeredFactory = new HiBerNETAccountFactory(service);

            // ---- Modify FACTORIES list ----
            // FACTORIES is an immutableListOf, so we need to replace the field
            java.lang.reflect.Field factoriesField = Accounts.class.getDeclaredField("FACTORIES");
            factoriesField.setAccessible(true);

            List<AccountFactory<?>> originalList = (List<AccountFactory<?>>) factoriesField.get(null);
            // Create a new mutable list, add all original factories, then add ours
            java.util.List<AccountFactory<?>> newList = new java.util.ArrayList<>(originalList);
            newList.add(registeredFactory);
            // 在 Java 12+ 中，static final 引用字段可以直接通过 setAccessible(true) + set() 修改值
            factoriesField.set(null, java.util.Collections.unmodifiableList(newList));

            // ---- Modify type2factory map ----
            java.lang.reflect.Field type2factoryField = Accounts.class.getDeclaredField("type2factory");
            type2factoryField.setAccessible(true);
            Map<String, AccountFactory<?>> type2factory = (Map<String, AccountFactory<?>>) type2factoryField.get(null);
            type2factory.put(HiBerNETConstants.LOGIN_TYPE, registeredFactory);

            // ---- Modify factory2type map ----
            java.lang.reflect.Field factory2typeField = Accounts.class.getDeclaredField("factory2type");
            factory2typeField.setAccessible(true);
            Map<AccountFactory<?>, String> factory2type = (Map<AccountFactory<?>, String>) factory2typeField.get(null);
            factory2type.put(registeredFactory, HiBerNETConstants.LOGIN_TYPE);

            LOG.info("[HiBerNET-SSO-DEBUG] 工厂注册成功");
        } catch (Exception e) {
            LOG.error("[HiBerNET-SSO-DEBUG] 工厂注册失败: " + e.getMessage(), e);
        }
    }

    /// Returns the registered HiBerNET account factory.
    @Unique
    private static HiBerNETAccountFactory getRegisteredFactory() {
        if (registeredFactory == null) {
            registerHiBerNETFactoryOnce();
        }
        return registeredFactory;
    }
}
