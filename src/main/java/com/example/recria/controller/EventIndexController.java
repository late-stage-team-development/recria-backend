package com.example.recria.controller;

import com.example.recria.dev.DevelopmentUserContext;
import com.example.recria.service.EventService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.YearMonth;
import java.time.ZoneId;
import java.time.OffsetDateTime;
import java.util.Locale;

/** /event の予定一覧ページを表示する Controller。 */
@Controller
public class EventIndexController {
    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");

    private final EventService eventService;
    private final DevelopmentUserContext userContext;

    public EventIndexController(EventService eventService, DevelopmentUserContext userContext) {
        this.eventService = eventService;
        this.userContext = userContext;
    }

    /** 指定月（省略時は今月）の予定一覧。 */
    @GetMapping("/event")
    public String index(@RequestParam(required = false) String month, Model model) {
        YearMonth selectedMonth;
        try {
            selectedMonth = (month == null || month.isBlank())
                    ? YearMonth.now(TOKYO)
                    : YearMonth.parse(month);
        } catch (RuntimeException ex) {
            selectedMonth = YearMonth.now(TOKYO);
        }

        OffsetDateTime from = selectedMonth.atDay(1).atStartOfDay(TOKYO).toOffsetDateTime();
        OffsetDateTime to = selectedMonth.plusMonths(1).atDay(1).atStartOfDay(TOKYO).toOffsetDateTime();

        model.addAttribute("events", eventService.period(userContext.getUserId(), from, to));
        model.addAttribute("selectedMonth", selectedMonth);
        model.addAttribute("previousMonth", selectedMonth.minusMonths(1));
        model.addAttribute("nextMonth", selectedMonth.plusMonths(1));
        model.addAttribute("monthLabel", String.format(Locale.JAPANESE, "%d年%d月", selectedMonth.getYear(), selectedMonth.getMonthValue()));
        return "event/list";
    }
}
