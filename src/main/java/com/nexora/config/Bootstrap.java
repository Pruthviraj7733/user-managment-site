package com.nexora.config;

import com.nexora.dao.UserDAO;
import com.nexora.service.UserService;
import com.nexora.util.ValidationUtil;

public final class Bootstrap {
    private Bootstrap(){}
    public static void main(String[] args)throws Exception{
        try{
            DatabaseMigration.migrate();
            String email=ValidationUtil.normalizeEmail(System.getenv("ADMIN_EMAIL"));
            String password=System.getenv("ADMIN_PASSWORD");
            if(email==null||password==null||!ValidationUtil.isValidPassword(password))throw new IllegalStateException("Valid ADMIN_EMAIL and 12+ character ADMIN_PASSWORD required");
            if(new UserDAO().getUserByEmail(email).isEmpty()){
                new UserService().createUser("Administrator",email,password,"ADMIN","ACTIVE");
                System.out.println("Initial administrator created");
            }else System.out.println("Initial administrator already exists");
        }finally{DatabaseConnection.shutdown();}
    }
}
