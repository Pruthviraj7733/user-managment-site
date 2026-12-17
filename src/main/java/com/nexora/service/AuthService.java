package com.nexora.service;

import com.nexora.config.DatabaseConnection;
import com.nexora.dao.UserDAO;
import com.nexora.dao.Sql;
import com.nexora.model.User;
import com.nexora.util.PasswordUtil;
import com.nexora.util.ValidationUtil;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.sql.*;
import java.util.*;

public class AuthService {
    private final UserDAO dao = new UserDAO();
    private static final SecureRandom RANDOM = new SecureRandom();

    public static String token() {
        byte[] bytes=new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String raw) {
        try {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));}
        catch (NoSuchAlgorithmException e) {throw new IllegalStateException(e);}
    }

    public Optional<String> login(String email,String password) throws SQLException {
        Optional<User> candidate=dao.getUserByEmail(ValidationUtil.normalizeEmail(email));
        if(candidate.isEmpty() || !candidate.get().isActive() || !PasswordUtil.verifyPassword(password,candidate.get().getPasswordHash())) return Optional.empty();
        String raw=token();
        User user = candidate.get();
        return Sql.transaction(db -> {
            var locked = db.rows("""
                SELECT id FROM users WHERE id=? AND status='ACTIVE' AND password_hash=? AND email=?
                FOR UPDATE
                """, user.getId(), user.getPasswordHash(), user.getEmail());
            if (locked.isEmpty()) return Optional.empty();
            db.update("DELETE FROM login_sessions WHERE user_id=? AND expires_at<=now()", user.getId());
            db.update("INSERT INTO login_sessions(token_hash,user_id,expires_at) VALUES(?,?,now()+interval '8 hours')",
                    hash(raw),user.getId());
            return Optional.of(raw);
        });
    }

    public Optional<User> authenticate(String raw) throws SQLException {
        if(raw==null || !raw.matches("[A-Za-z0-9_-]{43}"))return Optional.empty();
        return Sql.transaction(db -> {
            var rows = db.rows("""
                SELECT u.id,name,email,role,status FROM users u JOIN login_sessions s ON u.id=s.user_id
                WHERE token_hash=? AND expires_at>now() AND status='ACTIVE'
                """,hash(raw));
            if (rows.isEmpty()) return Optional.empty();
            var row = rows.getFirst();
            return Optional.of(new User((Long)row.get("id"),(String)row.get("name"),(String)row.get("email"),
                    null,(String)row.get("role"),"ACTIVE",null,null));
        });
    }

    public void logout(String raw) throws SQLException {
        if(raw==null || !raw.matches("[A-Za-z0-9_-]{43}"))return;
        Sql.transaction(db -> {
            db.update("SET LOCAL nexora.logout='yes'");
            return db.update("DELETE FROM login_sessions WHERE token_hash=?", hash(raw));
        });
    }
}
