package com.nexora.service;

import com.nexora.dao.Sql;
import com.nexora.model.User;
import com.nexora.util.*;
import java.sql.SQLException;
import java.util.*;

public record Directory(Sql db, User actor) {
    public static final String PEOPLE = """
        SELECT u.id,u.name,u.email,u.role,u.status,u.phone,u.address,u.department_id,u.designation_id,
               u.manager_id,u.joined_on,u.ended_on,u.leave_days,u.created_at::date AS created,
               d.name AS department,t.name AS designation,m.name AS manager
        FROM users u LEFT JOIN departments d ON d.id=u.department_id
        LEFT JOIN designations t ON t.id=u.designation_id LEFT JOIN users m ON m.id=u.manager_id
        """;
    public static final String EMPLOYEES = " WHERE u.role IN ('EMPLOYEE','USER') ";

    public List<Map<String,Object>> list() throws SQLException {
        return db.rows(PEOPLE+(actor.isAdmin()?"":EMPLOYEES)+" ORDER BY u.id DESC");
    }

    public Map<String,Object> find(long id) throws SQLException {
        var user = db.one(PEOPLE+" WHERE u.id=?",id);
        if (!actor.getId().equals(id) && !actor.isAdmin() && !employee(user.get("role")))
            throw new SecurityException();
        return user;
    }

    public Map<String,Object> editable(long id) throws SQLException {
        if (actor.getId().equals(id)) throw new SecurityException();
        return find(id);
    }

    static boolean employee(Object role) {
        return "EMPLOYEE".equals(role) || "USER".equals(role);
    }

    public static void lockEmployee(Sql db, long id) throws SQLException {
        var target = db.one("SELECT role FROM users WHERE id=? FOR UPDATE",id);
        if (!employee(target.get("role"))) throw new SecurityException();
    }

    public void save(Fields f, boolean create) throws SQLException {
        String name=ValidationUtil.normalizeName(f.get("name"));
        String email=ValidationUtil.normalizeEmail(f.get("email"));
        String role=f.get("role"), status=f.get("status");
        if (!actor.isAdmin() && !employee(role)) throw new SecurityException();
        UserService.validate(name,email,role,status);
        // Serialize changes to the reporting graph, including concurrent reciprocal assignments.
        db.one("SELECT pg_advisory_xact_lock(423001)");
        long id;
        if (create) {
            if (!ValidationUtil.isValidPassword(f.get("password")))
                throw new IllegalArgumentException("Use at least 12 characters and at most 72 UTF-8 bytes.");
            id=(Long)db.one("""
                INSERT INTO users(name,email,password_hash,role,status) VALUES (?,?,?,?,?) RETURNING id
                """,name,email,PasswordUtil.hashPassword(f.get("password")),role,status).get("id");
        } else {
            id=f.id("id");
            if (actor.getId().equals(id)) throw new SecurityException();
            if (!actor.isAdmin()) lockEmployee(db,id);
            if (db.update("UPDATE users SET name=?,email=?,role=?,status=?,updated_at=now() WHERE id=?",
                    name,email,role,status,id)!=1) throw new IllegalArgumentException("Account unavailable.");
        }
        if (f.values().containsKey("manager")) {
            Long manager=f.optionalId("manager");
            if (manager!=null) validateManager(manager,id);
            db.update("""
                UPDATE users SET department_id=?,designation_id=?,manager_id=?,phone=?,address=?,joined_on=?
                WHERE id=?
                """, f.optionalId("department"),f.optionalId("designation"),manager,
                f.text("phone",32),f.text("address",250),f.get("joined").isBlank()?null:f.date("joined"),id);
        }
        db.update("""
            UPDATE users SET ended_on=CASE WHEN status='INACTIVE' THEN coalesce(ended_on,current_date) END
            WHERE id=?
            """,id);
        if (status.equals("INACTIVE")) db.update("UPDATE users SET manager_id=null WHERE manager_id=?",id);
        if (status.equals("INACTIVE") || !employee(role)) {
            db.update("UPDATE attendance SET finished=clock_timestamp() WHERE user_id=? AND finished IS NULL",id);
        }
        db.audit(actor.getId(),create?"Account created":"Account updated","#"+id+" / "+role+" / "+status);
    }

    private void validateManager(long manager,long id) throws SQLException {
        if (db.rows("SELECT id FROM users WHERE id=? AND status='ACTIVE'",manager).isEmpty())
            throw new IllegalArgumentException("Choose an active reporting manager.");
        if (!db.rows("""
            WITH RECURSIVE chain AS (
                SELECT id,manager_id FROM users WHERE id=?
                UNION SELECT u.id,u.manager_id FROM users u JOIN chain c ON u.id=c.manager_id
            ) SELECT id FROM chain WHERE id=?
            """,manager,id).isEmpty()) throw new IllegalArgumentException("Reporting lines cannot form a cycle.");
    }

    public void delete(long id) throws SQLException {
        if (!actor.isAdmin()) throw new SecurityException();
        if (actor.getId().equals(id)) throw new IllegalArgumentException("You cannot delete your own account.");
        if (db.update("DELETE FROM users WHERE id=?",id)!=1) throw new IllegalArgumentException("Account unavailable.");
        db.audit(actor.getId(),"Account deleted","#"+id);
    }

    public void organization(Fields f) throws SQLException {
        String table=switch (f.get("kind")) {
            case "departments" -> "departments";
            case "designations" -> "designations";
            default -> throw new IllegalArgumentException("Unknown group.");
        };
        Long id=f.optionalId("id");
        String name=f.text("name",100);
        String action=f.get("action");
        if ("remove".equals(action)) {
            db.one("DELETE FROM "+table+" WHERE id=? RETURNING id",id);
        } else {
            if (name.isBlank()) throw new IllegalArgumentException("Enter a name.");
            if (id==null) id=(Long)db.one("INSERT INTO "+table+"(name) VALUES(?) RETURNING id",name).get("id");
            else db.one("UPDATE "+table+" SET name=? WHERE id=? RETURNING id",name,id);
            action="save";
        }
        db.audit(actor.getId(),action+" "+table,"#"+id+" "+name);
    }

    public void profile(Fields f) throws SQLException {
        db.update("UPDATE users SET phone=?,address=?,updated_at=now() WHERE id=?",
                f.text("phone",32),f.text("address",250),actor.getId());
        db.audit(actor.getId(),"Contact details changed","Own profile");
    }

    public void password(Fields f) throws SQLException {
        String hash=(String)db.one("SELECT password_hash FROM users WHERE id=? FOR UPDATE",actor.getId()).get("password_hash");
        if (!PasswordUtil.verifyPassword(f.get("oldPassword"),hash)) throw new IllegalArgumentException("Current password is incorrect.");
        if (!ValidationUtil.isValidPassword(f.get("newPassword")))
            throw new IllegalArgumentException("Use at least 12 characters and at most 72 UTF-8 bytes.");
        db.update("UPDATE users SET password_hash=?,updated_at=now() WHERE id=?",
                PasswordUtil.hashPassword(f.get("newPassword")),actor.getId());
        db.audit(actor.getId(),"Password changed","All sessions revoked");
    }
}
