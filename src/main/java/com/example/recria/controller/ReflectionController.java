package com.example.recria.controller;

import com.example.recria.dev.DevelopmentUserContext;
import com.example.recria.dto.ReflectionRequest;
import com.example.recria.dto.ReflectionResponse;
import com.example.recria.service.ReflectionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
public class ReflectionController {
    private final ReflectionService service;
    private final DevelopmentUserContext userContext;
    public ReflectionController(ReflectionService service, DevelopmentUserContext userContext) { this.service = service; this.userContext = userContext; }

    @GetMapping("/api/company/{companyId}/{eventId}/reflection")
    public ReflectionResponse show(@PathVariable long companyId, @PathVariable long eventId) {
        return service.find(userContext.getUserId(), companyId, eventId);
    }

    @PostMapping("/api/company/{companyId}/{eventId}/reflection/edit")
    public ReflectionResponse save(@PathVariable long companyId, @PathVariable long eventId,
                                   @Valid @RequestBody ReflectionRequest request) {
        return service.save(userContext.getUserId(), companyId, eventId, request.getReflectionText());
    }
}