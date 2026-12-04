package com.example.recria.controller;

import com.example.recria.dev.DevelopmentUserContext;
import com.example.recria.dto.EventRequest;
import com.example.recria.dto.EventResponse;
import com.example.recria.service.EventService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

@RestController
public class EventController {
    private final EventService service;
    private final DevelopmentUserContext userContext;
    public EventController(EventService service, DevelopmentUserContext userContext) { this.service = service; this.userContext = userContext; }

    @PostMapping("/company/{companyId}/event")
    @ResponseStatus(HttpStatus.CREATED)
    public EventResponse create(@PathVariable long companyId, @Valid @RequestBody EventRequest request) {
        return service.create(userContext.getUserId(), companyId, request);
    }

    @GetMapping("/api/company/{companyId}/{eventId}")
    public EventResponse find(@PathVariable long companyId, @PathVariable long eventId) {
        return service.find(userContext.getUserId(), companyId, eventId);
    }

    @PostMapping("/company/{companyId}/{eventId}/edit")
    public EventResponse update(@PathVariable long companyId, @PathVariable long eventId, @Valid @RequestBody EventRequest request) {
        return service.update(userContext.getUserId(), companyId, eventId, request);
    }

    @PostMapping("/company/{companyId}/{eventId}/delete")
    public Map<String, String> delete(@PathVariable long companyId, @PathVariable long eventId) {
        service.delete(userContext.getUserId(), companyId, eventId);
        return Map.of("message", "予定を削除しました");
    }

    @GetMapping("/events")
    public List<EventResponse> period(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime to) {
        return service.period(userContext.getUserId(), from, to);
    }

    @GetMapping("/events/conflicts")
    public List<EventResponse> conflicts(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime startAt,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime endAt) {
        return service.conflicts(userContext.getUserId(), startAt, endAt);
    }
}

