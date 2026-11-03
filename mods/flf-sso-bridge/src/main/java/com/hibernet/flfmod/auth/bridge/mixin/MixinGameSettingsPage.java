/*
 * HiBerNET SSO Bridge — HMCL → Minecraft SSO info pass-through mod
 * Copyright (C) 2026 HiBerNET
 */
package com.hibernet.flfmod.auth.bridge.mixin;

import com.hibernet.flfmod.auth.bridge.SSOBridgeConfig;
import com.hibernet.flfmod.auth.bridge.SSOBridgeConfig.Mode;
import com.hibernet.flfmod.auth.bridge.SSOBridgeEvent;
import com.jfoenix.controls.JFXButton;
import javafx.css.PseudoClass;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jackhuang.hmcl.ui.FXUtils;
import org.jackhuang.hmcl.ui.SVG;
import org.jackhuang.hmcl.game.HMCLGameRepository;
import org.jackhuang.hmcl.ui.construct.ComponentList;
import org.jackhuang.hmcl.ui.construct.ComponentSublist;
import org.jackhuang.hmcl.ui.construct.LineSelectButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Mixin 注入 GameSettingsPage，添加 SSO 桥接分类 + 原生继承按钮。
///
/// 实现方式完全参考 HMCL 源码中 graphicsSettings / javaSublist 的模式：
/// - ComponentSublist 包裹 LineSelectButton
/// - 继承按钮放在 sublist.setTitleRight() 位置
/// - 按钮点击触发全局/实例配置切换
@Mixin(targets = "org.jackhuang.hmcl.ui.game.GameSettingsPage", remap = false)
public abstract class MixinGameSettingsPage {

    @Unique
    private static final Logger LOG = LogManager.getLogger("hibernet-sso-bridge");

    @Shadow(remap = false)
    private javafx.scene.layout.VBox rootPane;

    @Shadow(remap = false)
    private boolean isPresetSetting;

    @Shadow(remap = false)
    private @org.jetbrains.annotations.Nullable HMCLGameRepository repository;

    @Shadow(remap = false)
    private @org.jetbrains.annotations.Nullable String instanceId;

    @Unique
    private LineSelectButton<Mode> modeSelector;

    @Unique
    private ComponentSublist ssoSublist;

    @Unique
    private JFXButton inheritButton;

    @Unique
    private boolean isOverridden = false;

    @Unique
    private boolean globalSetting = true;

    @Unique
    private boolean settingFromExternalEvent = false;

    @Inject(method = "<init>(Ljava/lang/Class;)V", at = @At("RETURN"), remap = false)
    private void onInit(CallbackInfo ci) {
        try {
            globalSetting = isPresetSetting;
            addSSOBridgeSection();
            SSOBridgeEvent.onModeChanged(this::onModeChanged);
        } catch (Exception e) {
            LOG.warn("[SSO-Bridge] 添加设置项失败: {}", e.getMessage());
        }
    }

    @Unique
    private void addSSOBridgeSection() {
        SSOBridgeConfig.load();
        Mode initialMode = SSOBridgeConfig.getMode();
        LOG.debug("[SSO-Bridge] 设置页面初始化: 当前模式={}, isPresetSetting={}", initialMode, isPresetSetting);

        // 创建下拉选择器
        modeSelector = new LineSelectButton<Mode>();
        modeSelector.setItems(Mode.values());
        modeSelector.setNullSafeConverter(mode -> {
            if (mode == null) return "关闭";
            return switch (mode) {
                case OFF -> "关闭";
                case SYSTEM_PROPERTIES -> "使用系统参数";
                case ENVIRONMENT_VARIABLES -> "使用环境变量";
            };
        });
        modeSelector.valueProperty().setValue(initialMode);

        // 值变更 → 保存（带重入保护 + 覆写感知）
        modeSelector.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && newVal != oldVal && !settingFromExternalEvent) {
                // 在实例页面且已覆写 → 保存到实例；否则保存到全局
                if (!isPresetSetting && isOverridden) {
                    LOG.debug("[SSO-Bridge] 用户选择器切换(实例覆写): {} -> {}", oldVal, newVal);
                    SSOBridgeConfig.setMode(newVal, false);
                } else {
                    LOG.debug("[SSO-Bridge] 用户选择器切换: {} -> {}, isGlobal={}", oldVal, newVal, globalSetting);
                    SSOBridgeConfig.setMode(newVal, true);
                }
            }
            settingFromExternalEvent = false;
        });

        if (!isPresetSetting) {
            inheritButton = createInheritanceButton();
            try {
                modeSelector.getClass().getMethod("setTitleTrailing", javafx.scene.Node.class)
                        .invoke(modeSelector, inheritButton);
            } catch (Exception ex) {
                LOG.warn("[SSO-Bridge] setTitleTrailing 不可用: {}", ex.getMessage());
            }
        }
        modeSelector.setSubtitle("选择如何将 SSO 信息传递到游戏");
        modeSelector.setTitle("SSO 传递模式");

        var ssoSettings = new ComponentList();
        ssoSettings.getContent().add(modeSelector);

        rootPane.getChildren().addAll(
                ComponentList.createComponentListTitle("桥接设置"),
                ssoSettings
        );
        LOG.info("[SSO-Bridge] 设置页面SSO桥接分类已添加");
    }

    /// 监听页面载入，刷新配置和选择器内容。
    @Inject(method = "loadInstance", at = @At("RETURN"), remap = false)
    private void onLoadInstance(HMCLGameRepository repository, @org.jetbrains.annotations.Nullable String instanceId, CallbackInfo ci) {
        LOG.debug("[SSO-Bridge] loadVersion: instanceId={}, isPresetSetting={}", instanceId, isPresetSetting);
        if (modeSelector == null) return;
        // 加载该实例或全局的配置
        if (instanceId != null && repository != null && !isPresetSetting) {
            java.nio.file.Path versionRoot = repository.getVersionRoot(instanceId);
            SSOBridgeConfig.loadForInstance(versionRoot);
        } else {
            SSOBridgeConfig.load();
        }
        Mode cfgMode = SSOBridgeConfig.getMode();
        LOG.debug("[SSO-Bridge] loadVersion: 加载配置完成, mode={}, activeConfigPath={}",
                cfgMode, SSOBridgeConfig.getGlobalConfigPath());
        // 更新选择器
        if (modeSelector.getValue() != cfgMode) {
            settingFromExternalEvent = true;
            modeSelector.setValue(cfgMode);
        }
        // 更新继承按钮状态：检测实例配置是否存在
        if (instanceId != null && repository != null && !isPresetSetting) {
            java.nio.file.Path instPath = repository.getVersionRoot(instanceId)
                    .resolve(".hmcl/config/hibernet_sso_bridge.json");
            boolean exists = java.nio.file.Files.exists(instPath);
            isOverridden = exists;
            if (inheritButton != null) {
                refreshInheritanceButton(inheritButton, !exists);
            }
        }
    }

    /// 创建继承/覆写切换按钮，完全参考 HMCL 的 createInheritanceButton。
    @Unique
    private JFXButton createInheritanceButton() {
        var button = new JFXButton();
        button.getStyleClass().add("toggle-icon-tiny");
        button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        Tooltip tooltip = new Tooltip("继承全局设置");
        FXUtils.installFastTooltip(button, tooltip);
        button.getProperties().put("inherit_button_tooltip", tooltip);

        // 初始状态：继承（inherited=true）
        isOverridden = false;
        refreshInheritanceButton(button, true);

        // 点击切换逻辑 — 匹配 HMCL 的 inheritButton 行为
        button.addEventFilter(MouseEvent.MOUSE_CLICKED, e -> {
            isOverridden = !isOverridden;
            LOG.debug("[SSO-Bridge] 继承按钮切换: isOverridden={}", isOverridden);

            if (isOverridden) {
                // 覆写：保存到实例配置路径
                Mode currentMode = modeSelector.getValue();
                // 获取实例根目录
                java.nio.file.Path instanceCfg;
                if (instanceId != null && repository != null) {
                    instanceCfg = repository.getVersionRoot(instanceId)
                            .resolve(".hmcl/config/hibernet_sso_bridge.json");
                } else {
                    instanceCfg = SSOBridgeConfig.getGlobalConfigPath();
                }
                SSOBridgeConfig.saveToPath(instanceCfg, currentMode);
                refreshInheritanceButton(button, false);
                tooltip.setText("已覆写（使用实例设置）");
            } else {
                // 继承：放弃实例值，加载全局配置
                SSOBridgeConfig.load();
                Mode globalMode = SSOBridgeConfig.getMode();
                // 用重入保护，防止选择器监听器回写 setMode
                settingFromExternalEvent = true;
                modeSelector.setValue(globalMode);
                // 如果值相同 setValue 不会触发监听器，需手动重置标记
                if (settingFromExternalEvent) {
                    settingFromExternalEvent = false;
                }
                refreshInheritanceButton(button, true);
                tooltip.setText("继承全局设置");
            }
            e.consume();
        });
        return button;
    }

    /// 更新继承按钮图标和伪类，匹配 HMCL 的 updateInheritanceButton。
    @Unique
    private static void refreshInheritanceButton(JFXButton button, boolean inherited) {
        button.setGraphic((inherited ? SVG.PUBLIC : SVG.TUNE).createIcon(12));
        button.pseudoClassStateChanged(PseudoClass.getPseudoClass("overridden"), !inherited);

        Object tooltipObj = button.getProperties().get("inherit_button_tooltip");
        if (tooltipObj instanceof Tooltip tip) {
            tip.setText(inherited ? "继承全局设置" : "已覆写（使用实例设置）");
        }
    }

    /// 配置变更事件响应。
    /// 外部代码修改配置时更新 UI，并打印 isGlobal / isOverridden 信息。
    @Unique
    private void onModeChanged(SSOBridgeEvent event) {
        LOG.debug("[SSO-Bridge] 收到配置变更: mode={}, isGlobal={}, isOverridden={}",
                event.mode(), event.isGlobal(), event.isOverridden());
        if (modeSelector != null && modeSelector.getValue() != event.mode()) {
            // 设置重入保护：阻止值监听器将该事件再次写回 setMode
            settingFromExternalEvent = true;
            modeSelector.setValue(event.mode());
            LOG.debug("[SSO-Bridge] UI选择器已同步为: {}", event.mode());
        }
    }
}
