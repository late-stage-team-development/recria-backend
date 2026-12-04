package com.example.recria.repository;

import com.example.recria.entity.Reflection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

@Repository
public class ReflectionRepository {
    private final JdbcTemplate jdbc;
    public ReflectionRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Optional<Reflection> findByEventId(long eventId) {
        return jdbc.query("SELECT event_id, reflection_text, updated_at FROM reflections WHERE event_id=?", (rs, n) -> {
            Reflection r = new Reflection();
            r.setEventId(rs.getLong("event_id"));
            r.setReflectionText(rs.getString("reflection_text"));
            Timestamp t = rs.getTimestamp("updated_at");
            r.setUpdatedAt(t == null ? null : t.toInstant().atOffset(ZoneOffset.UTC));
            return r;
        }, eventId).stream().findFirst();
    }

    /** Delete the reflection associated with an event before deleting the event itself. */
    public int deleteByEventId(long eventId) {
        return jdbc.update("DELETE FROM reflections WHERE event_id=?", eventId);
    }

    public Reflection save(long eventId, String text) {
        int updated = jdbc.update("UPDATE reflections SET reflection_text=?, updated_at=CURRENT_TIMESTAMP WHERE event_id=?", text, eventId);
        if (updated == 0) {
            jdbc.update("INSERT INTO reflections(event_id, reflection_text, updated_at) VALUES (?, ?, CURRENT_TIMESTAMP)", eventId, text);
        }
        return findByEventId(eventId).orElseThrow();
    }
}

