package com.hibernet.flfmod.test2;

import com.google.gson.JsonObject;
import org.jackhuang.hmcl.auth.Account;
import org.jackhuang.hmcl.auth.AccountFactory;
import org.jackhuang.hmcl.auth.AccountID;
import org.jackhuang.hmcl.auth.CharacterSelector;

/// 第二个演示账户工厂。
public final class SecondAccountFactory extends AccountFactory<SecondAccount> {

    public static final SecondAccountFactory INSTANCE = new SecondAccountFactory();

    private SecondAccountFactory() {
    }

    @Override
    public AccountLoginType getLoginType() {
        return AccountLoginType.USERNAME;
    }

    @Override
    public SecondAccount create(CharacterSelector selector, String username, String password,
                                ProgressCallback progressCallback, Object additionalData) {
        return new SecondAccount(AccountID.generate(), username);
    }

    @Override
    public SecondAccount fromStorage(JsonObject metadata, JsonObject privateData) {
        String username = privateData != null && privateData.has("username")
                ? privateData.get("username").getAsString()
                : null;
        return new SecondAccount(Account.readAccountID(metadata), username);
    }
}
