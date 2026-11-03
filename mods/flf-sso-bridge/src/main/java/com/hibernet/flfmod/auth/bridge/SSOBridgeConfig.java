/*
 * HiBerNET SSO Bridge — HMCL → Minecraft SSO info pass-through mod
 * Copyright (C) 2026 HiBerNET
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.hibernet.flfmod.auth.bridge;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;

/// SSO 桥接配置管理。
///
/// 支持全局和实例隔离的配置持久化：
/// - 全局设置：存储于 .hmcl/config/hibernet_sso_bridge.json
/// - 实例设置：存储于 <实例根目录>/.hmcl/config/hibernet_sso_bridge.json
///
/// 启动游戏时优先读取实例设置，如果不存在则回退到全局设置。
public final class SSOBridgeConfig {
    private static final Logger LOG = LogManager.getLogger(SSOBridgeConfig.class);

    /// 传递方式枚举。
    public enum Mode {
        /// 关闭，不传递任何 SSO 信息到游戏
        OFF,
        /// 使用 JVM 系统参数（-DHiBerNET.SSO.*）
        SYSTEM_PROPERTIES,
        /// 使用环境变量 + -DHiBerNET.SSO.useenv=true 标记
        ENVIRONMENT_VARIABLES
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type MAP_TYPE = new TypeToken<Map<String, String>>() {}.getType();

    // 当前活动的配置模式（始终指向最近加载的文件）
    private static Mode currentMode = Mode.OFF;
    // 当前配置的来源路径（用于保存时写回同一文件）
    private static Path activeConfigPath = null;

    private SSOBridgeConfig() {}

    /// 全局配置路径：.hmcl/config/hibernet_sso_bridge.json
    public static Path getGlobalConfigPath() {
        return Paths.get("").toAbsolutePath().normalize()
                .resolve(".hmcl/config/hibernet_sso_bridge.json");
    }

    /// 实例配置路径：<versionRoot>/.hmcl/config/hibernet_sso_bridge.json
    public static Path getInstanceConfigPath(Path versionRoot) {
        return versionRoot.resolve(".hmcl/config/hibernet_sso_bridge.json");
    }

    /// 获取 SSO 账户信息的路径。
    public static Path getSSOAccountPath() {
        return Paths.get("").toAbsolutePath().normalize()
                .resolve(".hmcl/config/hibernet_account.json");
    }

    /// 加载全局配置。
    public static void load() {
        loadConfig(getGlobalConfigPath());
    }

    /// 加载指定路径的配置。
    private static void loadConfig(Path configPath) {
        activeConfigPath = configPath;
        if (!Files.exists(configPath)) {
            currentMode = Mode.OFF;
            return;
        }
        try {
            String json = Files.readString(configPath, StandardCharsets.UTF_8);
            Map<String, String> data = GSON.fromJson(json, MAP_TYPE);
            if (data != null && data.containsKey("mode")) {
                currentMode = Mode.valueOf(data.get("mode"));
            }
        } catch (Exception e) {
            LOG.warn("[SSO-Bridge] 加载配置失败 ({}): {}", configPath, e.getMessage());
            currentMode = Mode.OFF;
        }
    }

    /// 加载实例配置（优先），不存在则回退到全局配置。
    /// @param versionRoot 实例根目录，null 或空时使用全局配置
    public static void loadForInstance(Path versionRoot) {
        if (versionRoot != null) {
            Path instancePath = getInstanceConfigPath(versionRoot);
            if (Files.exists(instancePath)) {
                loadConfig(instancePath);
                return;
            }
        }
        load();
    }

    /// 保存配置到当前活动的配置路径。
    public static void save() {
        if (activeConfigPath == null) {
            activeConfigPath = getGlobalConfigPath();
        }
        try {
            Files.createDirectories(activeConfigPath.getParent());
            Map<String, String> data = new LinkedHashMap<>();
            data.put("mode", currentMode.name());
            Files.writeString(activeConfigPath, GSON.toJson(data), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOG.warn("[SSO-Bridge] 保存配置失败 ({}): {}", activeConfigPath, e.toString());
        }
    }

    /// 获取当前传递模式。
    public static Mode getMode() {
        return currentMode;
    }

    /// 设置当前传递模式并保存到当前活动的配置文件。
    public static void setMode(Mode mode) {
        currentMode = mode;
        save();
        boolean isOverridden = activeConfigPath != null && !activeConfigPath.equals(getGlobalConfigPath());
        LOG.debug("[SSO-Bridge] 模式已设置为: {}, isGlobal=true, isOverridden={}", mode, isOverridden);
        SSOBridgeEvent.fireModeChanged(mode, true, isOverridden);
    }

    /// 设置当前传递模式，isGlobal 控制事件标记（保存路径由 saveToPath 决定）。
    /// 覆写/继承切换由调用方在事件处理中处理，此处仅负责保存和通知。
    public static void setMode(Mode mode, boolean isGlobal) {
        currentMode = mode;
        save();
        boolean isOverridden = activeConfigPath != null && !activeConfigPath.equals(getGlobalConfigPath());
        LOG.debug("[SSO-Bridge] 模式已设置为: {}, isGlobal={}, isOverridden={}", mode, isGlobal, isOverridden);
        SSOBridgeEvent.fireModeChanged(mode, isGlobal, isOverridden);
    }

    /// 保存到指定路径并更新活动配置。
    public static void saveToPath(Path configPath, Mode mode) {
        activeConfigPath = configPath;
        currentMode = mode;
        save();
        boolean isOverridden = !configPath.equals(getGlobalConfigPath());
        LOG.debug("[SSO-Bridge] 模式保存到实例: {}, isOverridden=true", mode);
        SSOBridgeEvent.fireModeChanged(mode, false, isOverridden);
    }

    /// 获取启动时应使用的模式。
/// 优先读取实例配置（根据 versionRoot），不存在则回退到全局。
    public static Mode getLaunchMode(Path versionRoot) {
        if (versionRoot != null) {
            Path instancePath = getInstanceConfigPath(versionRoot);
            if (Files.exists(instancePath)) {
                try {
                    String json = Files.readString(instancePath, StandardCharsets.UTF_8);
                    Map<String, String> data = GSON.fromJson(json, MAP_TYPE);
                    if (data != null && data.containsKey("mode")) {
                        return Mode.valueOf(data.get("mode"));
                    }
                } catch (Exception e) {
                    LOG.warn("[SSO-Bridge] 读取实例配置失败: {}", e.getMessage());
                }
            }
        }
        // 回退到全局
        try {
            Path globalPath = getGlobalConfigPath();
            if (Files.exists(globalPath)) {
                String json = Files.readString(globalPath, StandardCharsets.UTF_8);
                Map<String, String> data = GSON.fromJson(json, MAP_TYPE);
                if (data != null && data.containsKey("mode")) {
                    return Mode.valueOf(data.get("mode"));
                }
            }
        } catch (Exception e) {
            LOG.warn("[SSO-Bridge] 读取全局配置失败: {}", e.getMessage());
        }
        return Mode.OFF;
    }

    /// 从 SSO mod 的账户文件读取 SSO 信息。
    public static Map<String, String> loadSSOInfo() {
        Path ssoPath = getSSOAccountPath();
        if (!Files.exists(ssoPath)) {
            return null;
        }
        try {
            String json = Files.readString(ssoPath, StandardCharsets.UTF_8);
            Map<String, String> data = GSON.fromJson(json, MAP_TYPE);
            if (data == null || !data.containsKey("username") || data.get("username") == null) {
                return null;
            }
            return data;
        } catch (Exception e) {
            LOG.warn("[SSO-Bridge] 读取SSO账户信息失败: {}", e.getMessage());
            return null;
        }
    }

    /// 检查 SSO 账户信息是否存在。
    public static boolean hasSSOInfo() {
        return loadSSOInfo() != null;
    }
}
