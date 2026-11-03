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
package com.hibernet.flfmod.auth;

import net.fabricmc.api.ModInitializer;
import org.jetbrains.annotations.NotNullByDefault;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/// Main entry point for the HiBerNET SSO mod.
///
/// This initializer is called by Fabric Loader during mod loading.
/// It registers the account factory and UI extensions via Mixins.
@NotNullByDefault
public final class HiBerNETSSOModInitializer implements ModInitializer {

    public static final Logger LOG = LogManager.getLogger("hibernet-sso");

    @Override
    public void onInitialize() {
        LOG.info("[HiBerNET-SSO-DEBUG] HiBerNET SSO mod 初始化中...");
        LOG.info("[HiBerNET-SSO-DEBUG] HiBerNET SSO mod 初始化完成");
    }
}
