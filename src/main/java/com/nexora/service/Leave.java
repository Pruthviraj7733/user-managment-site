package com.nexora.service;

import com.nexora.dao.Sql;
import com.nexora.model.User;
import com.nexora.util.Fields;
import java.sql.SQLException;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

public record Leave(Sql db, User actor) {
    public List<Map<String,Object>> requests() throws SQLException {
        String query="""
            SELECT l.id,u.name,l.user_id,l.first_day,l.last_day,l.days,l.reason,l.state,r.name AS reviewer
            FROM leave_requests l JOIN users u ON u.id=l.user_id LEFT JOIN users r ON r.id=l.reviewer
            """;
        if (actor.isEmployee()) return db.rows(query+" WHERE l.user_id=? ORDER BY l.id DESC",actor.getId());
        return db.rows(query+Directory.EMPLOYEES+" ORDER BY (state='PENDING') DESC, l.id DESC");
    }

    public static int days(LocalDate start, LocalDate end, LocalDate today) {
        long count=ChronoUnit.DAYS.between(start,end)+1;
        if (start.isBefore(today) || count<1 || count>3650)
            throw new IllegalArgumentException("Choose a valid range starting today or later.");
        return (int)count;
    }

    public void apply(Fields f) throws SQLException {
        var start=f.date("start");
        var end=f.date("end");
        int count=days(start,end,LocalDate.now(ZoneOffset.UTC));
        String reason=f.text("reason",500);
        if (reason.isBlank()) throw new IllegalArgumentException("Enter a reason.");
        long id=actor.getId();
        Directory.lockEmployee(db,id);
        if (!db.rows("""
            SELECT id FROM leave_requests WHERE user_id=? AND state<>'REJECTED'
             AND first_day<=? AND last_day>=?
            """,id,end,start).isEmpty()) throw new IllegalArgumentException("These dates overlap an existing request.");
        if (db.rows("SELECT id FROM users WHERE id=? AND leave_days>=?",id,count).isEmpty())
            throw new IllegalArgumentException("The request exceeds your leave balance.");
        var row=db.one("INSERT INTO leave_requests(user_id,first_day,last_day,reason) VALUES(?,?,?,?) RETURNING id",
                id,start,end,reason);
        db.audit(id,"Leave requested","Request #"+row.get("id"));
    }

    public void manage(Fields f) throws SQLException {
        long id=f.id("employee");
        Directory.lockEmployee(db,id);
        String action=f.get("action");
        if ("balance".equals(action)) {
            if (!f.get("days").matches("[0-9]{1,4}") || Integer.parseInt(f.get("days"))>3650)
                throw new IllegalArgumentException("Balance must be between 0 and 3650 days.");
            db.update("UPDATE users SET leave_days=? WHERE id=?",Integer.parseInt(f.get("days")),id);
            db.audit(actor.getId(),"Leave balance set","#"+id+" / "+f.get("days")+" days");
            return;
        }
        if (!Set.of("APPROVED","REJECTED").contains(action)) throw new IllegalArgumentException("Invalid decision.");
        long request=f.id("id");
        var row=db.one("""
            UPDATE leave_requests SET state=?,reviewer=?,reviewed_at=now()
            WHERE id=? AND user_id=? AND state='PENDING' RETURNING days
            """,action,actor.getId(),request,id);
        if ("APPROVED".equals(action) && db.update("""
            UPDATE users SET leave_days=leave_days-? WHERE id=? AND leave_days>=?
            """,row.get("days"),id,row.get("days"))!=1)
            throw new IllegalArgumentException("Insufficient leave balance. Request remains pending.");
        db.audit(actor.getId(),"Leave "+action,"Request #"+request+" / employee #"+id);
    }
}
