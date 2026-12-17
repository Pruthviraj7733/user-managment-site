package com.nexora.service;

import com.nexora.dao.Sql;
import com.nexora.model.User;
import java.sql.SQLException;
import java.util.*;

public record Access(User user, Set<String> grants) {
    public static Access load(Sql db, User user, boolean writing) throws SQLException {
        if (writing && db.rows("SELECT id FROM users WHERE id=? AND role=? AND status='ACTIVE' FOR SHARE",
                user.getId(),user.getRole()).isEmpty()) throw new SecurityException();
        var grants = new HashSet<String>();
        for (var row : db.rows("SELECT permission FROM role_permissions WHERE role=? AND enabled"
                + (writing ? " FOR SHARE" : ""),user.getPortal())) {
            grants.add((String)row.get("permission"));
        }
        return new Access(user,Set.copyOf(grants));
    }

    public boolean has(String grant) { return grants.contains(grant); }

    public boolean allows(String path, boolean post) {
        return switch (path) {
            case "/dashboard", "/activity", "/settings" -> !post;
            case "/settings/password" -> post;
            case "/settings/profile" -> post && (!user.isEmployee() || has("profile"));
            case "/users", "/audit" -> !post && user.isAdmin();
            case "/users/edit", "/users/create", "/permissions" -> user.isAdmin();
            case "/users/delete" -> post && user.isAdmin();
            case "/employees" -> !post && has("people");
            case "/employees/create", "/employees/edit" -> has("people");
            case "/organization" -> user.isAdmin() || has("organization");
            case "/attendance" -> user.isEmployee() ? (!post || has("clock"))
                    : (user.isAdmin() && !post) || has("time");
            case "/leave" -> user.isEmployee() ? (!post || has("apply")) : has("review");
            case "/reports" -> !post && has("reports");
            default -> false;
        };
    }

    public void change(Sql db, String role, String permission, boolean enabled) throws SQLException {
        if (!user.isAdmin()) throw new SecurityException();
        if (db.update("UPDATE role_permissions SET enabled=? WHERE role=? AND permission=?",
                enabled,role,permission)!=1) throw new IllegalArgumentException("Unknown permission.");
        db.audit(user.getId(),"Permission changed",role+" / "+permission+" / "+enabled);
    }
}
