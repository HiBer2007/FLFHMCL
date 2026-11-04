package com.hibernet.flfmod.test;

import com.hibernet.flfmod.api.account.AccountType;
import com.hibernet.flfmod.api.registry.Identifier;
import org.jackhuang.hmcl.auth.AccountFactory;

/// 演示账户类型。
public final class DemoAccountType implements AccountType<DemoAccount> {

    public static final DemoAccountType INSTANCE = new DemoAccountType();

    private DemoAccountType() {
    }

    @Override
    public Identifier id() {
        return Identifier.of("flf-test", "demo");
    }

    @Override
    public String displayName() {
        return "FLF 演示账户";
    }

    @Override
    public AccountFactory<DemoAccount> factory() {
        return DemoAccountFactory.INSTANCE;
    }

    @Override
    public Class<DemoAccount> accountClass() {
        return DemoAccount.class;
    }
}
