package com.nexora.dao;

import com.nexora.config.DatabaseConnection;
import com.nexora.model.User;
import com.nexora.util.PasswordUtil;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.sql.SQLException;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="RUN_DB_TESTS",matches="true")
class UserDAOTest {
    @Test void databaseConnection()throws SQLException{
        requireTestDatabase();
        try(var c=DatabaseConnection.getConnection()){assertTrue(c.isValid(5));}
    }
    @Test void crud()throws SQLException{
        requireTestDatabase();
        UserDAO dao=new UserDAO();
        String email="test-"+UUID.randomUUID()+"@example.com";
        User u=new User();
        u.setName("Integration User");u.setEmail(email);
        u.setPasswordHash(PasswordUtil.hashPassword("MySecurePassword123!"));
        u.setRole("USER");u.setStatus("ACTIVE");
        Long id=null;
        try{
            id=dao.createUser(u);
            assertTrue(dao.getUserById(id).isPresent());
            u.setId(id);u.setName("Updated User");u.setStatus("INACTIVE");
            assertTrue(dao.updateUser(u));
            assertEquals("INACTIVE",dao.getUserById(id).orElseThrow().getStatus());
            assertEquals(email,dao.getUserByEmail(email).orElseThrow().getEmail());
            assertTrue(dao.deleteUser(id));id=null;
        }finally{if(id!=null)dao.deleteUser(id);}
    }
    private static void requireTestDatabase(){
        if(!"userdb_test".equals(System.getenv("DB_NAME")))throw new IllegalStateException("Refusing integration test outside userdb_test");
    }
    @AfterAll static void cleanup(){DatabaseConnection.shutdown();}
}
