package com.hibernet.flfmod.api.modpack.mixin;

import com.hibernet.flfmod.api.modpack.ModpackTypes;
import kala.compress.archivers.zip.ZipArchiveReader;
import org.jackhuang.hmcl.game.ModpackHelper;
import org.jackhuang.hmcl.modpack.Modpack;
import org.jackhuang.hmcl.modpack.ModpackProvider;
import org.jackhuang.hmcl.util.io.CompressingUtils;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.charset.Charset;
import java.nio.file.Path;
import java.util.Map;

/// 把注册表里的整合包类型接进 `ModpackHelper`。
@Mixin(value = ModpackHelper.class, remap = false)
public abstract class MixinModpackHelper {

    @Shadow
    @Final
    @Mutable
    private static Map<String, ModpackProvider> providers;

    @Inject(method = "<clinit>", at = @At("RETURN"), remap = false)
    private static void flf$installView(CallbackInfo ci) {
        providers = ModpackTypes.view(providers);
    }

    @Inject(method = "getProviderByType", at = @At("HEAD"), cancellable = true, remap = false)
    private static void flf$getByType(String type, CallbackInfoReturnable<ModpackProvider> cir) {
        ModpackProvider provider = ModpackTypes.getByType(type);
        if (provider != null) {
            cir.setReturnValue(provider);
        }
    }

    @Inject(method = "readModpackManifest", at = @At("HEAD"), cancellable = true, remap = false)
    private static void flf$detect(Path file, Charset charset, CallbackInfoReturnable<Modpack> cir) {
        for (ModpackProvider provider : ModpackTypes.all()) {
            try (ZipArchiveReader zip = CompressingUtils.openZipFile(file, charset)) {
                Modpack modpack = provider.readManifest(zip, file, charset);
                if (modpack != null) {
                    cir.setReturnValue(modpack);
                    return;
                }
            } catch (Throwable ignored) {
                // 不是这个类型，继续尝试
            }
        }
    }
}
