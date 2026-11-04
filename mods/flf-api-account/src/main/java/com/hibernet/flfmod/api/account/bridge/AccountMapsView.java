package com.hibernet.flfmod.api.account.bridge;

import com.hibernet.flfmod.api.account.AccountType;
import com.hibernet.flfmod.api.account.AccountTypes;
import org.jackhuang.hmcl.auth.AccountFactory;

import java.util.AbstractMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/// `Accounts.type2factory` / `factory2type` 的实时视图。
///
/// <p>既查询注册表，也保留 `put`/`remove`，兼容仍直接写这两张表的旧模组。</p>
public final class AccountMapsView {

    private AccountMapsView() {
    }

    /// `type`（字符串）→ 工厂。
    public static final class TypeToFactory extends AbstractMap<String, AccountFactory<?>> {

        private final Map<String, AccountFactory<?>> builtins;
        private final Map<String, AccountFactory<?>> extra = new ConcurrentHashMap<>();

        public TypeToFactory(Map<String, AccountFactory<?>> builtins) {
            this.builtins = builtins;
        }

        @Override
        public AccountFactory<?> get(Object key) {
            AccountFactory<?> added = extra.get(key);
            if (added != null) {
                return added;
            }
            AccountFactory<?> builtin = builtins.get(key);
            if (builtin != null) {
                return builtin;
            }
            if (!(key instanceof String type)) {
                return null;
            }
            for (AccountType<?> accountType : AccountTypes.all()) {
                if (accountType.id().toString().equals(type)) {
                    return accountType.factory();
                }
            }
            return null;
        }

        @Override
        public AccountFactory<?> put(String key, AccountFactory<?> value) {
            return extra.put(key, value);
        }

        @Override
        public AccountFactory<?> remove(Object key) {
            return extra.remove(key);
        }

        @Override
        public boolean containsKey(Object key) {
            return get(key) != null;
        }

        @Override
        public Set<Entry<String, AccountFactory<?>>> entrySet() {
            Map<String, AccountFactory<?>> all = new LinkedHashMap<>(builtins);
            all.putAll(extra);
            for (AccountType<?> type : AccountTypes.all()) {
                all.putIfAbsent(type.id().toString(), type.factory());
            }
            return all.entrySet();
        }
    }

    /// 工厂 → `type`（字符串）。
    public static final class FactoryToType extends AbstractMap<AccountFactory<?>, String> {

        private final Map<AccountFactory<?>, String> builtins;
        private final Map<AccountFactory<?>, String> extra = new ConcurrentHashMap<>();

        public FactoryToType(Map<AccountFactory<?>, String> builtins) {
            this.builtins = builtins;
        }

        @Override
        public String get(Object key) {
            String added = extra.get(key);
            if (added != null) {
                return added;
            }
            String builtin = builtins.get(key);
            if (builtin != null) {
                return builtin;
            }
            for (AccountType<?> type : AccountTypes.all()) {
                if (type.factory() == key) {
                    return type.id().toString();
                }
            }
            return null;
        }

        @Override
        public String put(AccountFactory<?> key, String value) {
            return extra.put(key, value);
        }

        @Override
        public String remove(Object key) {
            return extra.remove(key);
        }

        @Override
        public boolean containsKey(Object key) {
            return get(key) != null;
        }

        @Override
        public Set<Entry<AccountFactory<?>, String>> entrySet() {
            Map<AccountFactory<?>, String> all = new LinkedHashMap<>(builtins);
            all.putAll(extra);
            for (AccountType<?> type : AccountTypes.all()) {
                all.putIfAbsent(type.factory(), type.id().toString());
            }
            return all.entrySet();
        }
    }
}
