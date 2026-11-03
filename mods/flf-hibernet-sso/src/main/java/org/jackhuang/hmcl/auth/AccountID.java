package org.jackhuang.hmcl.auth;

import java.util.Objects;
import java.util.UUID;

/// Shim for HMCL 3.16+ AccountID. In 3.15.2 this class doesn't exist.
public final class AccountID {
    private final UUID uuid;

    public AccountID(UUID uuid) {
        this.uuid = Objects.requireNonNull(uuid);
    }

    public static AccountID generate() {
        return new AccountID(UUID.randomUUID());
    }

    public static AccountID parse(String value) {
        return new AccountID(UUID.fromString(value));
    }

    public UUID getUUID() {
        return uuid;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AccountID that)) return false;
        return uuid.equals(that.uuid);
    }

    @Override
    public int hashCode() {
        return uuid.hashCode();
    }

    @Override
    public String toString() {
        return "account:" + uuid;
    }
}
