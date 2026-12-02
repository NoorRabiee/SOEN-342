package ats.persistence;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Data Mapper pattern: a mapper moves one kind of domain object between the
 * objects in memory and the rows of its table(s). The domain classes never
 * contain SQL.
 *
 * Every mapper extends this class and gets the two helpers {@link #execute}
 * (INSERT / UPDATE / DELETE) and {@link #query} (SELECT).
 */
public abstract class Mapper<T> {
    protected final Database db;

    protected Mapper(Database db) {
        this.db = db;
    }

    /** Saves a new object as a row (keeping its id). */
    public abstract void insert(T obj);

    /** Reads one row of a ResultSet. */
    @FunctionalInterface
    protected interface RowReader<R> {
        R read(ResultSet rs) throws SQLException;
    }

    protected void execute(String sql, Object... params) {
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            bind(ps, params);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new PersistenceException("cannot run " + sql, e);
        }
    }

    protected <R> List<R> query(String sql, RowReader<R> reader, Object... params) {
        List<R> rows = new ArrayList<>();
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(reader.read(rs));
                }
            }
        } catch (SQLException e) {
            throw new PersistenceException("cannot run " + sql, e);
        }
        return rows;
    }

    // Dates and times are stored as ISO text ("2026-11-02", "09:30", "2026-11-02T09:30"), booleans as 0/1
    private static void bind(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object p = params[i];
            if (p instanceof LocalDate || p instanceof LocalTime || p instanceof LocalDateTime || p instanceof Enum) {
                ps.setString(i + 1, p.toString());
            } else if (p instanceof Boolean) {
                ps.setInt(i + 1, ((Boolean) p) ? 1 : 0);
            } else {
                ps.setObject(i + 1, p);
            }
        }
    }

    protected static LocalDate toDate(String text) {
        return text == null ? null : LocalDate.parse(text);
    }

    protected static LocalTime toTime(String text) {
        return text == null ? null : LocalTime.parse(text);
    }

    protected static LocalDateTime toDateTime(String text) {
        return text == null ? null : LocalDateTime.parse(text);
    }

    /** Reads a nullable INTEGER column (null when the column is NULL). */
    protected static Integer nullableInt(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }
}
