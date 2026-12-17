package com.nexora.service;

import com.nexora.config.DatabaseConnection;
import com.nexora.dao.UserDAO;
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
        try(Connection c=DatabaseConnection.getConnection();PreparedStatement ps=c.prepareStatement("INSERT INTO login_sessions(token_hash,user_id,expires_at) VALUES(?,?,CURRENT_TIMESTAMP + INTERVAL '8 hours')")){
            ps.setString(1,hash(raw));ps.setLong(2,candidate.get().getId());ps.executeUpdate();
        }
        return Optional.of(raw);
    }

    public Optional<User> authenticate(String raw) throws SQLException {
        if(raw==null || !raw.matches("[A-Za-z0-9_-]{43}"))return Optional.empty();
        Long id=null;
        try(Connection c=DatabaseConnection.getConnection();PreparedStatement ps=c.prepareStatement("SELECT user_id FROM login_sessions WHERE token_hash=? AND expires_at>CURRENT_TIMESTAMP")){
            ps.setString(1,hash(raw));
            try(ResultSet rs=ps.executeQuery()){if(rs.next())id=rs.getLong(1);}
        }
        return id==null?Optional.empty():dao.getUserById(id).filter(User::isActive);
    }

    public void logout(String raw) throws SQLException {
        if(raw==null || !raw.matches("[A-Za-z0-9_-]{43}"))return;
        try(Connection c=DatabaseConnection.getConnection();PreparedStatement ps=c.prepareStatement("DELETE FROM login_sessions WHERE token_hash=?")){
            ps.setString(1,hash(raw));ps.executeUpdate();
        }
    }

    public void revokeUserSessions(Long id) throws SQLException {
        try(Connection c=DatabaseConnection.getConnection();PreparedStatement ps=c.prepareStatement("DELETE FROM login_sessions WHERE user_id=?")){
            ps.setLong(1,id);ps.executeUpdate();
        }
    }
}
