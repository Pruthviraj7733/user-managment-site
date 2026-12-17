package com.nexora.util;

import at.favre.lib.crypto.bcrypt.BCrypt;
import java.nio.charset.StandardCharsets;

public final class PasswordUtil {
    private PasswordUtil() {}
    public static String hashPassword(String password) {
        if(password==null || password.isBlank() || password.getBytes(StandardCharsets.UTF_8).length>72) throw new IllegalArgumentException("Password must contain 1 to 72 UTF-8 bytes");
        return BCrypt.withDefaults().hashToString(12,password.toCharArray());
    }
    public static boolean verifyPassword(String password,String hash) {
        if(password==null || hash==null || hash.isBlank() || password.getBytes(StandardCharsets.UTF_8).length>72) return false;
        return BCrypt.verifyer().verify(password.toCharArray(),hash).verified;
    }
}
