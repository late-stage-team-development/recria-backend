package com.example.recria.service;

import com.example.recria.dto.EventResponse;
import com.example.recria.dto.HomeResponse;
import com.example.recria.dto.HomeWeek;
import com.example.recria.entity.Company;
import com.example.recria.entity.Event;
import com.example.recria.entity.Reflection;
import com.example.recria.repository.CompanyRepository;
import com.example.recria.repository.EventRepository;
import com.example.recria.repository.ReflectionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class HomeServiceTest {
    static final Long USER_ID = 1L;
    static final ZoneOffset JST = ZoneOffset.ofHours(9);
    /** 現在時刻：2026/11/20 12:00（日本時間） */
    static final OffsetDateTime NOW = OffsetDateTime.of(2026, 11, 20, 12, 0, 0, 0, JST);
    static final OffsetDateTime TODAY = OffsetDateTime.of(2026, 11, 20, 0, 0, 0, 0, JST);

    @Mock
    CompanyRepository companyRepository;
    @Mock
    EventRepository eventRepository;
    @Mock
    ReflectionRepository reflectionRepository;

    HomeService homeService;

    @BeforeEach
    void setUp() {
        // サーバーのタイムゾーンがUTCでも日本時間で「当日」を判定することを確かめるため、UTCの時計を渡す
        Clock clock = Clock.fixed(NOW.toInstant(), ZoneId.of("UTC"));
        homeService = new HomeService(companyRepository, eventRepository, reflectionRepository, clock);
        Company company = new Company();
        company.setCompanyId(10L);
        company.setCompanyName("A社");
        when(companyRepository.findAll(USER_ID)).thenReturn(List.of(company));
        when(eventRepository.findByCompanyId(10L)).thenReturn(List.of());
        when(eventRepository.findByPeriod(anyLong(), any(), any())).thenReturn(List.of());
        when(reflectionRepository.findByEventId(anyLong())).thenReturn(Optional.empty());
    }

    static Event event(Long id, OffsetDateTime startAt, String tag, OffsetDateTime notifyAt) {
        Event event = new Event();
        event.setEventId(id);
        event.setCompanyId(10L);
        event.setEventName("予定" + id);
        event.setStartAt(startAt);
        event.setEventTag(tag);
        event.setNotifyAt(notifyAt);
        return event;
    }

    @Test
    void upcoming_当日0時から14日後0時までを日本時間で取得し開始日時順に並べる() {
        Event yesterdayStart = event(1L, TODAY.minusHours(2), null, null);
        Event later = event(2L, TODAY.plusDays(13).plusHours(23), null, null);
        Event todayMorning = event(3L, TODAY.plusHours(9), null, null);
        when(eventRepository.findByPeriod(USER_ID, TODAY, TODAY.plusDays(14)))
                .thenReturn(List.of(yesterdayStart, later, todayMorning));

        HomeResponse home = homeService.getHome(USER_ID);

        verify(eventRepository).findByPeriod(USER_ID, TODAY, TODAY.plusDays(14));
        assertThat(home.getUpcomingEvents()).extracting(EventResponse::getEventId).containsExactly(3L, 2L);
        assertThat(home.getUpcomingEvents().get(0).getCompanyName()).isEqualTo("A社");
    }

    @Test
    void notifications_通知日時を過ぎて開始前の予定だけを返す() {
        Event target = event(1L, NOW.plusDays(3), null, NOW.minusHours(1));
        Event notifyJustNow = event(2L, NOW.plusDays(1), null, NOW);
        Event notYet = event(3L, NOW.plusDays(5), null, NOW.plusDays(2));
        Event alreadyStarted = event(4L, NOW.minusHours(1), null, NOW.minusDays(3));
        Event noNotify = event(5L, NOW.plusDays(1), null, null);
        when(eventRepository.findByCompanyId(10L))
                .thenReturn(List.of(target, notifyJustNow, notYet, alreadyStarted, noNotify));

        HomeResponse home = homeService.getHome(USER_ID);

        assertThat(home.getNotifications()).extracting(EventResponse::getEventId).containsExactly(2L, 1L);
    }

    @Test
    void unreflected_開始を過ぎた面接で振り返りが無いものだけを返す() {
        Event target = event(1L, NOW.minusDays(1), "面接", null);
        Event reflected = event(2L, NOW.minusDays(2), "面接", null);
        Event otherTag = event(3L, NOW.minusDays(1), "説明会", null);
        Event future = event(4L, NOW.plusDays(1), "面接", null);
        when(eventRepository.findByCompanyId(10L)).thenReturn(List.of(target, reflected, otherTag, future));
        when(reflectionRepository.findByEventId(2L)).thenReturn(Optional.of(new Reflection()));

        HomeResponse home = homeService.getHome(USER_ID);

        assertThat(home.getUnreflectedEvents()).extracting(EventResponse::getEventId).containsExactly(1L);
    }

    @Test
    void today_UTCの時計でも日本時間の日付を返す() {
        // 2026/11/20 08:00 JST = 2026/11/19 23:00 UTC
        Clock clock = Clock.fixed(OffsetDateTime.of(2026, 11, 20, 8, 0, 0, 0, JST).toInstant(), ZoneId.of("UTC"));
        homeService = new HomeService(companyRepository, eventRepository, reflectionRepository, clock);

        assertThat(homeService.getHome(USER_ID).getToday()).isEqualTo(LocalDate.of(2026, 11, 20));
    }

    @Test
    void weeks_今日から7日ごとに1週目と2週目に分け予定のない週は含めない() {
        Event firstDay = event(1L, TODAY.plusHours(10), null, null);
        Event firstWeekLast = event(2L, TODAY.plusDays(6).plusHours(23), null, null);
        Event secondWeekFirst = event(3L, TODAY.plusDays(7).plusHours(9), null, null);
        when(eventRepository.findByPeriod(USER_ID, TODAY, TODAY.plusDays(14)))
                .thenReturn(List.of(firstDay, firstWeekLast, secondWeekFirst));

        List<HomeWeek> weeks = homeService.getHome(USER_ID).getWeeks();

        assertThat(weeks).hasSize(2);
        assertThat(weeks.get(0).getNumber()).isEqualTo(1);
        assertThat(weeks.get(0).getFrom()).isEqualTo(LocalDate.of(2026, 11, 20));
        assertThat(weeks.get(0).getTo()).isEqualTo(LocalDate.of(2026, 11, 26));
        assertThat(weeks.get(0).getEvents()).extracting(EventResponse::getEventId).containsExactly(1L, 2L);
        assertThat(weeks.get(1).getNumber()).isEqualTo(2);
        assertThat(weeks.get(1).getFrom()).isEqualTo(LocalDate.of(2026, 11, 27));
        assertThat(weeks.get(1).getEvents()).extracting(EventResponse::getEventId).containsExactly(3L);
    }

    @Test
    void weeks_2週目だけに予定があれば2週目だけを返す() {
        when(eventRepository.findByPeriod(USER_ID, TODAY, TODAY.plusDays(14)))
                .thenReturn(List.of(event(1L, TODAY.plusDays(10), null, null)));

        List<HomeWeek> weeks = homeService.getHome(USER_ID).getWeeks();

        assertThat(weeks).extracting(HomeWeek::getNumber).containsExactly(2);
    }

    @Test
    void deadlineDaysLeft_ES締切で残り3日以内のものだけ残り日数を返す() {
        Event today = event(1L, TODAY.plusHours(23).plusMinutes(59), "ES締切", null);
        Event threeDays = event(2L, TODAY.plusDays(3).plusHours(23), "ES締切", null);
        Event fourDays = event(3L, TODAY.plusDays(4), "ES締切", null);
        Event interview = event(4L, TODAY.plusDays(1), "面接", null);
        when(eventRepository.findByPeriod(USER_ID, TODAY, TODAY.plusDays(14)))
                .thenReturn(List.of(today, threeDays, fourDays, interview));

        HomeResponse home = homeService.getHome(USER_ID);

        assertThat(home.getDeadlineDaysLeft()).containsExactly(
                org.assertj.core.api.Assertions.entry(1L, 0L),
                org.assertj.core.api.Assertions.entry(2L, 3L));
    }

    @Test
    void 予定が無ければすべて空リスト() {
        HomeResponse home = homeService.getHome(USER_ID);

        assertThat(home.getUpcomingEvents()).isEmpty();
        assertThat(home.getNotifications()).isEmpty();
        assertThat(home.getUnreflectedEvents()).isEmpty();
        assertThat(home.getWeeks()).isEmpty();
        assertThat(home.getDeadlineDaysLeft()).isEmpty();
    }
}
