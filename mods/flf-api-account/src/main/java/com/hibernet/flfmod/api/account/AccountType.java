package com.hibernet.flfmod.api.account;

import com.hibernet.flfmod.api.registry.Identifier;
import org.jackhuang.hmcl.auth.Account;
import org.jackhuang.hmcl.auth.AccountFactory;

/// 账户类型标准接口。
///
/// <p>实现本接口并注册后，HMCL 的账户系统会自动接纳这种账户：
/// 新建账户弹窗出现新 tab、`accounts.json` 写入/读回 `type`、启动时按类型反查工厂。</p>
///
/// <pre>{@code
/// AccountTypes.register(new AccountType<MyAccount>() {
///     public Identifier id() { return Identifier.of("mymod", "matrix"); }
///     public String displayName() { return "Matrix 账户"; }
///     public AccountFactory<MyAccount> factory() { return MY_FACTORY; }
///     public Class<MyAccount> accountClass() { return MyAccount.class; }
/// });
/// }</pre>
public interface AccountType<T extends Account> {

    /// `accounts.json` 里的 `type` 字段；建议使用 `namespace:path`。
    Identifier id();

    /// 新建账户弹窗 / 账户列表上显示的名字（可以是 i18n key）。
    String displayName();

    /// HMCL 的账户工厂：负责 `create`（登录）与 `fromStorage`（读取本地账户）。
    AccountFactory<T> factory();

    /// 反查用：给定 `Account` 实例判断是否属于本类型。
    Class<T> accountClass();
}
