package com.example.recria.service;

import com.example.recria.dto.EventResponse;
import com.example.recria.dto.HomeResponse;
import com.example.recria.dto.HomeWeek;
import com.example.recria.entity.Company;
import com.example.recria.entity.Event;
import com.example.recria.repository.CompanyRepository;
import com.example.recria.repository.EventRepository;
import com.example.recria.repository.ReflectionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** ホーム画面に表示する予定・通知・お知らせを集めるService。 */
@Service
public class HomeService {
    static final String INTERVIEW_TAG = "面接";
    static final int UPCOMING_DAYS = 14;
    static final int DAYS_PER_WEEK = 7;
    static final String DEADLINE_TAG = "ES締切";
    /** 「あと○日」を表示する残り日数の上限。 */
    static final int DEADLINE_ALERT_DAYS = 3;

    private final CompanyRepository companyRepository;
    private final EventRepository eventRepository;
    private final ReflectionRepository reflectionRepository;
    private final Clock clock;

    @Autowired
    public HomeService(CompanyRepository companyRepository, EventRepository eventRepository,
                       ReflectionRepository reflectionRepository) {
        this(companyRepository, eventRepository, reflectionRepository, Clock.system(CompanyService.TOKYO));
    }

    HomeService(CompanyRepository companyRepository, EventRepository eventRepository,
                ReflectionRepository reflectionRepository, Clock clock) {
        this.companyRepository = companyRepository;
        this.eventRepository = eventRepository;
        this.reflectionRepository = reflectionRepository;
        this.clock = clock;
    }

    public HomeResponse getHome(Long userId) {
        ZonedDateTime now = ZonedDateTime.now(clock.withZone(CompanyService.TOKYO));
        OffsetDateTime nowOffset = now.toOffsetDateTime();
        OffsetDateTime todayStart = now.toLocalDate().atStartOfDay(CompanyService.TOKYO).toOffsetDateTime();

        List<Company> companies = companyRepository.findAll(userId);
        Map<Long, String> companyNames = companies.stream()
                .collect(Collectors.toMap(Company::getCompanyId, Company::getCompanyName));

        LocalDate today = now.toLocalDate();
        List<EventResponse> upcoming = toResponses(upcomingEvents(userId, todayStart), companyNames);

        HomeResponse response = new HomeResponse();
        response.setToday(today);
        response.setUpcomingEvents(upcoming);
        response.setWeeks(groupByWeek(upcoming, today));
        response.setDeadlineDaysLeft(deadlineDaysLeft(upcoming, today));

        // 通知・未振り返りは期間の上限/下限がないため、企業ごとに予定を取得して抽出する
        List<Event> allEvents = companies.stream()
                .flatMap(company -> eventRepository.findByCompanyId(company.getCompanyId()).stream())
                .toList();
        response.setNotifications(toResponses(notifications(allEvents, nowOffset), companyNames));
        response.setUnreflectedEvents(toResponses(unreflectedInterviews(allEvents, nowOffset), companyNames));
        return response;
    }

    /** 当日0:00〜14日後0:00（日本時間）に始まる予定。開始日時の早い順。 */
    private List<Event> upcomingEvents(Long userId, OffsetDateTime todayStart) {
        // findByPeriod は期間と重なる予定（前日開始で当日終了など）も返すため、開始日時で絞り込む
        return eventRepository.findByPeriod(todayStart, todayStart.plusDays(UPCOMING_DAYS), userId).stream()
                .filter(event -> !event.getStartAt().isBefore(todayStart))
                .sorted(Comparator.comparing(Event::getStartAt))
                .toList();
    }

    /** 通知日時を過ぎていて、まだ始まっていない予定。開始日時の早い順。 */
    private List<Event> notifications(List<Event> events, OffsetDateTime now) {
        return events.stream()
                .filter(event -> event.getNotifyAt() != null && !event.getNotifyAt().isAfter(now))
                .filter(event -> event.getStartAt().isAfter(now))
                .sorted(Comparator.comparing(Event::getStartAt))
                .toList();
    }

    /** 開始日時を過ぎた「面接」のうち、振り返りがまだ無いもの。開始日時の早い順。 */
    private List<Event> unreflectedInterviews(List<Event> events, OffsetDateTime now) {
        return events.stream()
                .filter(event -> INTERVIEW_TAG.equals(event.getEventTag()))
                .filter(event -> event.getStartAt().isBefore(now))
                .filter(event -> reflectionRepository.findByEventId(event.getEventId()).isEmpty())
                .sorted(Comparator.comparing(Event::getStartAt))
                .toList();
    }

    /** 今日から7日ごとに「1週目」「2週目」としてまとめる。予定のない週は含めない。 */
    static List<HomeWeek> groupByWeek(List<EventResponse> events, LocalDate today) {
        List<HomeWeek> weeks = new ArrayList<>();
        for (int i = 0; i < UPCOMING_DAYS / DAYS_PER_WEEK; i++) {
            LocalDate from = today.plusDays((long) i * DAYS_PER_WEEK);
            LocalDate to = from.plusDays(DAYS_PER_WEEK - 1);
            List<EventResponse> inWeek = events.stream()
                    .filter(event -> {
                        LocalDate date = event.getStartAt().toLocalDate();
                        return !date.isBefore(from) && !date.isAfter(to);
                    })
                    .toList();
            if (!inWeek.isEmpty()) {
                weeks.add(new HomeWeek(i + 1, from, to, inWeek));
            }
        }
        return weeks;
    }

    /** ES締切の予定のうち、締切日まで残り3日以内のものの残り日数（当日は0）。 */
    static Map<Long, Long> deadlineDaysLeft(List<EventResponse> events, LocalDate today) {
        Map<Long, Long> result = new LinkedHashMap<>();
        for (EventResponse event : events) {
            if (!DEADLINE_TAG.equals(event.getEventTag())) {
                continue;
            }
            long days = ChronoUnit.DAYS.between(today, event.getStartAt().toLocalDate());
            if (days >= 0 && days <= DEADLINE_ALERT_DAYS) {
                result.put(event.getEventId(), days);
            }
        }
        return result;
    }

    private static List<EventResponse> toResponses(List<Event> events, Map<Long, String> companyNames) {
        return events.stream()
                .map(event -> CompanyService.toEventResponse(event, companyNames.get(event.getCompanyId())))
                .toList();
    }
}
