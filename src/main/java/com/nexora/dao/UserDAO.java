package com.nexora.dao;

import com.nexora.config.DatabaseConnection;
import com.nexora.model.User;
import java.sql.*;
import java.util.*;

public class UserDAO {
    private static final String PUBLIC_COLUMNS = "id,name,email,role,status,created_at,updated_at";

    public Long createUser(User user) throws SQLException {
        String sql = "INSERT INTO users(name,email,password_hash,role,status) VALUES(?,?,?,?,?) RETURNING id";
        try (Connection connection=DatabaseConnection.getConnection(); PreparedStatement ps=connection.prepareStatement(sql)) {
            ps.setString(1,user.getName()); ps.setString(2,user.getEmail()); ps.setString(3,user.getPasswordHash());
            ps.setString(4,user.getRole()); ps.setString(5,user.getStatus());
            try (ResultSet rs=ps.executeQuery()) {if (!rs.next()) throw new SQLException("Insert returned no id"); return rs.getLong(1);}
        }
    }

    public List<User> getAllUsers() throws SQLException {
        List<User> users=new ArrayList<>();
        try(Connection c=DatabaseConnection.getConnection(); PreparedStatement ps=c.prepareStatement("SELECT "+PUBLIC_COLUMNS+" FROM users ORDER BY id DESC");ResultSet rs=ps.executeQuery()){
            while(rs.next()) users.add(map(rs));
        }
        return users;
    }

    public Optional<User> getUserById(Long id) throws SQLException {
        try(Connection c=DatabaseConnection.getConnection();PreparedStatement ps=c.prepareStatement("SELECT "+PUBLIC_COLUMNS+" FROM users WHERE id=?")){
            ps.setLong(1,id);try(ResultSet rs=ps.executeQuery()){return rs.next()?Optional.of(map(rs)):Optional.empty();}
        }
    }

    public Optional<User> getUserByEmail(String email) throws SQLException {
        try(Connection c=DatabaseConnection.getConnection();PreparedStatement ps=c.prepareStatement("SELECT "+PUBLIC_COLUMNS+",password_hash FROM users WHERE email=?")){
            ps.setString(1,email);try(ResultSet rs=ps.executeQuery()){
                if(!rs.next()) return Optional.empty();
                User user=map(rs);user.setPasswordHash(rs.getString("password_hash"));return Optional.of(user);
            }
        }
    }

    public boolean updateUser(User user) throws SQLException {
        try(Connection c=DatabaseConnection.getConnection();PreparedStatement ps=c.prepareStatement("UPDATE users SET name=?, email=?, role=?, status=?, updated_at=CURRENT_TIMESTAMP WHERE id=?")){
            ps.setString(1,user.getName());ps.setString(2,user.getEmail());ps.setString(3,user.getRole());ps.setString(4,user.getStatus());ps.setLong(5,user.getId());return ps.executeUpdate()==1;
        }
    }

    public boolean updatePassword(Long id,String hash) throws SQLException {
        try(Connection c=DatabaseConnection.getConnection();PreparedStatement ps=c.prepareStatement("UPDATE users SET password_hash=?,updated_at=CURRENT_TIMESTAMP WHERE id=?")){
            ps.setString(1,hash);ps.setLong(2,id);return ps.executeUpdate()==1;
        }
    }

    public boolean deleteUser(Long id) throws SQLException {
        try(Connection c=DatabaseConnection.getConnection();PreparedStatement ps=c.prepareStatement("DELETE FROM users WHERE id=?")){
            ps.setLong(1,id);return ps.executeUpdate()==1;
        }
    }

    public long countUsers() throws SQLException {return count(null);}
    public long countUsersByStatus(String status) throws SQLException {return count(status);}
    private long count(String status) throws SQLException {
        String sql=status==null?"SELECT COUNT(*) FROM users":"SELECT COUNT(*) FROM users WHERE status=?";
        try(Connection c=DatabaseConnection.getConnection();PreparedStatement ps=c.prepareStatement(sql)){
            if(status!=null)ps.setString(1,status);
            try(ResultSet rs=ps.executeQuery()){rs.next();return rs.getLong(1);}
        }
    }

    private User map(ResultSet r) throws SQLException {
        return new User(r.getLong("id"),r.getString("name"),r.getString("email"),null,r.getString("role"),r.getString("status"),r.getTimestamp("created_at").toLocalDateTime(),r.getTimestamp("updated_at").toLocalDateTime());
    }
}
