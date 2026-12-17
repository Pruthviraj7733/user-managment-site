package com.nexora.dao;

import com.nexora.config.DatabaseConnection;
import java.sql.*;
import java.util.*;

/** A request-scoped JDBC unit of work. All statements use the same connection. */
public record Sql(Connection connection) {
    @FunctionalInterface
    public interface Work<T> { T run(Sql sql) throws SQLException; }

    public static <T> T transaction(Work<T> work) throws SQLException {
        try (var c = DatabaseConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                T result = work.run(new Sql(c));
                c.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        }
    }

    private void bind(PreparedStatement ps, Object[] args) throws SQLException {
        for (int i=0; i<args.length; i++) ps.setObject(i+1, args[i]);
    }

    public int update(String statement, Object... args) throws SQLException {
        try (var ps = connection.prepareStatement(statement)) {
            bind(ps,args);
            return ps.executeUpdate();
        }
    }

    public List<Map<String,Object>> rows(String statement, Object... args) throws SQLException {
        try (var ps = connection.prepareStatement(statement)) {
            bind(ps,args);
            try (var rs = ps.executeQuery()) {
                var result = new ArrayList<Map<String,Object>>();
                var meta = rs.getMetaData();
                while (rs.next()) {
                    var row = new LinkedHashMap<String,Object>();
                    for (int i=1; i<=meta.getColumnCount(); i++)
                        row.put(meta.getColumnLabel(i),rs.getObject(i));
                    result.add(row);
                }
                return result;
            }
        }
    }

    public Map<String,Object> one(String statement, Object... args) throws SQLException {
        var list = rows(statement,args);
        if (list.size()!=1) throw new IllegalArgumentException("Record unavailable. Refresh and try again.");
        return list.getFirst();
    }

    public void audit(long actor, String action, String detail) throws SQLException {
        update("INSERT INTO audit_log(actor_id,action,detail) VALUES(?,?,?)",actor,action,detail);
    }
}
