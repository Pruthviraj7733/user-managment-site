package com.nexora.service;

import com.nexora.dao.UserDAO;
import com.nexora.model.User;
import com.nexora.util.PasswordUtil;
import org.junit.jupiter.api.Test;
import java.sql.SQLException;
import static org.junit.jupiter.api.Assertions.*;

class UserServiceTest {
    static class FakeDAO extends UserDAO {
        User saved;
        @Override public Long createUser(User user)throws SQLException{saved=user;return 123L;}
    }

    @Test void createsUserWithHashedPassword()throws SQLException{
        FakeDAO dao=new FakeDAO();
        long id=new UserService(dao).createUser("Example User"," USER@EXAMPLE.COM ","MySecurePassword123!","USER","ACTIVE");
        assertEquals(123L,id);
        assertEquals("user@example.com",dao.saved.getEmail());
        assertNotEquals("MySecurePassword123!",dao.saved.getPasswordHash());
        assertTrue(PasswordUtil.verifyPassword("MySecurePassword123!",dao.saved.getPasswordHash()));
    }

    @Test void rejectsInvalidEmail(){
        assertThrows(IllegalArgumentException.class,()->new UserService(new FakeDAO()).createUser("Test Person","invalid","MySecurePassword123!","USER","ACTIVE"));
    }
    @Test void rejectsInvalidRole(){
        assertThrows(IllegalArgumentException.class,()->new UserService(new FakeDAO()).createUser("Test Person","person@example.com","MySecurePassword123!","ROOT","ACTIVE"));
    }
    @Test void rejectsWeakPassword(){
        assertThrows(IllegalArgumentException.class,()->new UserService(new FakeDAO()).createUser("Test Person","person@example.com","weak","USER","ACTIVE"));
    }
    @Test void rejectsInvalidStatus(){
        assertThrows(IllegalArgumentException.class,()->new UserService(new FakeDAO()).createUser("Test Person","person@example.com","MySecurePassword123!","USER","DELETED"));
    }
    @Test void rejectsInvalidId(){
        assertThrows(IllegalArgumentException.class,()->new UserService(new FakeDAO()).getUserById(-1L));
    }
    @Test void passwordVerificationRejectsWrongPassword(){
        String hash=PasswordUtil.hashPassword("MySecurePassword123!");
        assertFalse(PasswordUtil.verifyPassword("WrongPassword123!",hash));
        assertTrue(PasswordUtil.verifyPassword("MySecurePassword123!",hash));
    }
}
