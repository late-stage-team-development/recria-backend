package com.example.recria.controller;

import com.example.recria.dev.DevelopmentUserContext;
import com.example.recria.service.EventService;
import com.example.recria.service.CompanyService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** 予定のThymeleaf画面を返すController。 */
@Controller
public class EventPageController {

    private final EventService eventService;
    private final CompanyService companyService;
    private final DevelopmentUserContext userContext;

    public EventPageController(EventService eventService, CompanyService companyService,
                               DevelopmentUserContext userContext) {
        this.eventService = eventService;
        this.companyService = companyService;
        this.userContext = userContext;
    }

    /** GET /company/{companyId}/event : 予定の新規登録画面 */
    @GetMapping({"/company/{companyId}/event", "/company/{companyId}/event/"})
    public String createFormAtEventRoot(@PathVariable long companyId, Model model) {
        companyService.checkOwner(userContext.getUserId(), companyId);
        model.addAttribute("pageTitle", "予定を登録");
        model.addAttribute("backUrl", "/company/" + companyId);
        model.addAttribute("companyId", companyId);
        model.addAttribute("eventId", null);
        model.addAttribute("mode", "create");
        return "event/form";
    }

    /** GET /company/{companyId}/event/new : 互換用 */
    @GetMapping("/company/{companyId}/event/new")
    public String createForm(@PathVariable long companyId, Model model) {
        return createFormAtEventRoot(companyId, model);
    }

    /** GET /company/{companyId}/event/{eventId}/edit : 予定編集 */
    @GetMapping("/company/{companyId}/event/{eventId}/edit")
    public String editForm(@PathVariable long companyId, @PathVariable long eventId, Model model) {
        eventService.find(userContext.getUserId(), companyId, eventId);
        model.addAttribute("pageTitle", "予定を編集");
        model.addAttribute("backUrl", "/company/" + companyId + "/" + eventId);
        model.addAttribute("companyId", companyId);
        model.addAttribute("eventId", eventId);
        model.addAttribute("mode", "edit");
        return "event/form";
    }

    /** GET /company/{companyId}/{eventId} : 予定詳細 */
    @GetMapping("/company/{companyId}/{eventId}")
    public String detail(@PathVariable long companyId, @PathVariable long eventId, Model model) {
        eventService.find(userContext.getUserId(), companyId, eventId);
        model.addAttribute("backUrl", "/company/" + companyId);
        model.addAttribute("companyId", companyId);
        model.addAttribute("eventId", eventId);
        return "event/detail";
    }
}
