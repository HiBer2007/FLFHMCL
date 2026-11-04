package com.hibernet.flfmod.test;

import com.google.gson.JsonObject;
import org.jackhuang.hmcl.auth.Account;
import org.jackhuang.hmcl.auth.AccountID;
import org.jackhuang.hmcl.auth.AuthInfo;
import org.jackhuang.hmcl.auth.AuthenticationException;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/// 演示账户：只用于验证账户类型注册管线，不支持真正登录。
public final class DemoAccount extends Account {

    private static final String DEFAULT_NAME = "FLF-Demo";

    private final String username;

    public DemoAccount(AccountID accountID, String username) {
        super(accountID);
        this.username = username == null || username.isEmpty() ? DEFAULT_NAME : username;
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
        return UUID.nameUUIDFromBytes(("flf-demo:" + username).getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public AuthInfo logIn() throws AuthenticationException {
        throw new AuthenticationException("演示账户不支持登录（仅用于验证账户类型注册）");
    }

    @Override
    public AuthInfo playOffline() throws AuthenticationException {
        throw new AuthenticationException("演示账户不支持启动游戏");
    }

    @Override
    public void writePrivateData(JsonObject privateData) {
        super.writePrivateData(privateData);
        privateData.addProperty("username", username);
    }
}
