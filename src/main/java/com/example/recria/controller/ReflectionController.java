package com.example.recria.controller;

import com.example.recria.dto.ReflectionRequest;
import com.example.recria.dto.ReflectionResponse;
import com.example.recria.service.ReflectionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;

/** 面接振り返りに関するAPIを提供するController。 */
@RestController
public class ReflectionController {

    private final ReflectionService reflectionService;

    public ReflectionController(ReflectionService reflectionService) {
        this.reflectionService = reflectionService;
    }

    /** GET /company/{companyId}/{eventId}/reflection : 振り返り表示 */
    @GetMapping("/company/{companyId}/{eventId}/reflection")
    public ReflectionResponse find(
            @PathVariable("companyId") Long companyId,
            @PathVariable("eventId") Long eventId,
            Principal principal) {
        return reflectionService.find(currentEmail(principal), companyId, eventId);
    }

    /** POST /company/{companyId}/{eventId}/reflection/edit : 振り返り登録・編集 */
    @PostMapping("/company/{companyId}/{eventId}/reflection/edit")
    public ReflectionResponse upsert(
            @PathVariable("companyId") Long companyId,
            @PathVariable("eventId") Long eventId,
            @Valid @RequestBody ReflectionRequest request,
            Principal principal) {
        return reflectionService.upsert(currentEmail(principal), companyId, eventId, request);
    }

    private String currentEmail(Principal principal) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "ログインしてください");
        }
        return principal.getName();
    }
}
