package com.example.recria.service;

import com.example.recria.dto.ReflectionResponse;
import com.example.recria.entity.Reflection;
import com.example.recria.repository.ReflectionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReflectionService {
    private final ReflectionRepository reflections;
    private final JdbcTemplate jdbc;
    public ReflectionService(ReflectionRepository reflections, JdbcTemplate jdbc) { this.reflections = reflections; this.jdbc = jdbc; }

    public ReflectionResponse find(long userId, long companyId, long eventId) {
        requireOwnedEvent(userId, companyId, eventId);
        Reflection r = reflections.findByEventId(eventId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "振り返りが見つかりません"));
        return response(r);
    }

    public ReflectionResponse save(long userId, long companyId, long eventId, String text) {
        requireOwnedEvent(userId, companyId, eventId);
        return response(reflections.save(eventId, text));
    }

    private void requireOwnedEvent(long userId, long companyId, long eventId) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM events e JOIN companies c ON c.company_id=e.company_id " +
                "WHERE e.event_id=? AND e.company_id=? AND c.user_id=?", Integer.class, eventId, companyId, userId);
        if (count == null || count == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "予定が見つかりません");
    }
    private ReflectionResponse response(Reflection r) {
        ReflectionResponse dto = new ReflectionResponse(); dto.setEventId(r.getEventId());
        dto.setReflectionText(r.getReflectionText()); dto.setUpdatedAt(r.getUpdatedAt()); return dto;
    }
}