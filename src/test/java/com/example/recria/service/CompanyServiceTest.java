package com.example.recria.service;

import com.example.recria.dto.CompanyRegisterRequest;
import com.example.recria.dto.CompanyRequest;
import com.example.recria.dto.EventResponse;
import com.example.recria.dto.CompanyResponse;
import com.example.recria.dto.CompanySearchRequest;
import com.example.recria.entity.Company;
import com.example.recria.entity.Event;
import com.example.recria.repository.CompanyRepository;
import com.example.recria.repository.EventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompanyServiceTest {
    private static final Long USER_ID = 1L;

    @Mock
    CompanyRepository companyRepository;

    @Mock
    EventRepository eventRepository;

    CompanyService companyService;

    @BeforeEach
    void setUp() {
        companyService = new CompanyService(companyRepository, eventRepository);
    }

    static Event event(Long id, Long companyId, OffsetDateTime startAt, String tag) {
        Event event = new Event();
        event.setEventId(id);
        event.setCompanyId(companyId);
        event.setEventName("予定" + id);
        event.setStartAt(startAt);
        event.setEventTag(tag);
        return event;
    }

    static Company company(Long id, String name) {
        Company company = new Company();
        company.setCompanyId(id);
        company.setUserId(USER_ID);
        company.setCompanyName(name);
        company.setCompanyInfo("情報");
        company.setCompanyMemo("メモ");
        return company;
    }

    @Test
    void search_キーワードをそのままRepositoryに渡して結果を変換する() {
        CompanySearchRequest request = new CompanySearchRequest();
        request.setKeyword("テスト");
        when(companyRepository.findAll(USER_ID, "テスト", null)).thenReturn(List.of(company(10L, "テスト株式会社")));

        List<CompanyResponse> result = companyService.search(USER_ID, request);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getCompanyId()).isEqualTo(10L);
        assertThat(result.get(0).getCompanyName()).isEqualTo("テスト株式会社");
        assertThat(result.get(0).getCompanyInfo()).isEqualTo("情報");
    }

    @Test
    void search_これから始まる予定のうち最も近いものを次の予定にする() {
        // 現在時刻：2026/12/03 12:00（日本時間）
        OffsetDateTime now = OffsetDateTime.of(2026, 12, 3, 12, 0, 0, 0, ZoneOffset.ofHours(9));
        companyService = new CompanyService(companyRepository, eventRepository,
                java.time.Clock.fixed(now.toInstant(), java.time.ZoneId.of("UTC")));
        when(companyRepository.findAll(USER_ID, null, null)).thenReturn(List.of(company(1L, "A社"), company(2L, "B社")));
        when(eventRepository.findByCompanyId(1L)).thenReturn(List.of(
                event(11L, 1L, now.plusDays(5), "面接"),
                event(12L, 1L, now.minusDays(1), "面接"),
                event(13L, 1L, now.plusDays(2), "ES締切")));
        when(eventRepository.findByCompanyId(2L)).thenReturn(List.of(event(21L, 2L, now.minusHours(1), "説明会")));

        List<CompanyResponse> result = companyService.search(USER_ID, new CompanySearchRequest());

        assertThat(result.get(0).getNextEvent().getEventId()).isEqualTo(13L);
        assertThat(result.get(0).getNextEvent().getCompanyName()).isEqualTo("A社");
        assertThat(result.get(1).getNextEvent()).isNull();
    }

    @Test
    void search_キーワード未指定なら全件検索になる() {
        when(companyRepository.findAll(USER_ID, null, null)).thenReturn(List.of(company(1L, "A社"), company(2L, "B社")));

        List<CompanyResponse> result = companyService.search(USER_ID, new CompanySearchRequest());

        assertThat(result).extracting(CompanyResponse::getCompanyName).containsExactly("A社", "B社");
        verify(companyRepository).findAll(USER_ID, null, null);
    }

    @Test
    void getDetail_企業と予定一覧を日本時間で返す() {
        when(companyRepository.findByIdAndUserId(10L, USER_ID)).thenReturn(Optional.of(company(10L, "テスト株式会社")));
        OffsetDateTime utc = OffsetDateTime.of(2026, 12, 1, 1, 0, 0, 0, ZoneOffset.UTC);
        when(eventRepository.findByCompanyId(10L)).thenReturn(List.of(event(100L, 10L, utc, "面接")));

        CompanyResponse result = companyService.getDetail(USER_ID, 10L);

        assertThat(result.getCompanyName()).isEqualTo("テスト株式会社");
        assertThat(result.getEvents()).hasSize(1);
        assertThat(result.getEvents().get(0).getCompanyName()).isEqualTo("テスト株式会社");
        assertThat(result.getEvents().get(0).getStartAt().getOffset()).isEqualTo(ZoneOffset.ofHours(9));
        assertThat(result.getEvents().get(0).getStartAt().getHour()).isEqualTo(10);
    }

    @Test
    void search_選考状況で絞り込むときはキーワードとあわせてRepositoryに渡す() {
        CompanySearchRequest request = new CompanySearchRequest();
        request.setKeyword("テスト");
        request.setStatus("内定");
        Company company = company(10L, "テスト株式会社");
        company.setCompanyStatus("内定");
        company.setApplySource("リクナビ");
        when(companyRepository.findAll(USER_ID, "テスト", "内定")).thenReturn(List.of(company));

        List<CompanyResponse> result = companyService.search(USER_ID, request);

        assertThat(result.get(0).getCompanyStatus()).isEqualTo("内定");
        assertThat(result.get(0).getApplySource()).isEqualTo("リクナビ");
    }

    @Test
    void search_選考状況が空ならnullとして全件を対象にする() {
        CompanySearchRequest request = new CompanySearchRequest();
        request.setStatus("");
        when(companyRepository.findAll(USER_ID, null, null)).thenReturn(List.of());

        companyService.search(USER_ID, request);

        verify(companyRepository).findAll(USER_ID, null, null);
    }

    @Test
    void getDetail_開始日時を過ぎた予定を古い順に並べ最新を選考段階にする() {
        // 現在時刻：2026/12/03 12:00（日本時間）
        OffsetDateTime now = OffsetDateTime.of(2026, 12, 3, 12, 0, 0, 0, ZoneOffset.ofHours(9));
        companyService = new CompanyService(companyRepository, eventRepository,
                java.time.Clock.fixed(now.toInstant(), java.time.ZoneId.of("UTC")));
        when(companyRepository.findByIdAndUserId(10L, USER_ID)).thenReturn(Optional.of(company(10L, "テスト株式会社")));
        Event interview = event(2L, 10L, now.minusDays(1), "面接");
        interview.setEventName("一次面接");
        Event briefing = event(1L, 10L, now.minusDays(10), "説明会");
        briefing.setEventName("会社説明会");
        Event future = event(3L, 10L, now.plusDays(5), "面接");
        future.setEventName("二次面接");
        when(eventRepository.findByCompanyId(10L)).thenReturn(List.of(interview, future, briefing));

        CompanyResponse result = companyService.getDetail(USER_ID, 10L);

        assertThat(result.getSelectionHistory()).containsExactly("会社説明会", "一次面接");
        assertThat(result.getSelectionStage()).isEqualTo("一次面接");
    }

    @Test
    void getDetail_開始済みの予定がなければ選考段階はnull() {
        when(companyRepository.findByIdAndUserId(10L, USER_ID)).thenReturn(Optional.of(company(10L, "テスト株式会社")));
        when(eventRepository.findByCompanyId(10L)).thenReturn(List.of(
                event(1L, 10L, OffsetDateTime.now().plusDays(3), "面接")));

        CompanyResponse result = companyService.getDetail(USER_ID, 10L);

        assertThat(result.getSelectionHistory()).isEmpty();
        assertThat(result.getSelectionStage()).isNull();
    }

    @Test
    void getDetail_他人の企業または存在しない企業は404() {
        when(companyRepository.findByIdAndUserId(99L, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> companyService.getDetail(USER_ID, 99L))
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> {
                    assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(e.getReason()).isEqualTo("企業情報が見つかりません");
                });
        verify(eventRepository, never()).findByCompanyId(anyLong());
    }

    @Test
    void hasDuplicateName_編集時は自分自身を除外し前後の空白を除いて判定する() {
        when(companyRepository.existsByUserIdAndCompanyName(USER_ID, "テスト株式会社", 10L)).thenReturn(true);

        assertThat(companyService.hasDuplicateName(USER_ID, "  テスト株式会社 ", 10L)).isTrue();
    }

    @Test
    void update_user_idを条件に含めて更新する() {
        CompanyRequest request = new CompanyRequest();
        request.setCompanyName(" 新社名 ");
        request.setCompanyInfo("新情報");
        when(companyRepository.update(any())).thenReturn(1);

        companyService.update(USER_ID, 10L, request);

        ArgumentCaptor<Company> captor = ArgumentCaptor.forClass(Company.class);
        verify(companyRepository).update(captor.capture());
        assertThat(captor.getValue().getCompanyId()).isEqualTo(10L);
        assertThat(captor.getValue().getUserId()).isEqualTo(USER_ID);
        assertThat(captor.getValue().getCompanyName()).isEqualTo("新社名");
        assertThat(captor.getValue().getCompanyInfo()).isEqualTo("新情報");
    }

    @Test
    void update_選考状況と応募元を保存し空はnullにする() {
        CompanyRequest request = new CompanyRequest();
        request.setCompanyName("新社名");
        request.setCompanyStatus("お見送り");
        request.setApplySource("");
        when(companyRepository.update(any())).thenReturn(1);

        companyService.update(USER_ID, 10L, request);

        ArgumentCaptor<Company> captor = ArgumentCaptor.forClass(Company.class);
        verify(companyRepository).update(captor.capture());
        assertThat(captor.getValue().getCompanyStatus()).isEqualTo("お見送り");
        assertThat(captor.getValue().getApplySource()).isNull();
    }

    @Test
    void update_更新件数0なら404() {
        CompanyRequest request = new CompanyRequest();
        request.setCompanyName("新社名");
        when(companyRepository.update(any())).thenReturn(0);

        assertThatThrownBy(() -> companyService.update(USER_ID, 10L, request))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("企業情報が見つかりません");
    }

    @Test
    void delete_user_idを条件に含めて削除する() {
        when(companyRepository.delete(10L, USER_ID)).thenReturn(1);

        companyService.delete(USER_ID, 10L);

        verify(companyRepository).delete(10L, USER_ID);
    }

    @Test
    void delete_削除件数0なら404() {
        when(companyRepository.delete(99L, USER_ID)).thenReturn(0);

        assertThatThrownBy(() -> companyService.delete(USER_ID, 99L))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("企業情報が見つかりません");
    }

    @Test
    void getForEdit_現在の値を初期値にする() {
        Company company = company(10L, "テスト株式会社");
        company.setCompanyStatus("選考中");
        company.setApplySource("マイナビ");
        when(companyRepository.findByIdAndUserId(10L, USER_ID)).thenReturn(Optional.of(company));

        CompanyRequest form = companyService.getForEdit(USER_ID, 10L);

        assertThat(form.getCompanyName()).isEqualTo("テスト株式会社");
        assertThat(form.getCompanyMemo()).isEqualTo("メモ");
        assertThat(form.getCompanyStatus()).isEqualTo("選考中");
        assertThat(form.getApplySource()).isEqualTo("マイナビ");
    }

    @Test
    void register_企業を保存したIDで最初の予定を保存する() {
        CompanyRegisterRequest request = new CompanyRegisterRequest();
        request.setCompanyName(" 新規株式会社 ");
        request.setCompanyInfo("情報");
        request.setEventName("説明会");
        OffsetDateTime start = OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.ofHours(9));
        request.setStartAt(start);
        request.setEndAt(start.plusHours(1));
        request.setEventTag("");
        when(companyRepository.create(any())).thenReturn(30L);

        Long companyId = companyService.register(USER_ID, request);

        assertThat(companyId).isEqualTo(30L);
        ArgumentCaptor<Company> companyCaptor = ArgumentCaptor.forClass(Company.class);
        ArgumentCaptor<Event> eventCaptor = ArgumentCaptor.forClass(Event.class);
        InOrder order = inOrder(companyRepository, eventRepository);
        order.verify(companyRepository).create(companyCaptor.capture());
        order.verify(eventRepository).create(eventCaptor.capture());
        assertThat(companyCaptor.getValue().getUserId()).isEqualTo(USER_ID);
        assertThat(companyCaptor.getValue().getCompanyName()).isEqualTo("新規株式会社");
        assertThat(eventCaptor.getValue().getCompanyId()).isEqualTo(30L);
        assertThat(eventCaptor.getValue().getEventName()).isEqualTo("説明会");
        assertThat(eventCaptor.getValue().getStartAt()).isEqualTo(start);
        assertThat(eventCaptor.getValue().getEventTag()).isNull();
    }

    @Test
    void register_選考状況と応募元も保存する() {
        CompanyRegisterRequest request = new CompanyRegisterRequest();
        request.setCompanyName("新規株式会社");
        request.setEventName("説明会");
        request.setStartAt(OffsetDateTime.of(2026, 12, 20, 10, 0, 0, 0, ZoneOffset.ofHours(9)));
        request.setCompanyStatus("選考中");
        request.setApplySource("OfferBox");
        when(companyRepository.create(any())).thenReturn(30L);

        companyService.register(USER_ID, request);

        ArgumentCaptor<Company> captor = ArgumentCaptor.forClass(Company.class);
        verify(companyRepository).create(captor.capture());
        assertThat(captor.getValue().getCompanyStatus()).isEqualTo("選考中");
        assertThat(captor.getValue().getApplySource()).isEqualTo("OfferBox");
    }

    @Test
    void register_Transactionalが付いている() throws Exception {
        assertThat(CompanyService.class.getMethod("register", Long.class, CompanyRegisterRequest.class)
                .isAnnotationPresent(org.springframework.transaction.annotation.Transactional.class)).isTrue();
    }

    @Test
    void findOverlaps_重なる予定に企業名を付けて返す() {
        OffsetDateTime start = OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.ofHours(9));
        when(eventRepository.findOverlaps(USER_ID, start, null, null)).thenReturn(List.of(event(7L, 2L, start, "面接")));
        when(companyRepository.findAll(USER_ID)).thenReturn(List.of(company(2L, "B社")));

        List<EventResponse> result = companyService.findOverlaps(USER_ID, start, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getCompanyName()).isEqualTo("B社");
    }

    @Test
    void findOverlaps_重なりがなければ企業一覧を取得しない() {
        OffsetDateTime start = OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.ofHours(9));
        when(eventRepository.findOverlaps(USER_ID, start, null, null)).thenReturn(List.of());

        assertThat(companyService.findOverlaps(USER_ID, start, null)).isEmpty();
        verify(companyRepository, never()).findAll(USER_ID);
    }
}
