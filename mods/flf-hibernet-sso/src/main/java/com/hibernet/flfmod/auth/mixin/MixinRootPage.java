/*
 * HiBerNET SSO - HMCL OIDC Authentication Mod
 * Copyright (C) 2026 HiBerNET
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.hibernet.flfmod.auth.mixin;

import com.hibernet.flfmod.auth.HiBerNETAccount;
import com.hibernet.flfmod.auth.HiBerNETAccountPane;
import com.hibernet.flfmod.auth.HiBerNETConstants;
import com.hibernet.flfmod.auth.HiBerNETLoginEvent;
import com.hibernet.flfmod.auth.HiBerNETLoginPane;
import com.jfoenix.controls.JFXPopup;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.StringBinding;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.layout.VBox;
import org.jackhuang.hmcl.ui.Controllers;
import org.jackhuang.hmcl.ui.FXUtils;
import org.jackhuang.hmcl.ui.SVG;
import org.jackhuang.hmcl.ui.construct.AdvancedListBox;
import org.jackhuang.hmcl.ui.construct.AdvancedListItem;
import org.jackhuang.hmcl.ui.construct.ClassTitle;
import org.jackhuang.hmcl.ui.main.RootPage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/// Mixin that adds a HiBerNET SSO section to the left sidebar
/// with its own category heading and login button.
@Mixin(targets = "org.jackhuang.hmcl.ui.main.RootPage$Skin", remap = false)
public abstract class MixinRootPage {

    private static final Logger LOG = LogManager.getLogger(MixinRootPage.class);

    static {
        LOG.info("[HiBerNET-SSO-DEBUG] MixinRootPage 类加载");
    }

    /// Inject after Skin constructor returns, add HiBerNET section to sidebar.
    @Inject(method = "<init>", at = @At("RETURN"), remap = false, require = 1)
    private void afterSkinInit(RootPage rootPage, CallbackInfo ci) {
        try {
            addHiBerNETSection(rootPage);
        } catch (Exception e) {
            LOG.error("[HiBerNET-SSO-DEBUG] 添加侧边栏SSO区域失败: " + e.getMessage(), e);
        }
    }

    @Unique
    private void addHiBerNETSection(RootPage rootPage) {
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

        sidebar.startCategory("HiBerNET");

        var ssoItem = new HiBerNETAccountListItem();

        // 注册登录事件 → 自动刷新副标题
        HiBerNETLoginEvent.onLogin(username -> {
            Platform.runLater(() -> {
                LOG.info("[HiBerNET-SSO-DEBUG] 登录事件触发, 刷新侧边栏: " + username);
                refreshItemAction(ssoItem, username);
                ssoItem.subtitleProperty().set(username);
            });
        });

        // 初始设置点击行为
        refreshItemAction(ssoItem, HiBerNETLoginPane.loadStoredUsername());

        sidebar.add(ssoItem);

        // 右键菜单：登录/登出
        FXUtils.onSecondaryButtonClicked(ssoItem, () -> {
            var popup = new JFXPopup();
            var popupContent = new VBox();
            popupContent.setSpacing(4);
            popupContent.setPadding(new Insets(8));

            String currentUser = HiBerNETLoginPane.loadStoredUsername();
            boolean loggedIn = currentUser != null;

            if (!loggedIn) {
                var loginItem = new AdvancedListItem();
                loginItem.setTitle("登录 HiBerNET");
                loginItem.setLeftIcon(SVG.ADD_CIRCLE);
                loginItem.setOnAction(e -> {
                    popup.hide();
                    Platform.runLater(() -> {
                        Controllers.dialog(new HiBerNETLoginPane());
                        // 右键登录后的手动刷新后备
                        String name = HiBerNETLoginPane.loadStoredUsername();
                        if (name != null) {
                            refreshItemAction(ssoItem, name);
                            ssoItem.subtitleProperty().set(name);
                        }
                    });
                });
                popupContent.getChildren().add(loginItem);
            } else {
                var refreshItem = new AdvancedListItem();
                refreshItem.setTitle("刷新密钥");
                refreshItem.setLeftIcon(SVG.REFRESH);
                refreshItem.setOnAction(e -> {
                    popup.hide();
                    // TODO: refresh token logic
                });
                popupContent.getChildren().add(refreshItem);

                var userItem = new AdvancedListItem();
                userItem.setTitle("当前用户: " + currentUser);
                userItem.setLeftIcon(SVG.PUBLIC);
                popupContent.getChildren().add(userItem);

                var logoutItem = new AdvancedListItem();
                logoutItem.setTitle("退出登录");
                logoutItem.setLeftIcon(SVG.CLOSE);
                logoutItem.setOnAction(e -> {
                    popup.hide();
                    try {
                        java.nio.file.Path p = java.nio.file.Paths.get("").toAbsolutePath()
                                .resolve(".hmcl/config/hibernet_account.json");
                        java.nio.file.Files.deleteIfExists(p);
                    } catch (Exception ex) { /* ignore */ }
                    refreshItemAction(ssoItem, null);
                    ssoItem.subtitleProperty().set("点击登录");
                });
                popupContent.getChildren().add(logoutItem);
            }

            popup.setPopupContent(popupContent);
            popup.show(ssoItem, JFXPopup.PopupVPosition.TOP, JFXPopup.PopupHPosition.LEFT,
                    ssoItem.getWidth(), 0);
        });

        LOG.info("[HiBerNET-SSO-DEBUG] 侧边栏SSO区域已添加");
    }

    @Unique
    private static void refreshItemAction(AdvancedListItem item, String username) {
        if (username != null) {
            item.setOnAction(e -> {
                Platform.runLater(() -> HiBerNETAccountPane.show());
            });
        } else {
            item.setOnAction(e -> {
                Platform.runLater(() -> Controllers.dialog(new HiBerNETLoginPane()));
            });
        }
    }

    @Unique
    private static final class HiBerNETAccountListItem extends AdvancedListItem {
        private HiBerNETAccountListItem() {
            setLeftIcon(SVG.PUBLIC);
            setTitle(HiBerNETConstants.DISPLAY_NAME);

            // 启动/登录完成后刷新显示
            refreshSubtitle();
        }

        @Unique
        private void refreshSubtitle() {
            String name = HiBerNETLoginPane.loadStoredUsername();
            subtitleProperty().set(name != null ? name : "点击登录");
        }
    }
}
