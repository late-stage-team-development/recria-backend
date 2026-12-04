package com.example.recria.service;

import com.example.recria.dto.EventRequest;
import com.example.recria.dto.EventResponse;
import com.example.recria.entity.Event;
import com.example.recria.repository.EventRepository;
import com.example.recria.repository.ReflectionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.util.List;

@Service
public class EventService {
    private final EventRepository events;
    private final JdbcTemplate jdbc;
    private final ReflectionRepository reflections;
    public EventService(EventRepository events, JdbcTemplate jdbc, ReflectionRepository reflections) {
        this.events = events;
        this.jdbc = jdbc;
        this.reflections = reflections;
    }

    public EventResponse create(long userId, long companyId, EventRequest req) {
        requireOwnedCompany(userId, companyId);
        validate(req);
        Event e = fromRequest(req); e.setCompanyId(companyId);
        return toResponse(events.create(e));
    }

    public EventResponse find(long userId, long companyId, long eventId) {
        requireOwnedCompany(userId, companyId);
        return toResponse(events.findById(eventId, companyId).orElseThrow(() -> notFound()));
    }

    public EventResponse update(long userId, long companyId, long eventId, EventRequest req) {
        requireOwnedCompany(userId, companyId);
        Event e = fromRequest(req); e.setCompanyId(companyId); e.setEventId(eventId);
        if (!events.update(e)) throw notFound();
        return toResponse(events.findById(eventId, companyId).orElseThrow(() -> notFound()));
    }

    @Transactional
    public void delete(long userId, long companyId, long eventId) {
        requireOwnedCompany(userId, companyId);
        // reflections.event_id has a foreign key to events.event_id. Remove the
        // dependent reflection in the same transaction before deleting the event.
        reflections.deleteByEventId(eventId);
        if (!events.delete(eventId, companyId)) throw notFound();
    }

    public List<EventResponse> period(long userId, OffsetDateTime from, OffsetDateTime to) {
        if (from == null || to == null || !to.isAfter(from)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "fromとtoには正しい期間を指定してください");
        return events.findByPeriod(userId, from, to).stream().map(this::toResponse).toList();
    }

    public List<EventResponse> conflicts(long userId, OffsetDateTime startAt, OffsetDateTime endAt) {
        if (startAt == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "startAtは必須です");
        if (endAt != null && endAt.isBefore(startAt)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "endAtはstartAt以降にしてください");
        return events.findOverlaps(userId, startAt, endAt, null).stream().map(this::toResponse).toList();
    }

    private void requireOwnedCompany(long userId, long companyId) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM companies WHERE company_id=? AND user_id=?", Integer.class, companyId, userId);
        if (count == null || count == 0) throw notFound();
    }

    private void validate(EventRequest r) {
        if (r.getStartAt() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "startAtは必須です");
        if (r.getEndAt() != null && r.getEndAt().isBefore(r.getStartAt())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "endAtはstartAt以降にしてください");
        if (r.getStartAt().isBefore(OffsetDateTime.now())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "過去の日時は登録できません");
        if (r.getNotifyAt() != null && !r.getNotifyAt().isBefore(r.getStartAt())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "通知日時は予定日時より前に設定してください");
    }

    private Event fromRequest(EventRequest r) {
        Event e = new Event(); e.setEventName(r.getEventName()); e.setStartAt(r.getStartAt()); e.setEndAt(r.getEndAt());
        e.setNotifyAt(r.getNotifyAt()); e.setEventMemo(r.getEventMemo()); e.setEventTag(r.getEventTag()); return e;
    }

    private EventResponse toResponse(Event e) {
        EventResponse r = new EventResponse(); r.setEventId(e.getEventId()); r.setCompanyId(e.getCompanyId());
        r.setCompanyName(jdbc.queryForObject("SELECT company_name FROM companies WHERE company_id=?", String.class, e.getCompanyId()));
        r.setEventName(e.getEventName()); r.setStartAt(e.getStartAt()); r.setEndAt(e.getEndAt());
        r.setNotifyAt(e.getNotifyAt()); r.setEventMemo(e.getEventMemo()); r.setEventTag(e.getEventTag()); r.setResult(e.getResult());
        return r;
    }
    private ResponseStatusException notFound() { return new ResponseStatusException(HttpStatus.NOT_FOUND, "予定が見つかりません"); }
}
