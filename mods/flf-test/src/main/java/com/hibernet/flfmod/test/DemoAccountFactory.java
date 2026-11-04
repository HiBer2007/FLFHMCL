package com.hibernet.flfmod.test;

import com.google.gson.JsonObject;
import org.jackhuang.hmcl.auth.Account;
import org.jackhuang.hmcl.auth.AccountFactory;
import org.jackhuang.hmcl.auth.AccountID;
import org.jackhuang.hmcl.auth.CharacterSelector;

/// 演示账户工厂。
public final class DemoAccountFactory extends AccountFactory<DemoAccount> {

    public static final DemoAccountFactory INSTANCE = new DemoAccountFactory();

    private DemoAccountFactory() {
    }

    @Override
    public AccountLoginType getLoginType() {
        return AccountLoginType.USERNAME;
    }

    @Override
    public DemoAccount create(CharacterSelector selector, String username, String password,
                              ProgressCallback progressCallback, Object additionalData) {
        return new DemoAccount(AccountID.generate(), username);
    }

    @Override
    public DemoAccount fromStorage(JsonObject metadata, JsonObject privateData) {
        String username = privateData != null && privateData.has("username")
                ? privateData.get("username").getAsString()
                : null;
        return new DemoAccount(Account.readAccountID(metadata), username);
    }
}
