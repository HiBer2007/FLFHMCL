package com.hibernet.flfmod.modernsyn.mixin;

import com.hibernet.flfmod.modernsyn.ModernSynModpackProvider;
import org.jackhuang.hmcl.modpack.ModpackProvider;
import org.jackhuang.hmcl.game.ModpackHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.logging.Logger;

/// Injects ModernSynModpackProvider into ModpackHelper's provider lookup.
///
/// When HMCL reads a modpack.cfg with type "ModernSyn", this Mixin
/// ensures the correct provider is returned.
@Mixin(value = ModpackHelper.class, remap = false)
public abstract class ModpackHelperMixin {

    private static final Logger LOG = Logger.getLogger(ModpackHelperMixin.class.getName());

    /// Intercepts getProviderByType to return our ModernSyn provider.
    @Inject(method = "getProviderByType", at = @At("RETURN"), cancellable = true, remap = false, require = 1)
    private static void onGetProviderByType(String type, CallbackInfoReturnable<ModpackProvider> cir) {
        if (ModernSynModpackProvider.TYPE.equals(type)) {
            if (cir.getReturnValue() == null) {
                LOG.info("ModernSyn: providing ModpackProvider for type=" + type);
                cir.setReturnValue(ModernSynModpackProvider.INSTANCE);
            }
        }
    }
}
