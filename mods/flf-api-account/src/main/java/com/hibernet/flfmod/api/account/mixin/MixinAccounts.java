package com.hibernet.flfmod.api.account.mixin;

import com.hibernet.flfmod.api.account.AccountTypes;
import com.hibernet.flfmod.api.account.bridge.AccountFactoriesView;
import com.hibernet.flfmod.api.account.bridge.AccountMapsView;
import org.jackhuang.hmcl.auth.Account;
import org.jackhuang.hmcl.auth.AccountFactory;
import org.jackhuang.hmcl.setting.Accounts;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Map;

/// 把 HMCL 的账户工厂静态表换成“内建 + 注册表”的实时视图，
/// 并接管 `Account` → 工厂、工厂 → 显示名的反查。
@Mixin(value = Accounts.class, remap = false, priority = 500)
public abstract class MixinAccounts {

    @Shadow
    @Final
    @Mutable
    private static List<AccountFactory<?>> FACTORIES;

    @Shadow
    @Final
    @Mutable
    private static Map<String, AccountFactory<?>> type2factory;

    @Shadow
    @Final
    @Mutable
    private static Map<AccountFactory<?>, String> factory2type;

    @Inject(method = "<clinit>", at = @At("RETURN"), remap = false)
    private static void flf$installLiveViews(CallbackInfo ci) {
        FACTORIES = new AccountFactoriesView(FACTORIES);
        type2factory = new AccountMapsView.TypeToFactory(type2factory);
        factory2type = new AccountMapsView.FactoryToType(factory2type);
    }

    @Inject(
            method = "getAccountFactory(Lorg/jackhuang/hmcl/auth/Account;)Lorg/jackhuang/hmcl/auth/AccountFactory;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void flf$factoryFor(Account account, CallbackInfoReturnable<AccountFactory<?>> cir) {
        AccountFactory<?> factory = AccountTypes.factoryFor(account);
        if (factory != null) {
            cir.setReturnValue(factory);
        }
    }

    @Inject(
            method = "getLocalizedLoginTypeName(Lorg/jackhuang/hmcl/auth/AccountFactory;)Ljava/lang/String;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void flf$displayName(AccountFactory<?> factory, CallbackInfoReturnable<String> cir) {
        String name = AccountTypes.displayNameFor(factory);
        if (name != null) {
            cir.setReturnValue(name);
        }
    }
}
