package com.nexora.model;

import java.time.LocalDateTime;

public class User {
    private Long id;
    private String name;
    private String email;
    private String passwordHash;
    private String role;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public User() {}
    public User(Long id, String name, String email, String passwordHash, String role, String status, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id=id; this.name=name; this.email=email; this.passwordHash=passwordHash; this.role=role; this.status=status; this.createdAt=createdAt; this.updatedAt=updatedAt;
    }
    public Long getId(){return id;} public void setId(Long v){id=v;}
    public String getName(){return name;} public void setName(String v){name=v;}
    public String getEmail(){return email;} public void setEmail(String v){email=v;}
    public String getPasswordHash(){return passwordHash;} public void setPasswordHash(String v){passwordHash=v;}
    public String getRole(){return role;} public void setRole(String v){role=v;}
    public String getStatus(){return status;} public void setStatus(String v){status=v;}
    public LocalDateTime getCreatedAt(){return createdAt;} public void setCreatedAt(LocalDateTime v){createdAt=v;}
    public LocalDateTime getUpdatedAt(){return updatedAt;} public void setUpdatedAt(LocalDateTime v){updatedAt=v;}
    public boolean isActive(){return "ACTIVE".equals(status);}
    public boolean isEmployee(){return "EMPLOYEE".equals(role)||"USER".equals(role);}
    public String getPortal(){return isEmployee()?"EMPLOYEE":role;}
    public boolean isAdmin(){return "ADMIN".equals(role);}
}
