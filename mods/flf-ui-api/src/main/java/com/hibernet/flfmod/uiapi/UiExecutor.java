package com.hibernet.flfmod.uiapi;

/// UI 执行器：把“按钮/行/命令”背后的真实动作从页面代码里解耦。
///
/// <p>mod 注册执行器后，节点只需要拿到执行器 ID；页面重建时动作不丢失。
/// 例如：</p>
/// <pre>{@code
/// api.registerExecutor(id("flf-sso:login"), ctx -> sso.login(ctx.value("account")));
/// Button b = new Button("登录");
/// b.setOnAction(e -> api.execute(id("flf-sso:login"), page));
/// }</pre>
@FunctionalInterface
public interface UiExecutor {
    void execute(UiContext context);
}
