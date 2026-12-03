package com.example.recria.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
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
    void delete_本人の企業でなければ0を返す() {
        when(jdbcTemplate.update(anyString(), eq(99L), eq(1L))).thenReturn(0);
        CompanyRepository repository = new CompanyRepository(jdbcTemplate);

        assertThat(repository.delete(99L, 1L)).isZero();
    }
}
