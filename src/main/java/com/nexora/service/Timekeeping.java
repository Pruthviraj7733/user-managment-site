package com.nexora.service;

import com.nexora.dao.Sql;
import com.nexora.model.User;
import com.nexora.util.Fields;
import java.sql.SQLException;
import java.time.*;
import java.util.*;

public record Timekeeping(Sql db, User actor) {
    private static final String SHIFTS = """
        SELECT a.user_id, u.name, a.work_day,
               to_char(started,'YYYY-MM-DD HH24:MI:SS') AS start_time,
               to_char(finished,'YYYY-MM-DD HH24:MI:SS') AS end_time,
               round(extract(epoch FROM coalesce(finished,now())-started)/3600,2) AS hours
        FROM attendance a JOIN users u ON u.id=a.user_id
        """;

    public List<Map<String,Object>> history() throws SQLException {
        if (actor.isEmployee())
            return db.rows(SHIFTS+" WHERE a.user_id=? ORDER BY started DESC", actor.getId());
        return db.rows(SHIFTS+" ORDER BY started DESC");
    }

    public Map<String,Object> summary() throws SQLException {
        return db.one("""
            SELECT count(*) FILTER (WHERE finished IS NULL)>0 AS working,
                   count(*) FILTER (WHERE work_day=current_date)>0 AS today,
                   round(coalesce(sum(extract(epoch FROM coalesce(finished,now())-started))
                     FILTER (WHERE work_day>=date_trunc('week',current_date)),0)/3600,2) AS hours
            FROM attendance WHERE user_id=?
            """,actor.getId());
    }

    public void clock(String action) throws SQLException {
        long id=actor.getId();
        Directory.lockEmployee(db,id);
        switch (action) {
            case "in" -> db.update("INSERT INTO attendance(user_id,work_day,started) VALUES(?,current_date,now())",id);
            case "out" -> {
                if (db.update("UPDATE attendance SET finished=now() WHERE user_id=? AND finished IS NULL",id)!=1)
                    throw new IllegalArgumentException("No open shift to close.");
            }
            default -> throw new IllegalArgumentException("Unknown clock action.");
        }
        db.audit(id,"Clock "+action,"Own attendance");
    }

    public void adjust(Fields f) throws SQLException {
        long id=f.id("employee");
        Directory.lockEmployee(db,id);
        var start=f.time("start");
        var end=f.time("end");
        if (!end.isAfter(start) || end.isAfter(OffsetDateTime.now()) || end.isAfter(start.plusDays(1)))
            throw new IllegalArgumentException("Enter a completed shift of up to 24 hours.");
        if (!db.rows("""
            SELECT id FROM attendance WHERE user_id=? AND work_day<>?
             AND started<? AND (finished IS NULL OR finished>?)
            """, id,start.toLocalDate(),end,start).isEmpty())
            throw new IllegalArgumentException("These hours overlap another shift.");
        db.update("""
            INSERT INTO attendance(user_id,work_day,started,finished) VALUES(?,?,?,?)
            ON CONFLICT(user_id,work_day) DO UPDATE SET started=excluded.started,finished=excluded.finished
            """,id,start.toLocalDate(),start,end);
        db.audit(actor.getId(),"Hours corrected","#"+id+" / "+start+" to "+end);
    }
}
