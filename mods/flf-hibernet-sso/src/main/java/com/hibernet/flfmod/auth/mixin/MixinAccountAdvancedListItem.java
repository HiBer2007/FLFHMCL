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
import com.hibernet.flfmod.auth.HiBerNETConstants;
import javafx.beans.value.ObservableValue;
import org.jackhuang.hmcl.auth.Account;
import org.jackhuang.hmcl.ui.account.AccountAdvancedListItem;
import org.jackhuang.hmcl.ui.construct.AdvancedListItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static javafx.beans.binding.Bindings.createStringBinding;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import static org.jackhuang.hmcl.util.i18n.I18n.i18n;

/// Mixin that extends AccountAdvancedListItem to properly handle
/// HiBerNET SSO accounts (no avatar available, custom subtitle).
///
/// Since AccountAdvancedListItem uses instanceof checks for account type
/// (OfflineAccount, AuthlibInjectorAccount, MicrosoftAccount), our
/// HiBerNETAccount would fall through and cause an exception in
/// Accounts.getAccountFactory(). This mixin intercepts the subtitle
/// binding creation to handle HiBerNET accounts.
@Mixin(value = AccountAdvancedListItem.class, remap = false)
public abstract class MixinAccountAdvancedListItem extends AdvancedListItem {

    /// Injected to replace the account subtitle binding for HiBerNET accounts.
    ///
    /// The original code in AccountAdvancedListItem creates the subtitle as:
    /// - For AuthlibInjectorAccount: shows the server name
    /// - For all others: shows the localized login type name
    ///
    /// For HiBerNET accounts, we show "HiBerNET SSO" as the subtitle.
    @Inject(method = "accountSubtitle", at = @At("HEAD"), remap = false, cancellable = true, require = 1)
    private static void handleHiBerNETAccountSubtitle(Account account, CallbackInfoReturnable<ObservableValue<String>> cir) {
        if (account instanceof HiBerNETAccount) {
            LOG.info("[HiBerNET-SSO-DEBUG] handleHiBerNETAccountSubtitle: 设置副标题=" + HiBerNETConstants.DISPLAY_NAME);
            cir.setReturnValue(createStringBinding(() -> HiBerNETConstants.DISPLAY_NAME));
        }
    }

    @Unique
    private static final Logger LOG = LogManager.getLogger(MixinAccountAdvancedListItem.class);
}
