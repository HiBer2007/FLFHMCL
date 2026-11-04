package com.hibernet.flfmod.api.account;

import com.hibernet.flfmod.api.registry.Identifier;
import com.hibernet.flfmod.api.registry.Registries;
import com.hibernet.flfmod.api.registry.Registry;
import com.hibernet.flfmod.api.registry.RegistryKey;
import org.jackhuang.hmcl.auth.Account;
import org.jackhuang.hmcl.auth.AccountFactory;
import org.jackhuang.hmcl.util.i18n.I18n;

import java.util.List;

/// 账户类型注册表。
public final class AccountTypes {

    private static final Registry<AccountType<?>> REGISTRY = Registries.track(
            Registry.create(RegistryKey.of("flf:account_types", castClass())));

    private AccountTypes() {
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Class<AccountType<?>> castClass() {
        return (Class) AccountType.class;
    }

    /// 注册一种账户类型；必须在 mod 初始化阶段调用。
    public static AccountType<?> register(AccountType<?> type) {
        REGISTRY.register(type.id(), type);
        return type;
    }

    /// 尝试注册；冲突或已冻结时返回 `false`。
    public static boolean tryRegister(AccountType<?> type) {
        return REGISTRY.tryRegister(type.id(), type);
    }

    public static List<AccountType<?>> all() {
        return REGISTRY.entries().stream().map(Registry.Entry::value).toList();
    }

    public static int count() {
        return REGISTRY.size();
    }

    /// 按账户实例反查工厂；没有注册的类型返回 `null`。
    public static AccountFactory<?> factoryFor(Account account) {
        if (account == null) {
            return null;
        }
        for (AccountType<?> type : all()) {
            if (type.accountClass().isInstance(account)) {
                return type.factory();
            }
        }
        return null;
    }

    /// 按工厂反查登录类型 id；没有注册的类型返回 `null`。
    public static String loginTypeFor(AccountFactory<?> factory) {
        if (factory == null) {
            return null;
        }
        for (AccountType<?> type : all()) {
            if (type.factory() == factory) {
                return type.id().toString();
            }
        }
        return null;
    }

    /// 按工厂反查显示名；没有注册的类型返回 `null`。
    public static String displayNameFor(AccountFactory<?> factory) {
        if (factory == null) {
            return null;
        }
        for (AccountType<?> type : all()) {
            if (type.factory() == factory) {
                String name = type.displayName();
                try {
                    return I18n.i18n(name);
                } catch (Throwable ignored) {
                    return name;
                }
            }
        }
        return null;
    }

    /// 注册表本身（供调试/统计）。
    public static Registry<AccountType<?>> registry() {
        return REGISTRY;
    }
}
