package com.luxeretail.user.common;

import java.time.Instant;
import java.util.UUID;

public final class IdGenerator {

    private IdGenerator() {
    }

    public static String nextId(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().replace("-", "");
    }

    public static String nowIso() {
        return Instant.now().toString();
    }
}
