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
import org.jackhuang.hmcl.util.platform.CommandBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.file.Path;
import java.util.Map;

@Mixin(targets = "org.jackhuang.hmcl.game.HMCLGameLauncher", remap = false)
public abstract class MixinHMCLGameLauncher {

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

    @Inject(method = "appendJvmArgs", at = @At("RETURN"), remap = false)
    private void onAppendJvmArgs(CommandBuilder result, CallbackInfo ci) {
        // 获取实例根目录以读取实例配置
        Path versionRoot = null;
        if (mixinRepository != null && mixinVersion != null) {
            try {
                versionRoot = mixinRepository.getVersionRoot(mixinVersion.getId());
            } catch (Exception ignored) {}
        }

        Mode mode = SSOBridgeConfig.getLaunchMode(versionRoot);
        if (mode == Mode.OFF) return;

        Map<String, String> ssoInfo = SSOBridgeConfig.loadSSOInfo();
        if (ssoInfo == null) {
            LOG.info("[SSO-Bridge] 没有SSO账户信息，跳过传递");
            return;
        }

        if (mode == Mode.SYSTEM_PROPERTIES) {
            addSSOProperties(result, ssoInfo);
            LOG.info("[SSO-Bridge] 已通过系统参数传递SSO信息到游戏");
        } else if (mode == Mode.ENVIRONMENT_VARIABLES) {
            result.add("-DHiBerNET.SSO.useenv=true");
            LOG.info("[SSO-Bridge] 已设置环境变量模式标记");
        }
    }

    @Unique
    private static void addSSOProperties(CommandBuilder result, Map<String, String> info) {
        String username = info.get("username");
        String uuid = info.get("uuid");
        String accessToken = info.get("accessToken");
        String idToken = info.get("idToken");
        String expiresAt = info.get("expiresAt");
        if (username != null) result.add("-DHiBerNET.SSO.username=" + username);
        if (uuid != null)     result.add("-DHiBerNET.SSO.uuid=" + uuid);
        if (accessToken != null) result.add("-DHiBerNET.SSO.accesstoken=" + accessToken);
        if (idToken != null)  result.add("-DHiBerNET.SSO.idtoken=" + idToken);
        if (expiresAt != null) result.add("-DHiBerNET.SSO.expiresat=" + expiresAt);
    }
}
