package com.example.recria.repository;

import com.example.recria.entity.Event;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import java.sql.PreparedStatement;
import java.sql.Statement;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class EventRepository {
    private final JdbcTemplate jdbc;

    public EventRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    private static final RowMapper<Event> ROW_MAPPER = (rs, rowNum) -> {
        Event e = new Event();
        e.setEventId(rs.getLong("event_id"));
        e.setCompanyId(rs.getLong("company_id"));
        e.setEventName(rs.getString("event_name"));
        e.setStartAt(toOffset(rs.getTimestamp("start_at")));
        e.setEndAt(toOffset(rs.getTimestamp("end_at")));
        e.setEventTag(rs.getString("event_tag"));
        e.setEventMemo(rs.getString("event_memo"));
        e.setNotifyAt(toOffset(rs.getTimestamp("notify_at")));
        e.setResult(rs.getString("result"));
        e.setCreatedAt(toOffset(rs.getTimestamp("created_at")));
        return e;
    };

    private static OffsetDateTime toOffset(Timestamp value) {
        return value == null ? null : value.toInstant().atOffset(java.time.ZoneOffset.UTC);
    }
    private static Timestamp ts(OffsetDateTime value) {
        return value == null ? null : Timestamp.from(value.toInstant());
    }

    public List<Event> findByCompanyId(long companyId) {
        return jdbc.query("SELECT * FROM events WHERE company_id = ? ORDER BY start_at", ROW_MAPPER, companyId);
    }

    public Optional<Event> findById(long eventId, long companyId) {
        return jdbc.query("SELECT * FROM events WHERE event_id = ? AND company_id = ?", ROW_MAPPER, eventId, companyId)
                .stream().findFirst();
    }

    public List<Event> findByPeriod(long userId, OffsetDateTime from, OffsetDateTime to) {
        String sql = "SELECT e.* FROM events e JOIN companies c ON c.company_id = e.company_id " +
                "WHERE c.user_id = ? AND e.start_at < ? AND COALESCE(e.end_at, e.start_at) >= ? ORDER BY e.start_at";
        return jdbc.query(sql, ROW_MAPPER, userId, ts(to), ts(from));
    }

    public List<Event> findOverlaps(long userId, OffsetDateTime startAt, OffsetDateTime endAt, Long excludeEventId) {
        String sql = "SELECT e.* FROM events e JOIN companies c ON c.company_id = e.company_id " +
                "WHERE c.user_id = ? AND e.start_at < ? AND COALESCE(e.end_at, e.start_at) > ?";
        Timestamp requestedEnd = ts(endAt == null ? startAt : endAt);
        if (excludeEventId != null) {
            sql += " AND e.event_id <> ?";
            return jdbc.query(sql + " ORDER BY e.start_at", ROW_MAPPER, userId, requestedEnd, ts(startAt), excludeEventId);
        }
        return jdbc.query(sql + " ORDER BY e.start_at", ROW_MAPPER, userId, requestedEnd, ts(startAt));
    }

    public Event create(Event e) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO events (company_id,event_name,start_at,end_at,event_tag,event_memo,notify_at,result,created_at) " +
                            "VALUES (?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP)", Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, e.getCompanyId()); ps.setString(2, e.getEventName());
            ps.setTimestamp(3, ts(e.getStartAt())); ps.setTimestamp(4, ts(e.getEndAt()));
            ps.setString(5, e.getEventTag()); ps.setString(6, e.getEventMemo());
            ps.setTimestamp(7, ts(e.getNotifyAt())); ps.setString(8, e.getResult());
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) throw new IllegalStateException("予定IDを取得できませんでした");
        return findById(key.longValue(), e.getCompanyId()).orElseThrow();
    }

    public boolean update(Event e) {
        return jdbc.update("UPDATE events SET event_name=?, start_at=?, end_at=?, event_tag=?, event_memo=?, notify_at=?, result=? " +
                        "WHERE event_id=? AND company_id=?", e.getEventName(), ts(e.getStartAt()), ts(e.getEndAt()),
                e.getEventTag(), e.getEventMemo(), ts(e.getNotifyAt()), e.getResult(), e.getEventId(), e.getCompanyId()) > 0;
    }

    public boolean delete(long eventId, long companyId) {
        return jdbc.update("DELETE FROM events WHERE event_id=? AND company_id=?", eventId, companyId) > 0;
    }
}