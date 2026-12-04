package com.example.recria.controller;

import com.example.recria.dto.CompanyRegisterRequest;
import com.example.recria.dto.CompanyRequest;
import com.example.recria.dto.CompanyResponse;
import com.example.recria.dto.EventResponse;
import com.example.recria.config.DevelopmentSecurityConfig;
import com.example.recria.dev.DevelopmentUserContext;
import com.example.recria.service.CompanyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(CompanyController.class)
// 実際のアプリと同じく、開発用のセキュリティ設定（認証なし・CSRF無効）で動かす
@Import(DevelopmentSecurityConfig.class)
class CompanyControllerTest {
    static final Long USER_ID = 1L;

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    CompanyService companyService;

    @MockitoBean
    DevelopmentUserContext userContext;

    // RecriaApplication の接続確認用 CommandLineRunner が要求するため
    @MockitoBean
    JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        when(userContext.getUserId()).thenReturn(USER_ID);
    }

    static CompanyResponse company(Long id, String name) {
        CompanyResponse response = new CompanyResponse();
        response.setCompanyId(id);
        response.setCompanyName(name);
        return response;
    }

    @Test
    void list_企業一覧を表示する() throws Exception {
        when(companyService.search(eq(USER_ID), any())).thenReturn(List.of(company(5L, "テスト株式会社")));

        mockMvc.perform(get("/company"))
                .andExpect(status().isOk())
                .andExpect(view().name("company/list"))
                .andExpect(content().string(containsString("テスト株式会社")))
                .andExpect(content().string(containsString("/company/5")))
                .andExpect(content().string(containsString("登録企業・1社")))
                .andExpect(content().string(containsString("これからの予定はありません")))
                .andExpect(content().string(not(containsString("検索語をクリア"))));
    }

    @Test
    void list_企業を登録はJSが有効ならカードで開く() throws Exception {
        when(companyService.search(eq(USER_ID), any())).thenReturn(List.of(company(5L, "テスト株式会社")));

        mockMvc.perform(get("/company"))
                .andExpect(content().string(containsString("<a href=\"/register\" class=\"btn\"")))
                .andExpect(content().string(containsString("data-sheet-select=\"#company-form\"")))
                .andExpect(content().string(containsString("id=\"company-cards\"")));
    }

    @Test
    void list_pickがeventなら企業を選ぶと予定追加へ進む() throws Exception {
        when(companyService.search(eq(USER_ID), any())).thenReturn(List.of(company(5L, "テスト株式会社")));

        mockMvc.perform(get("/company").param("pick", "event"))
                .andExpect(content().string(containsString("予定を追加する企業")))
                .andExpect(content().string(containsString("href=\"/company/5/event\"")))
                .andExpect(content().string(containsString("name=\"pick\" value=\"event\"")))
                .andExpect(content().string(not(containsString("<a href=\"/register\" class=\"btn\""))));
    }

    @Test
    void list_選考状況の絞り込みピルと企業カードの選考状況と応募元を表示する() throws Exception {
        CompanyResponse company = company(5L, "テスト株式会社");
        company.setCompanyStatus("内定");
        company.setApplySource("リクナビ");
        when(companyService.search(eq(USER_ID), any())).thenReturn(List.of(company));

        mockMvc.perform(get("/company").param("status", "内定"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("選考状況で絞り込み")))
                .andExpect(content().string(containsString("data-autosubmit")))
                .andExpect(content().string(containsString("value=\"内定\" id=\"status2\" name=\"status\" checked=\"checked\"")))
                .andExpect(content().string(containsString("class=\"tag tag-dark\">内定</span>")))
                .andExpect(content().string(containsString("応募元：リクナビ")))
                .andExpect(content().string(containsString("検索結果・1社")));
        verify(companyService).search(eq(USER_ID), argThat(r -> "内定".equals(r.getStatus())));
    }

    @Test
    void list_選考状況が選択肢以外ならエラーを表示し検索しない() throws Exception {
        mockMvc.perform(get("/company").param("status", "合格"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("search", "status"))
                .andExpect(content().string(containsString("選考状況は一覧から選んで下さい")));
        verify(companyService, never()).search(any(), any());
    }

    @Test
    void list_選考状況と応募元が未設定ならピルと行を出さない() throws Exception {
        when(companyService.search(eq(USER_ID), any())).thenReturn(List.of(company(5L, "テスト株式会社")));

        mockMvc.perform(get("/company"))
                .andExpect(content().string(not(containsString("class=\"tag tag-dark\""))))
                .andExpect(content().string(not(containsString("応募元："))));
    }

    @Test
    void list_次の予定を1行で表示する() throws Exception {
        CompanyResponse company = company(5L, "テスト株式会社");
        EventResponse next = new EventResponse();
        next.setEventName("一次面接");
        next.setStartAt(OffsetDateTime.of(2026, 12, 8, 10, 0, 0, 0, ZoneOffset.ofHours(9)));
        company.setNextEvent(next);
        when(companyService.search(eq(USER_ID), any())).thenReturn(List.of(company));

        mockMvc.perform(get("/company"))
                .andExpect(content().string(containsString("次の予定：12/8")))
                .andExpect(content().string(containsString("一次面接")));
    }

    @Test
    void list_検索中はクリアボタンと検索結果の件数を表示する() throws Exception {
        when(companyService.search(eq(USER_ID), any())).thenReturn(List.of(company(5L, "テスト株式会社")));

        mockMvc.perform(get("/company").param("keyword", "テスト"))
                .andExpect(content().string(containsString("aria-label=\"検索語をクリア\"")))
                .andExpect(content().string(containsString("検索結果・1社")))
                .andExpect(content().string(containsString("role=\"search\"")));
    }

    @Test
    void list_検索結果0件なら該当なしメッセージを表示する() throws Exception {
        when(companyService.search(eq(USER_ID), any())).thenReturn(List.of());

        mockMvc.perform(get("/company").param("keyword", "存在しない"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("該当する企業がありません")));
    }

    @Test
    void list_キーワード100文字超はエラーを表示し検索しない() throws Exception {
        mockMvc.perform(get("/company").param("keyword", "あ".repeat(101)))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("search", "keyword"))
                .andExpect(content().string(containsString("検索キーワードは100文字以内で入力して下さい")))
                .andExpect(content().string(containsString("aria-describedby=\"keyword-error\"")))
                .andExpect(content().string(not(containsString("該当する企業がありません"))));
        verify(companyService, never()).search(any(), any());
    }

    @Test
    void list_想定外エラーは共通エラー画面を表示する() throws Exception {
        when(companyService.search(eq(USER_ID), any())).thenThrow(new IllegalStateException("db down"));

        mockMvc.perform(get("/company"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(containsString("エラーが発生しました。時間をおいて再度お試しください")));
    }

    @Test
    void detail_企業と予定一覧を表示する() throws Exception {
        CompanyResponse company = company(5L, "テスト株式会社");
        company.setCompanyInfo("IT企業");
        EventResponse event = new EventResponse();
        event.setEventId(50L);
        event.setCompanyId(5L);
        event.setEventName("一次面接");
        event.setEventTag("面接");
        event.setStartAt(OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.ofHours(9)));
        company.setEvents(List.of(event));
        when(companyService.getDetail(USER_ID, 5L)).thenReturn(company);

        mockMvc.perform(get("/company/5"))
                .andExpect(status().isOk())
                .andExpect(view().name("company/detail"))
                .andExpect(content().string(containsString("IT企業")))
                .andExpect(content().string(containsString("一次面接")))
                .andExpect(content().string(containsString("12/1（火）10:00")))
                .andExpect(content().string(containsString("関連する予定・1件")))
                .andExpect(content().string(containsString("href=\"/company/5/50\"")))
                .andExpect(content().string(containsString("href=\"/company/5/event\"")))
                .andExpect(content().string(containsString("/company/5/50/reflection")))
                .andExpect(content().string(containsString("自分のメモ")))
                .andExpect(content().string(containsString("data-sheet-src=\"/company/5/edit\"")));
    }

    @Test
    void detail_応募状況と選考段階と経過と応募元を表示する() throws Exception {
        CompanyResponse company = company(5L, "テスト株式会社");
        company.setCompanyStatus("選考中");
        company.setApplySource("マイナビ");
        company.setSelectionStage("一次面接");
        company.setSelectionHistory(List.of("会社説明会", "一次面接"));
        when(companyService.getDetail(USER_ID, 5L)).thenReturn(company);

        mockMvc.perform(get("/company/5"))
                .andExpect(content().string(containsString("応募状況・選考段階")))
                .andExpect(content().string(containsString("<span>選考中</span>")))
                .andExpect(content().string(containsString("<span>一次面接</span>")))
                .andExpect(content().string(containsString("会社説明会 → 一次面接")))
                .andExpect(content().string(containsString("応募元：マイナビ")));
    }

    @Test
    void detail_選考状況も開始済みの予定もなければ応募状況のブロックを出さない() throws Exception {
        CompanyResponse company = company(5L, "テスト株式会社");
        company.setSelectionHistory(List.of());
        when(companyService.getDetail(USER_ID, 5L)).thenReturn(company);

        mockMvc.perform(get("/company/5"))
                .andExpect(content().string(not(containsString("応募状況・選考段階"))))
                .andExpect(content().string(not(containsString("応募元："))));
    }

    @Test
    void detail_他人の企業や存在しない企業は404で企業情報が見つかりませんを表示する() throws Exception {
        when(companyService.getDetail(USER_ID, 99L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "企業情報が見つかりません"));

        mockMvc.perform(get("/company/99"))
                .andExpect(status().isNotFound())
                .andExpect(view().name("error/404"))
                .andExpect(content().string(containsString("企業情報が見つかりません")));
    }

    @Test
    void detail_数値でないIDも404() throws Exception {
        mockMvc.perform(get("/company/abc"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("企業情報が見つかりません")));
    }

    @Test
    void editForm_現在の値を表示する() throws Exception {
        CompanyRequest form = new CompanyRequest();
        form.setCompanyName("テスト株式会社");
        when(companyService.getForEdit(USER_ID, 5L)).thenReturn(form);

        mockMvc.perform(get("/company/5/edit"))
                .andExpect(status().isOk())
                .andExpect(view().name("company/edit"))
                .andExpect(content().string(containsString("value=\"テスト株式会社\"")))
                .andExpect(content().string(containsString("id=\"company-form\"")));
    }

    @Test
    void edit_成功したら詳細へリダイレクトし完了メッセージを渡す() throws Exception {
        when(companyService.hasDuplicateName(USER_ID, "新社名", 5L)).thenReturn(false);

        mockMvc.perform(post("/company/5/edit").with(csrf())
                        .param("companyName", "新社名").param("companyInfo", "情報"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/company/5"))
                .andExpect(flash().attribute("message", "企業情報を更新しました"));
        verify(companyService).update(eq(USER_ID), eq(5L), argThat(f -> "新社名".equals(f.getCompanyName())));
    }

    @Test
    void edit_選考状況と応募元をピルで選べ選択肢以外はエラーにする() throws Exception {
        mockMvc.perform(post("/company/5/edit").with(csrf())
                        .param("companyName", "社名").param("companyStatus", "合格").param("applySource", "リクナビ"))
                .andExpect(status().isOk())
                .andExpect(view().name("company/edit"))
                .andExpect(content().string(containsString("選考状況は一覧から選んで下さい")))
                .andExpect(content().string(containsString("name=\"companyStatus\"")))
                .andExpect(content().string(containsString("value=\"リクナビ\" id=\"applySource1\" name=\"applySource\" checked=\"checked\"")));
        verify(companyService, never()).update(any(), any(), any());
    }

    @Test
    void edit_入力エラーは項目ごとのメッセージを表示する() throws Exception {
        mockMvc.perform(post("/company/5/edit").with(csrf())
                        .param("companyName", "").param("companyInfo", "あ".repeat(1001)))
                .andExpect(status().isOk())
                .andExpect(view().name("company/edit"))
                .andExpect(content().string(containsString("会社名を入力して下さい")))
                .andExpect(content().string(containsString("会社情報は1000文字以内で入力して下さい")));
        verify(companyService, never()).update(any(), any(), any());
    }

    @Test
    void edit_同名企業があれば警告し保存しない() throws Exception {
        when(companyService.hasDuplicateName(USER_ID, "既存社名", 5L)).thenReturn(true);

        mockMvc.perform(post("/company/5/edit").with(csrf()).param("companyName", "既存社名"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("duplicateWarning", true))
                .andExpect(content().string(containsString("同じ名前の企業がすでに登録されています")))
                .andExpect(content().string(containsString("それでも保存する")));
        verify(companyService, never()).update(any(), any(), any());
    }

    @Test
    void edit_警告後にそれでも保存するを選ぶと保存する() throws Exception {
        mockMvc.perform(post("/company/5/edit").with(csrf())
                        .param("companyName", "既存社名").param("confirmDuplicate", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/company/5"));
        verify(companyService, never()).hasDuplicateName(any(), any(), any());
        verify(companyService).update(eq(USER_ID), eq(5L), any());
    }

    @Test
    void edit_他人の企業は404() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "企業情報が見つかりません"))
                .when(companyService).checkOwner(USER_ID, 99L);

        mockMvc.perform(post("/company/99/edit").with(csrf()).param("companyName", "社名"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("企業情報が見つかりません")));
        verify(companyService, never()).update(any(), any(), any());
    }

    @Test
    void delete_削除して一覧へリダイレクトしflashを表示する() throws Exception {
        mockMvc.perform(post("/company/5/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/company"))
                .andExpect(flash().attribute("message", "企業情報を削除しました"));
        verify(companyService).delete(USER_ID, 5L);
    }

    @Test
    void delete_他人の企業や存在しない企業は404() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "企業情報が見つかりません"))
                .when(companyService).delete(USER_ID, 99L);

        mockMvc.perform(post("/company/99/delete").with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("企業情報が見つかりません")));
    }

    @Test
    void delete_ログインなしでも開発用ユーザーIDで削除する() throws Exception {
        // 認証が入るまでは DevelopmentUserContext のユーザーIDを使う（CSRFも無効）
        when(userContext.getUserId()).thenReturn(7L);

        mockMvc.perform(post("/company/5/delete"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/company"));
        verify(companyService).delete(7L, 5L);
    }

    @Test
    void detail_その他の操作から削除の確認カードを開ける() throws Exception {
        CompanyResponse company = company(5L, "テスト株式会社");
        EventResponse event = new EventResponse();
        event.setEventId(50L);
        event.setEventName("一次面接");
        event.setStartAt(OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.ofHours(9)));
        company.setEvents(List.of(event));
        when(companyService.getDetail(USER_ID, 5L)).thenReturn(company);

        mockMvc.perform(get("/company/5"))
                .andExpect(status().isOk())
                // 「…」ボタンとカード
                .andExpect(content().string(containsString("aria-label=\"その他の操作\"")))
                .andExpect(content().string(containsString("data-sheet-open=\"company-actions\"")))
                .andExpect(content().string(containsString("<dialog id=\"company-actions\"")))
                .andExpect(content().string(containsString("data-sheet-view=\"confirm-delete\"")))
                // 削除の確認
                .andExpect(content().string(containsString("企業を削除しますか？")))
                .andExpect(content().string(containsString("関連する予定 1件")))
                .andExpect(content().string(containsString("この企業の予定と振り返りもすべて削除されます。元に戻せません。")))
                .andExpect(content().string(containsString("data-autofocus>キャンセル")))
                .andExpect(content().string(containsString("action=\"/company/5/delete\" method=\"post\"")))
                // JSが無効な場合の削除フォーム
                .andExpect(content().string(containsString("<noscript>")))
                // ブラウザの confirm() は使わない
                .andExpect(content().string(not(containsString("confirm("))));
    }

    static final String FUTURE =OffsetDateTime.now(ZoneOffset.ofHours(9)).plusDays(10)
            .withHour(10).withMinute(0).toLocalDateTime().toString().substring(0, 16);
    static final String FUTURE_END = FUTURE.substring(0, 11) + "11:00";

    org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder registerPost() {
        return post("/register").with(csrf())
                .param("companyName", "新規株式会社")
                .param("eventName", "一次面接")
                .param("eventTag", "面接")
                .param("startAt", FUTURE)
                .param("endAt", FUTURE_END);
    }

    @Test
    void registerForm_登録画面を表示する() throws Exception {
        mockMvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(view().name("company/register"))
                .andExpect(content().string(containsString("最初の予定")));
    }

    @Test
    void register_警告がなければ登録し詳細へリダイレクトする() throws Exception {
        when(companyService.findOverlaps(eq(USER_ID), any(), any())).thenReturn(List.of());
        when(companyService.register(eq(USER_ID), any())).thenReturn(30L);

        mockMvc.perform(registerPost())
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/company/30"))
                .andExpect(flash().attribute("message", "企業と予定を登録しました"));
        verify(companyService).register(eq(USER_ID), argThat((CompanyRegisterRequest f) ->
                f.getStartAt().getOffset().equals(ZoneOffset.ofHours(9))
                        && f.getStartAt().toLocalDateTime().toString().startsWith(FUTURE)));
    }

    @Test
    void register_同名企業があれば警告し登録しない() throws Exception {
        when(companyService.hasDuplicateName(USER_ID, "新規株式会社", null)).thenReturn(true);
        when(companyService.findOverlaps(eq(USER_ID), any(), any())).thenReturn(List.of());

        mockMvc.perform(registerPost())
                .andExpect(status().isOk())
                .andExpect(view().name("company/register"))
                .andExpect(content().string(containsString("同じ名前の企業がすでに登録されています")))
                .andExpect(content().string(containsString("それでも登録する")))
                .andExpect(content().string(containsString("value=\"" + FUTURE + "\"")));
        verify(companyService, never()).register(any(), any());
    }

    @Test
    void register_時間が重なる予定があれば警告し登録しない() throws Exception {
        EventResponse overlap = new EventResponse();
        overlap.setCompanyName("B社");
        overlap.setEventName("説明会");
        overlap.setStartAt(OffsetDateTime.of(2026, 12, 1, 10, 30, 0, 0, ZoneOffset.ofHours(9)));
        when(companyService.findOverlaps(eq(USER_ID), any(), any())).thenReturn(List.of(overlap));

        mockMvc.perform(registerPost())
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("次の予定と時間が重なっています")))
                .andExpect(content().string(containsString("B社：説明会")));
        verify(companyService, never()).register(any(), any());
    }

    @Test
    void register_それでも登録するを選ぶと警告判定せずに登録する() throws Exception {
        when(companyService.register(eq(USER_ID), any())).thenReturn(31L);

        mockMvc.perform(registerPost().param("confirmed", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/company/31"));
        verify(companyService, never()).hasDuplicateName(any(), any(), any());
        verify(companyService, never()).findOverlaps(any(), any(), any());
    }

    @Test
    void register_必須未入力は項目ごとのメッセージを表示する() throws Exception {
        mockMvc.perform(post("/register").with(csrf())
                        .param("companyName", "").param("eventName", "").param("startAt", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("会社名を入力して下さい")))
                .andExpect(content().string(containsString("予定名を入力して下さい")))
                .andExpect(content().string(containsString("日時を選択して下さい")))
                // エラーは入力欄と aria-describedby で結び付ける
                .andExpect(content().string(containsString("aria-describedby=\"companyName-error\"")))
                .andExpect(content().string(containsString("id=\"companyName-error\"")))
                .andExpect(content().string(containsString("aria-invalid=\"true\"")));
        verify(companyService, never()).register(any(), any());
    }

    @Test
    void register_過去日時と日時の前後関係のエラーを表示する() throws Exception {
        mockMvc.perform(post("/register").with(csrf())
                        .param("companyName", "A社").param("eventName", "面接")
                        .param("startAt", FUTURE)
                        .param("endAt", FUTURE.substring(0, 11) + "09:00")
                        .param("notifyAt", "2000-01-01T09:00"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("過去の日付は登録できません")))
                .andExpect(content().string(containsString("終了日時は開始日時以降に設定してください")));

        mockMvc.perform(post("/register").with(csrf())
                        .param("companyName", "A社").param("eventName", "面接")
                        .param("startAt", FUTURE)
                        .param("notifyAt", FUTURE_END))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("通知日時は予定日時より前に設定してください")));
        verify(companyService, never()).register(any(), any());
    }
}
