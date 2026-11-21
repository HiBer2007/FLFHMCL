package com.hibernet.flfmod.api.mixin;

import com.hibernet.flfmod.api.event.EventResult;
import com.hibernet.flfmod.api.event.InstanceEvents;
import org.jackhuang.hmcl.game.DefaultGameRepository;
import org.jackhuang.hmcl.game.GameInstanceID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/// HMCL 3.17 的 GameRepository 没有 EventBus，这里在仓库入口触发 FLF 事件。
@Mixin(value = DefaultGameRepository.class, remap = false)
public abstract class MixinDefaultGameRepository {

    @Inject(method = "refresh", at = @At("HEAD"), cancellable = true, remap = false)
    private void flf$beforeRefresh(CallbackInfo ci) {
        if (InstanceEvents.REFRESHING.invoker()
                .before(new InstanceEvents.RefreshingEvent()) == EventResult.DENY) {
            ci.cancel();
        }
    }

    @Inject(method = "refresh", at = @At("RETURN"), remap = false)
    private void flf$afterRefresh(CallbackInfo ci) {
        InstanceEvents.REFRESHED.invoker()
                .onRefreshed(new InstanceEvents.RefreshedEvent());
    }

    @Inject(method = "renameInstance", at = @At("HEAD"), cancellable = true, remap = false)
    private void flf$beforeRename(GameInstanceID from, GameInstanceID to,
                                  CallbackInfoReturnable<Boolean> cir) {
        if (InstanceEvents.RENAMED.invoker()
                .before(new InstanceEvents.RenameEvent(from.id(), to.id())) == EventResult.DENY) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "removeInstanceFromDisk", at = @At("HEAD"), cancellable = true, remap = false)
    private void flf$beforeRemove(GameInstanceID id, CallbackInfoReturnable<Boolean> cir) {
        if (InstanceEvents.REMOVED.invoker()
                .before(new InstanceEvents.RemoveEvent(id.id())) == EventResult.DENY) {
            cir.setReturnValue(false);
        }
    }
}
