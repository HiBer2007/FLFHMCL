/*
 * HiBerNET SSO Bridge — HMCL → Minecraft SSO info pass-through mod
 * Copyright (C) 2026 HiBerNET
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.hibernet.flfmod.auth.bridge.mixin;

import com.hibernet.flfmod.auth.bridge.SSOBridgeConfig;
import com.hibernet.flfmod.auth.bridge.SSOBridgeConfig.Mode;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/// Mixin 注入 {@link DefaultLauncher#getEnvVars(Path)}，
/// 在环境变量 map 中添加 SSO 信息。
@Mixin(targets = "org.jackhuang.hmcl.launch.DefaultLauncher", remap = false)
public abstract class MixinDefaultLauncher {

    @Unique
    private static final Logger LOG = LogManager.getLogger("hibernet-sso-bridge");

    @Unique
    private org.jackhuang.hmcl.game.GameRepository mixinRepository;

    @Unique
    private org.jackhuang.hmcl.game.Version mixinVersion;

    /// 通过构造函数注入捕获父类 Launcher 中的 protected final 字段。
    @Inject(
        method = "<init>(Lorg/jackhuang/hmcl/game/GameRepository;Lorg/jackhuang/hmcl/game/Version;Lorg/jackhuang/hmcl/auth/AuthInfo;Lorg/jackhuang/hmcl/game/LaunchOptions;Lorg/jackhuang/hmcl/launch/ProcessListener;Z)V",
        at = @At("RETURN"),
        remap = false
    )
    private void onInit(org.jackhuang.hmcl.game.GameRepository repository,
                        org.jackhuang.hmcl.game.Version version,
                        org.jackhuang.hmcl.auth.AuthInfo authInfo,
                        org.jackhuang.hmcl.game.LaunchOptions options,
                        org.jackhuang.hmcl.launch.ProcessListener listener,
                        boolean daemon,
                        CallbackInfo ci) {
        this.mixinRepository = repository;
        this.mixinVersion = version;
    }

    @Inject(method = "getEnvVars", at = @At("RETURN"), remap = false)
    private void onGetEnvVars(Path nativeFolder, CallbackInfoReturnable<Map<String, String>> cir) {
        Path versionRoot = null;
        if (mixinRepository != null && mixinVersion != null) {
            try {
                versionRoot = mixinRepository.getVersionRoot(mixinVersion.getId());
            } catch (Exception ignored) {}
        }

        if (SSOBridgeConfig.getLaunchMode(versionRoot) != Mode.ENVIRONMENT_VARIABLES) {
            return;
        }

        Map<String, String> ssoInfo = SSOBridgeConfig.loadSSOInfo();
        if (ssoInfo == null) return;

        LOG.info("[SSO-Bridge] 正在将SSO信息注入到环境变量");

        Map<String, String> modified = new LinkedHashMap<>(cir.getReturnValue());
        putIfPresent(modified, ssoInfo, "username", "HiBerNET.SSO.username");
        putIfPresent(modified, ssoInfo, "uuid", "HiBerNET.SSO.uuid");
        putIfPresent(modified, ssoInfo, "accessToken", "HiBerNET.SSO.accesstoken");
        putIfPresent(modified, ssoInfo, "idToken", "HiBerNET.SSO.idtoken");
        putIfPresent(modified, ssoInfo, "expiresAt", "HiBerNET.SSO.expiresat");

        cir.setReturnValue(modified);
        LOG.info("[SSO-Bridge] 已通过环境变量传递SSO信息到游戏");
    }

    @Unique
    private static void putIfPresent(Map<String, String> env, Map<String, String> info, String key, String envName) {
        String value = info.get(key);
        if (value != null) env.put(envName, value);
    }
}
