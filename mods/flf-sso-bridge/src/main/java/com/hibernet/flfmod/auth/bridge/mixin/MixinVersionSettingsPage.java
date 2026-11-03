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
import com.hibernet.flfmod.auth.bridge.SSOBridgeEvent;
import javafx.beans.property.BooleanProperty;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jackhuang.hmcl.setting.Profile;
import org.jackhuang.hmcl.ui.construct.ComponentList;
import org.jackhuang.hmcl.ui.construct.LineSelectButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin 注入 HMCL 3.15.x 的 VersionSettingsPage。
 *
 * 覆盖：
 * - 实例管理 → 游戏设置 (VersionSettingsPage(false))
 * - 设置 → 全局游戏设置 (VersionSettingsPage(true))
 */
@Mixin(targets = "org.jackhuang.hmcl.ui.versions.VersionSettingsPage", remap = false)
public abstract class MixinVersionSettingsPage {

    @Unique
    private static final Logger LOG = LogManager.getLogger("hibernet-sso-bridge");

    @Shadow(remap = false)
    private javafx.scene.layout.VBox rootPane;

    /// "启用实例特定游戏设置"复选框对应的 BooleanProperty。
    /// true = 实例特定设置已启用（即覆写模式）；false = 使用全局设置（即继承模式）。
    @Shadow(remap = false)
    private BooleanProperty enableSpecificSettings;

    @Shadow(remap = false)
    private Profile profile;

    @Unique
    private String versionId;

    @Unique
    private LineSelectButton<Mode> modeSelector;

    @Unique
    private boolean globalSetting = true;

    @Unique
    private boolean settingFromExternalEvent = false;

    @Inject(method = "<init>(Z)V", at = @At("RETURN"), remap = false)
    private void onInit(boolean globalSetting, CallbackInfo ci) {
        try {
            String version = System.getProperty("flfhmcl.hmclVersion", "3.15");
            if (!version.startsWith("3.15")) return;

            this.globalSetting = globalSetting;
            SSOBridgeConfig.load();
            LOG.debug("[SSO-Bridge] v15 构造: mode={}, globalSetting={}",
                    SSOBridgeConfig.getMode(), globalSetting);
            addSSOBridgeSection();
            SSOBridgeEvent.onModeChanged(this::onModeChanged);
        } catch (Exception e) {
            LOG.warn("[SSO-Bridge] v15 添加设置项失败: {}", e.getMessage());
        }
    }

    @Unique
    private void addSSOBridgeSection() {
        var ssoSettings = new ComponentList();

        modeSelector = new LineSelectButton<Mode>();
        modeSelector.setTitle("SSO 传递模式");
        modeSelector.setSubtitle("选择如何将 SSO 信息传递到游戏");
        modeSelector.setItems(Mode.values());
        modeSelector.setNullSafeConverter(mode -> {
            if (mode == null) return "关闭";
            return switch (mode) {
                case OFF -> "关闭";
                case SYSTEM_PROPERTIES -> "使用系统参数";
                case ENVIRONMENT_VARIABLES -> "使用环境变量";
            };
        });

        modeSelector.valueProperty().setValue(SSOBridgeConfig.getMode());
        modeSelector.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && newVal != oldVal && !settingFromExternalEvent) {
                // 判断是否应保存到实例路径
                boolean overridden = !globalSetting && enableSpecificSettings != null
                        && enableSpecificSettings.get();
                LOG.debug("[SSO-Bridge] v15 模式切换: {} -> {}, globalSetting={}, enableSpecific={}",
                        oldVal, newVal, globalSetting, overridden);
                if (overridden) {
                    // 实例覆写模式 → 保存到实例路径
                    if (profile != null && versionId != null) {
                        java.nio.file.Path instPath = profile.getRepository()
                                .getVersionRoot(versionId)
                                .resolve(".hmcl/config/hibernet_sso_bridge.json");
                        SSOBridgeConfig.saveToPath(instPath, newVal);
                    } else {
                        SSOBridgeConfig.setMode(newVal, true);
                    }
                } else {
                    SSOBridgeConfig.setMode(newVal, true);
                }
            }
            settingFromExternalEvent = false;
        });

        ssoSettings.getContent().add(modeSelector);

        rootPane.getChildren().addAll(
                ComponentList.createComponentListTitle("桥接设置"),
                ssoSettings
        );

        LOG.info("[SSO-Bridge] v15 设置页面SSO桥接分类已添加");
    }

    /// 监听页面载入，刷新配置和选择器内容。
    @Inject(method = "loadVersion", at = @At("RETURN"), remap = false)
    private void onLoadVersion(Profile profile, String versionId, CallbackInfo ci) {
        this.profile = profile;
        this.versionId = versionId;
        LOG.debug("[SSO-Bridge] v15 loadVersion: versionId={}, globalSetting={}", versionId, globalSetting);

        if (modeSelector == null) return;

        // 判断当前是否为覆写模式
        boolean overridden = !globalSetting && enableSpecificSettings != null
                && enableSpecificSettings.get();

        // 加载对应配置
        if (overridden && profile != null && versionId != null) {
            java.nio.file.Path versionRoot = profile.getRepository().getVersionRoot(versionId);
            SSOBridgeConfig.loadForInstance(versionRoot);
        } else {
            SSOBridgeConfig.load();
        }

        Mode cfgMode = SSOBridgeConfig.getMode();
        LOG.debug("[SSO-Bridge] v15 loadVersion: 加载完成 mode={}, overridden={}", cfgMode, overridden);

        if (modeSelector.getValue() != cfgMode) {
            settingFromExternalEvent = true;
            modeSelector.setValue(cfgMode);
        }

        // 如果 settingFromExternalEvent 未被监听器消费（值相同），手动重置
        if (settingFromExternalEvent) {
            settingFromExternalEvent = false;
        }
    }

    @Unique
    private void onModeChanged(SSOBridgeEvent event) {
        LOG.debug("[SSO-Bridge] v15 收到配置变更: mode={}, isGlobal={}, isOverridden={}",
                event.mode(), event.isGlobal(), event.isOverridden());
        if (modeSelector != null && modeSelector.valueProperty().getValue() != event.mode()) {
            settingFromExternalEvent = true;
            modeSelector.valueProperty().setValue(event.mode());
        }
    }
}
