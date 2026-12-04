package com.example.recria.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.example.recria.entity.Company;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompanyRepositoryTest {

    @Mock
    JdbcTemplate jdbcTemplate;

    @Test
    void delete_振り返り_予定_企業の順にuser_idを条件に含めて削除する() {
        when(jdbcTemplate.update(anyString(), eq(10L), eq(1L))).thenReturn(2, 3, 1);
        CompanyRepository repository = new CompanyRepository(jdbcTemplate);

        int deleted = repository.delete(10L, 1L);

        assertThat(deleted).isEqualTo(1);
        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        InOrder order = inOrder(jdbcTemplate);
        order.verify(jdbcTemplate, times(3)).update(sql.capture(), eq(10L), eq(1L));
        List<String> statements = sql.getAllValues();
        assertThat(statements.get(0)).startsWith("DELETE FROM reflections");
        assertThat(statements.get(1)).startsWith("DELETE FROM events");
        assertThat(statements.get(2)).startsWith("DELETE FROM companies");
        assertThat(statements).allSatisfy(s -> assertThat(s).contains("user_id = ?"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void findAll_キーワードと選考状況をAND条件で絞り込む() {
        CompanyRepository repository = new CompanyRepository(jdbcTemplate);

        repository.findAll(1L, " テスト ", "内定");

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).query(sql.capture(), any(RowMapper.class), args.capture());
        assertThat(sql.getValue()).contains("user_id = ?", "company_name ILIKE ?", "AND company_status = ?",
                "company_status", "apply_source");
        assertThat(args.getValue()).containsExactly(1L, "%テスト%", "内定");
    }

    @Test
    @SuppressWarnings("unchecked")
    void findAll_選考状況が空なら条件に含めない() {
        CompanyRepository repository = new CompanyRepository(jdbcTemplate);

        repository.findAll(1L, null, "");

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).query(sql.capture(), any(RowMapper.class), args.capture());
        assertThat(sql.getValue()).doesNotContain("company_status = ?").doesNotContain("ILIKE");
        assertThat(args.getValue()).containsExactly(1L);
    }

    @Test
    void update_選考状況と応募元も更新しuser_idを条件に含める() {
        CompanyRepository repository = new CompanyRepository(jdbcTemplate);
        Company company = new Company();
        company.setCompanyId(10L);
        company.setUserId(1L);
        company.setCompanyName("社名");
        company.setCompanyStatus("内定");
        company.setApplySource("その他");

        repository.update(company);

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).update(sql.capture(), eq("社名"), isNull(), isNull(), eq("内定"), eq("その他"), eq(10L), eq(1L));
        assertThat(sql.getValue()).contains("company_status = ?", "apply_source = ?", "WHERE company_id = ? AND user_id = ?");
    }

    @Test
    void delete_本人の企業でなければ0を返す() {
        when(jdbcTemplate.update(anyString(), eq(99L), eq(1L))).thenReturn(0);
        CompanyRepository repository = new CompanyRepository(jdbcTemplate);

        assertThat(repository.delete(99L, 1L)).isZero();
    }
}
