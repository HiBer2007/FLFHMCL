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
import com.jfoenix.controls.JFXButton;
import com.jfoenix.controls.JFXPopup;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.layout.VBox;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jackhuang.hmcl.ui.construct.AdvancedListBox;
import org.jackhuang.hmcl.ui.construct.AdvancedListItem;
import org.jackhuang.hmcl.ui.main.RootPage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Mixin 将 SSO 桥接设置添加到 HMCL 侧边栏。
///
/// 在现有的 HiBerNET 区域下方添加一个"SSO 桥接"设置项，
/// 包含关闭/系统参数/环境变量三个选项的切换菜单。
@Mixin(targets = "org.jackhuang.hmcl.ui.main.RootPage$Skin", remap = false)
public abstract class MixinRootPage {

    @Unique
    private static final Logger LOG = LogManager.getLogger("hibernet-sso-bridge");

    /// 在 Skin 构造函数返回后添加 SSO 桥接设置到侧边栏。
    @Inject(method = "<init>", at = @At("RETURN"), remap = false, require = 0)
    private void afterSkinInit(RootPage rootPage, CallbackInfo ci) {
        try {
            addSSOBridgeSettings(rootPage);
        } catch (Exception e) {
            LOG.warn("[SSO-Bridge] 添加侧边栏设置失败: {}", e.getMessage());
        }
    }

    @Unique
    private void addSSOBridgeSettings(RootPage rootPage) {
        var left = rootPage.getLeft();
        if (left == null) return;

        AdvancedListBox sidebar = null;
        for (var child : left.getChildrenUnmodifiable()) {
            if (child instanceof AdvancedListBox) {
                sidebar = (AdvancedListBox) child;
                break;
            }
        }
        if (sidebar == null) return;

        sidebar.startCategory("SSO 桥接");

        var ssoItem = new AdvancedListItem();
        ssoItem.setTitle("SSO 传递模式");
        ssoItem.setSubtitle(getModeDisplayText(SSOBridgeConfig.getMode()));

        // 右键弹出模式选择菜单
        ssoItem.setOnAction(e -> showModePopup(ssoItem));

        sidebar.add(ssoItem);
        LOG.info("[SSO-Bridge] 侧边栏SSO桥接设置已添加");
    }

    @Unique
    private void showModePopup(AdvancedListItem item) {
        var popup = new JFXPopup();
        var content = new VBox();
        content.setSpacing(4);
        content.setPadding(new Insets(8));
        content.setStyle("-fx-background-color: white; -fx-background-radius: 8;");

        var offBtn = new JFXButton("关闭");
        offBtn.setPrefWidth(160);
        offBtn.setStyle(SSOBridgeConfig.getMode() == Mode.OFF ? "-fx-font-weight: bold;" : "");
        offBtn.setOnAction(e -> {
            SSOBridgeConfig.setMode(Mode.OFF);
            item.setSubtitle(getModeDisplayText(Mode.OFF));
            popup.hide();
        });

        var sysPropBtn = new JFXButton("使用系统参数");
        sysPropBtn.setPrefWidth(160);
        sysPropBtn.setStyle(SSOBridgeConfig.getMode() == Mode.SYSTEM_PROPERTIES ? "-fx-font-weight: bold;" : "");
        sysPropBtn.setOnAction(e -> {
            SSOBridgeConfig.setMode(Mode.SYSTEM_PROPERTIES);
            item.setSubtitle(getModeDisplayText(Mode.SYSTEM_PROPERTIES));
            popup.hide();
        });

        var envBtn = new JFXButton("使用环境变量");
        envBtn.setPrefWidth(160);
        envBtn.setStyle(SSOBridgeConfig.getMode() == Mode.ENVIRONMENT_VARIABLES ? "-fx-font-weight: bold;" : "");
        envBtn.setOnAction(e -> {
            SSOBridgeConfig.setMode(Mode.ENVIRONMENT_VARIABLES);
            item.setSubtitle(getModeDisplayText(Mode.ENVIRONMENT_VARIABLES));
            popup.hide();
        });

        content.getChildren().addAll(offBtn, sysPropBtn, envBtn);
        popup.setPopupContent(content);
        popup.show(item, JFXPopup.PopupVPosition.TOP, JFXPopup.PopupHPosition.LEFT,
                item.getWidth(), 0);
    }

    @Unique
    private static String getModeDisplayText(Mode mode) {
        return switch (mode) {
            case OFF -> "关闭";
            case SYSTEM_PROPERTIES -> "系统参数";
            case ENVIRONMENT_VARIABLES -> "环境变量";
        };
    }
}
