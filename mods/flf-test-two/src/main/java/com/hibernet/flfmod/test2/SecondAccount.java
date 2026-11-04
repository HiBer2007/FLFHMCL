package com.hibernet.flfmod.test2;

import com.google.gson.JsonObject;
import org.jackhuang.hmcl.auth.Account;
import org.jackhuang.hmcl.auth.AccountID;
import org.jackhuang.hmcl.auth.AuthInfo;
import org.jackhuang.hmcl.auth.AuthenticationException;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/// 第二个演示账户类型。
public final class SecondAccount extends Account {

    private final String username;

    public SecondAccount(AccountID accountID, String username) {
        super(accountID);
        this.username = username == null || username.isEmpty() ? "FLF-Demo2" : username;
    }

    public String getUsername() {
        return username;
    }

    @Override
    public String getProfileName() {
        return username;
    }

    @Override
    public UUID getProfileID() {
        return UUID.nameUUIDFromBytes(("flf-demo-two:" + username).getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public AuthInfo logIn() throws AuthenticationException {
        throw new AuthenticationException("第二个演示账户不支持登录");
    }

    @Override
    public AuthInfo playOffline() throws AuthenticationException {
        throw new AuthenticationException("第二个演示账户不支持启动游戏");
    }

    @Override
    public void writePrivateData(JsonObject privateData) {
        super.writePrivateData(privateData);
        privateData.addProperty("username", username);
    }
}
