package com.nexora.service;

import com.nexora.dao.UserDAO;
import com.nexora.model.User;
import com.nexora.util.PasswordUtil;
import com.nexora.util.ValidationUtil;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class UserService {
    private final UserDAO dao;
    public UserService(){this(new UserDAO());}
    public UserService(UserDAO dao){this.dao=dao;}
    public Long createUser(String name,String email,String password,String role,String status) throws SQLException {
        String n=ValidationUtil.normalizeName(name), e=ValidationUtil.normalizeEmail(email);
        validate(n,e,role,status);
        if(!ValidationUtil.isValidPassword(password)) throw new IllegalArgumentException("Password must have at least 12 characters and no more than 72 UTF-8 bytes");
        User u=new User();u.setName(n);u.setEmail(e);u.setPasswordHash(PasswordUtil.hashPassword(password));u.setRole(role);u.setStatus(status);
        try{return dao.createUser(u);}catch(SQLException ex){throw mapUnique(ex);}
    }
    public List<User> getAllUsers() throws SQLException{return dao.getAllUsers();}
    public Optional<User> getUserById(Long id) throws SQLException{checkId(id);return dao.getUserById(id);}
    public boolean updateUser(Long id,String name,String email,String role,String status) throws SQLException{
        checkId(id);String n=ValidationUtil.normalizeName(name),e=ValidationUtil.normalizeEmail(email);validate(n,e,role,status);
        User u=new User();u.setId(id);u.setName(n);u.setEmail(e);u.setRole(role);u.setStatus(status);
        try{return dao.updateUser(u);}catch(SQLException ex){throw mapUnique(ex);}
    }
    public boolean updatePassword(Long id,String password) throws SQLException{
        checkId(id);if(!ValidationUtil.isValidPassword(password))throw new IllegalArgumentException("Invalid password");
        return dao.updatePassword(id,PasswordUtil.hashPassword(password));
    }
    public boolean deleteUser(Long id) throws SQLException{checkId(id);return dao.deleteUser(id);}
    public long getTotalUsers()throws SQLException{return dao.countUsers();}
    public long getActiveUsers()throws SQLException{return dao.countUsersByStatus("ACTIVE");}
    public long getInactiveUsers()throws SQLException{return dao.countUsersByStatus("INACTIVE");}
    private void validate(String name,String email,String role,String status){
        if(!ValidationUtil.isValidName(name))throw new IllegalArgumentException("Name must contain 2 to 100 characters");
        if(!ValidationUtil.isValidEmail(email))throw new IllegalArgumentException("Invalid email");
        if(!ValidationUtil.isValidRole(role))throw new IllegalArgumentException("Invalid role");
        if(!ValidationUtil.isValidStatus(status))throw new IllegalArgumentException("Invalid status");
    }
    private static void checkId(Long id){if(!ValidationUtil.isValidId(id))throw new IllegalArgumentException("Invalid user ID");}
    private static SQLException mapUnique(SQLException ex) {
        if("23505".equals(ex.getSQLState()))throw new IllegalArgumentException("Email address already exists");
        return ex;
    }
}
