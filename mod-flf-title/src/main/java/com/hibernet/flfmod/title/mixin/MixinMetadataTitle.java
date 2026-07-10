package com.hibernet.flfmod.title.mixin;

import org.jackhuang.hmcl.Metadata;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// 修改 Metadata.FULL_TITLE 静态字段。
/// 
/// <p>
/// 在 Metadata 类的静态初始化块 {@code <clinit>} 末尾，
/// 将 {@code FULL_TITLE} 字段的值追加 " - FLFHMCL已修改"。
/// 由于该字段不是编译时常量（含 {@code System.getProperty}），
/// JVM 不会对其进行编译期内联，因此修改后全局生效。
/// </p>
@Mixin(value = Metadata.class, remap = false)
public abstract class MixinMetadataTitle {

    @Shadow
    @Final
    @Mutable
    private static String FULL_TITLE;

    /// 在 Metadata 静态初始化完成后追加后缀。
    @Inject(method = "<clinit>", at = @At("RETURN"))
    private static void onStaticInit(CallbackInfo ci) {
        FULL_TITLE = FULL_TITLE + " - FLFHMCL已修改";
    }
}
