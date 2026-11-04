package com.hibernet.flfmod.test2;

import com.hibernet.flfmod.api.account.AccountType;
import com.hibernet.flfmod.api.registry.Identifier;
import org.jackhuang.hmcl.auth.AccountFactory;

/// 第二个演示账户类型。
public final class SecondAccountType implements AccountType<SecondAccount> {

    public static final SecondAccountType INSTANCE = new SecondAccountType();

    private SecondAccountType() {
    }

    @Override
    public Identifier id() {
        return Identifier.of("flf-test-two", "demo-two");
    }

    @Override
    public String displayName() {
        return "FLF 演示账户二";
    }

    @Override
    public AccountFactory<SecondAccount> factory() {
        return SecondAccountFactory.INSTANCE;
    }

    @Override
    public Class<SecondAccount> accountClass() {
        return SecondAccount.class;
    }
}
