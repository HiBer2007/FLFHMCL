/*
 * HiBerNET SSO Bridge — HMCL → Minecraft SSO info pass-through mod
 * Copyright (C) 2026 HiBerNET
 */
package com.hibernet.flfmod.auth.bridge.mixin;

import com.hibernet.flfmod.auth.bridge.SSOBridgeConfig;
import com.hibernet.flfmod.auth.bridge.SSOBridgeConfig.Mode;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.nio.file.Path;
import java.util.Map;

@Mixin(targets = "org.jackhuang.hmcl.game.LauncherHelper", remap = false)
public abstract class MixinLauncherHelper {

    @Unique
    private static final Logger LOG = LogManager.getLogger("hibernet-sso-bridge");

    @Shadow(remap = false)
    private org.jackhuang.hmcl.game.HMCLGameRepository repository;

    @Shadow(remap = false)
    private String selectedVersion;

    @Redirect(
        method = "launch0",
        at = @At(
            value = "INVOKE",
            target = "Lorg/jackhuang/hmcl/task/Task;executor()Lorg/jackhuang/hmcl/task/TaskExecutor;",
            remap = false
        ),
        remap = false,
        require = 0
    )
    private org.jackhuang.hmcl.task.TaskExecutor redirectExecutor(org.jackhuang.hmcl.task.Task<?> task) {
        org.jackhuang.hmcl.task.Task<?> ssoStep = task.thenComposeAsync(() -> {
            LOG.debug("[SSO-Bridge] [进度] 获取 SSO 参数...");
            try {
                Mode mode = Mode.OFF;
                if (repository != null && selectedVersion != null) {
                    try {
                        mode = SSOBridgeConfig.getLaunchMode(
                                repository.getVersionRoot(selectedVersion));
                    } catch (Exception e) {
                        mode = SSOBridgeConfig.getMode();
                    }
                } else {
                    mode = SSOBridgeConfig.getMode();
                }
                if (mode == Mode.OFF) {
                    LOG.debug("[SSO-Bridge] [进度] 未启用");
                    return null;
                }
                Map<String, String> info = SSOBridgeConfig.loadSSOInfo();
                if (info == null || !info.containsKey("username")) {
                    LOG.warn("[SSO-Bridge] [进度] 无账户信息");
                    return null;
                }
                LOG.info("[SSO-Bridge] [进度] 就绪 用户={} 模式={}", info.get("username"), mode);
            } catch (Exception e) {
                LOG.warn("[SSO-Bridge] [进度] 失败: {}", e.toString());
            }
            return null;
        }).withStage("sso.bridge.params");
        return ssoStep.executor();
    }
}
