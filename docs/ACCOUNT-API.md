# FLF 账户 API 使用说明

`flf-api-account` 提供账户类型标准接口：实现一个 `AccountType` 并注册，
HMCL 的账户系统就会接纳这种账户 —— 新建账户弹窗出现新 tab、`accounts.json`
写入/读回 `type`、启动时按类型反查工厂，全部自动生效。

> 适用：`flf-api-account` 0.1.0 + HMCL 3.16.4（已验证）。

---

## 一、快速开始

```java
public final class MyAccountType implements AccountType<MyAccount> {
    public Identifier id() { return Identifier.of("mymod", "matrix"); }
    public String displayName() { return "Matrix 账户"; }
    public AccountFactory<MyAccount> factory() { return MyAccountFactory.INSTANCE; }
    public Class<MyAccount> accountClass() { return MyAccount.class; }
}

// mod 初始化阶段
AccountTypes.register(new MyAccountType());
```

注册后：

- 「新建账户」弹窗的 tab 列表会多出「Matrix 账户」；
- 登录成功后写入 `accounts.json`，`type` 字段为 `mymod:matrix`；
- 下次启动时按 `type` 找回工厂并调用 `fromStorage`；
- 启动器按账户实例反查工厂（用于启动、刷新皮肤等）。

---

## 二、接口说明

```java
public interface AccountType<T extends Account> {
    /// accounts.json 里的 "type" 字段，建议 namespace:path
    Identifier id();

    /// 新建账户 tab / 账户列表显示名（可以是 i18n key）
    String displayName();

    /// HMCL 账户工厂：create（登录）与 fromStorage（读取本地账户）
    AccountFactory<T> factory();

    /// 反查用：判断某个 Account 实例是否属于本类型
    Class<T> accountClass();
}
```

`AccountFactory` 是 HMCL 自己的抽象类，需要实现三个方法：

| 方法 | 说明 |
|------|------|
| `getLoginType()` | `NONE` / `USERNAME` / `USERNAME_PASSWORD`；决定新建账户弹窗显示哪些输入框 |
| `create(selector, username, password, callback, additionalData)` | 执行登录，返回账户实例 |
| `fromStorage(metadata, privateData)` | 从本地存储恢复账户（`metadata` 来自 `accounts.json`，`privateData` 来自凭据文件） |

`Account` 抽象类至少要实现：

```java
String getProfileName();
UUID getProfileID();
AuthInfo logIn() throws AuthenticationException;
AuthInfo playOffline() throws AuthenticationException;
```

`writeMetadata` 默认已经写入 `accountID`，一般不需要重写；
需要持久化的额外字段放 `writePrivateData` / `fromStorage` 的 `privateData` 里。

---

## 三、桥接原理（不需要自己写 Mixin）

| HMCL 位置 | 处理 |
|-----------|------|
| `Accounts.FACTORIES` | 替换为 live 视图：内建 + 注册表 + 运行时追加 |
| `Accounts.type2factory` | live Map：`get` 时查内建 + 注册表，并保留 `put` |
| `Accounts.factory2type` | live Map：`get` 时反查工厂，并保留 `put` |
| `Accounts.getAccountFactory(String)` | 走 live `type2factory`，自动生效 |
| `Accounts.parseAccount` | 走 live `type2factory`，自动生效 |
| `Accounts.getAccountFactory(Account)` | HEAD 注入：按 `accountClass().isInstance` 反查 |
| `Accounts.getLocalizedLoginTypeName` | HEAD 注入：返回 `displayName()` |
| `CreateAccountPane` | 枚举 `Accounts.FACTORIES`，自动出现新 tab |

## 四、UI 表现

- 新建账户弹窗：tab 标题 = `displayName()`（经 `I18n` 尝试翻译）；
- 弹窗标题：`account.create.<id>`，建议在语言文件里补这个 key，否则显示原始 key；
- 输入区：`AccountDetailsInputPane` 按 `getLoginType()` 渲染用户名/密码；
- 设备码 / 扫码等非用户名密码流程：需要 mod 自己弹窗完成登录，再把账户加入
  `Accounts.getAccounts()`（参考 `extensions/hibernet-sso` 的做法）。

## 五、存储格式

```json
{
  "type": "mymod:matrix",
  "accountID": "account-....",
  "...": "writeMetadata 写入的字段"
}
```

`privateData` 单独存放（`SettingsManager` 管理），适合放 token 等敏感数据。

## 六、限制

- 自定义 `Account` 子类仍需实现 HMCL 的抽象方法；
- 非标准登录流程需要 mod 自己提供 UI；
- `accounts.json` 的 `type` 必须是注册时的 `id().toString()`，改名会导致旧账户无法识别；
- 账户类型注册必须在 mod 初始化阶段完成（注册表冻结后会被拒绝）；
- `id()` 的命名空间必须等于注册方的 mod id（例如 `flf-test:demo`），`Registry` 会强制校验。

## 七、从旧 Mixin 迁移

之前直接通过 Mixin 改 `Accounts.FACTORIES` / 两张映射表的 mod，可以继续工作：

- `FACTORIES` 的 live 视图支持 `add` / `remove`；
- 两张映射表支持 `put` / `remove`；
- 新增代码建议改用 `AccountTypes.register(new MyAccountType())`，无需再写 Mixin。

## 八、参考实现

`mods/flf-test` 里的 `DemoAccount` / `DemoAccountFactory` / `DemoAccountType`
是完整示例，验证了：

- 新建账户弹窗出现「FLF 演示账户」tab；
- `writeMetadata` + `writePrivateData` → `fromStorage` 往返；
- `Accounts.getAccountFactory(account)` 反查到 `DemoAccountFactory`；
- `Accounts.getAccountFactory("flf:demo")` 字符串反查。
