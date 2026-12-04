package com.example.recria.controller;

import com.example.recria.dev.DevelopmentUserContext;
import com.example.recria.service.EventService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** ブラウザ向け振り返り画面を表示するController。 */
@Controller
public class ReflectionPageController {
    private final EventService eventService;
    private final DevelopmentUserContext userContext;

    public ReflectionPageController(EventService eventService, DevelopmentUserContext userContext) {
        this.eventService = eventService;
        this.userContext = userContext;
    }

    /** GET /company/{companyId}/{eventId}/reflection */
    @GetMapping("/company/{companyId}/{eventId}/reflection")
    public String reflection(@PathVariable long companyId,
                             @PathVariable long eventId,
                             Model model) {
        eventService.find(userContext.getUserId(), companyId, eventId);
        model.addAttribute("backUrl", "/company/" + companyId + "/" + eventId);
        model.addAttribute("companyId", companyId);
        model.addAttribute("eventId", eventId);
        return "event/reflection";
    }
}
