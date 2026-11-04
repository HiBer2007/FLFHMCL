package com.hibernet.flfmod.api.account.bridge;

import org.jackhuang.hmcl.auth.AccountFactory;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/// `Accounts.FACTORIES` 的实时视图：内建工厂 + 注册表 + 运行时追加。
///
/// <p>保留 `add`/`remove` 能力，兼容仍在直接操作 `Accounts.FACTORIES` 的旧模组。</p>
public final class AccountFactoriesView extends AbstractList<AccountFactory<?>> {

    private final List<AccountFactory<?>> builtins;
    private final List<AccountFactory<?>> extra = new CopyOnWriteArrayList<>();

    public AccountFactoriesView(List<AccountFactory<?>> builtins) {
        this.builtins = new ArrayList<>(builtins);
    }

    private List<AccountFactory<?>> snapshot() {
        List<AccountFactory<?>> all = new ArrayList<>(builtins);
        for (AccountFactory<?> factory : extra) {
            if (!containsIdentity(all, factory)) {
                all.add(factory);
            }
        }
        for (var type : com.hibernet.flfmod.api.account.AccountTypes.all()) {
            if (!containsIdentity(all, type.factory())) {
                all.add(type.factory());
            }
        }
        return all;
    }

    private static boolean containsIdentity(List<AccountFactory<?>> list, AccountFactory<?> factory) {
        for (AccountFactory<?> candidate : list) {
            if (candidate == factory) {
                return true;
            }
        }
        return false;
    }

    @Override
    public AccountFactory<?> get(int index) {
        return snapshot().get(index);
    }

    @Override
    public int size() {
        return snapshot().size();
    }

    @Override
    public void add(int index, AccountFactory<?> element) {
        extra.add(element);
        modCount++;
    }

    @Override
    public boolean remove(Object o) {
        boolean removed = extra.remove(o);
        if (removed) {
            modCount++;
        }
        return removed;
    }
}
