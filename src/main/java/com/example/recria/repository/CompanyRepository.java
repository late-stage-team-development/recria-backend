package com.example.recria.repository;

import com.example.recria.entity.Company;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** companiesテーブルを操作するRepository。 */
@Repository
public class CompanyRepository {
    private static final String COLUMNS =
            "company_id, user_id, company_name, company_info, company_memo, company_status, apply_source, created_at, updated_at";
    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<Company> rowMapper = (rs, rowNum) -> {
        Company company = new Company();
        company.setCompanyId(rs.getLong("company_id"));
        company.setUserId(rs.getLong("user_id"));
        company.setCompanyName(rs.getString("company_name"));
        company.setCompanyInfo(rs.getString("company_info"));
        company.setCompanyMemo(rs.getString("company_memo"));
        company.setCompanyStatus(rs.getString("company_status"));
        company.setApplySource(rs.getString("apply_source"));
        company.setCreatedAt(rs.getObject("created_at", java.time.OffsetDateTime.class));
        company.setUpdatedAt(rs.getObject("updated_at", java.time.OffsetDateTime.class));
        return company;
    };

    public CompanyRepository(JdbcTemplate jdbcTemplate) { this.jdbcTemplate = jdbcTemplate; }

    /** ログインユーザーが登録した企業一覧を取得する。 */
    public List<Company> findAll(Long userId) {
        return jdbcTemplate.query("SELECT " + COLUMNS + " " +
                "FROM companies WHERE user_id = ? ORDER BY updated_at DESC", rowMapper, userId);
    }

    /** 企業名のキーワードで検索する。 */
    public List<Company> findAll(Long userId, String keyword) {
        return findAll(userId, keyword, null);
    }

    /** 企業名のキーワードと選考状況で絞り込む（AND 条件）。どちらも空なら全件。 */
    public List<Company> findAll(Long userId, String keyword, String status) {
        StringBuilder sql = new StringBuilder("SELECT " + COLUMNS + " FROM companies WHERE user_id = ?");
        List<Object> args = new ArrayList<>();
        args.add(userId);
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND company_name ILIKE ?");
            args.add("%" + keyword.trim() + "%");
        }
        if (status != null && !status.isBlank()) {
            sql.append(" AND company_status = ?");
            args.add(status);
        }
        sql.append(" ORDER BY updated_at DESC");
        return jdbcTemplate.query(sql.toString(), rowMapper, args.toArray());
    }

    /** 企業IDから企業を取得する。 */
    public Optional<Company> findById(Long companyId) {
        return jdbcTemplate.query("SELECT " + COLUMNS + " " +
                "FROM companies WHERE company_id = ?", rowMapper, companyId).stream().findFirst();
    }

    /** ログインユーザー本人の企業を企業IDで取得する。他人の企業は取得できない。 */
    public Optional<Company> findByIdAndUserId(Long companyId, Long userId) {
        return jdbcTemplate.query("SELECT " + COLUMNS + " " +
                "FROM companies WHERE company_id = ? AND user_id = ?", rowMapper, companyId, userId).stream().findFirst();
    }

    /**
     * 同じユーザー内に同名の企業があるか判定する。
     * 編集時は自分自身を除外するため excludeCompanyId を指定する（登録時は null）。
     */
    public boolean existsByUserIdAndCompanyName(Long userId, String companyName, Long excludeCompanyId) {
        String sql = "SELECT EXISTS (SELECT 1 FROM companies WHERE user_id = ? AND company_name = ?" +
                (excludeCompanyId == null ? "" : " AND company_id <> ?") + ")";
        Boolean exists = excludeCompanyId == null
                ? jdbcTemplate.queryForObject(sql, Boolean.class, userId, companyName)
                : jdbcTemplate.queryForObject(sql, Boolean.class, userId, companyName, excludeCompanyId);
        return Boolean.TRUE.equals(exists);
    }

    /** 企業を登録し、自動採番されたIDを返す。 */
    public Long create(Company company) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("INSERT INTO companies " +
                    "(user_id, company_name, company_info, company_memo, company_status, apply_source, created_at, updated_at) " +
                    "VALUES (?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", new String[] {"company_id"});
            ps.setLong(1, company.getUserId());
            ps.setString(2, company.getCompanyName());
            ps.setString(3, company.getCompanyInfo());
            ps.setString(4, company.getCompanyMemo());
            ps.setString(5, company.getCompanyStatus());
            ps.setString(6, company.getApplySource());
            return ps;
        }, keyHolder);
        return keyHolder.getKey() == null ? null : keyHolder.getKey().longValue();
    }

    /** 企業情報を更新する。所有者IDも条件に含める。 */
    public int update(Company company) {
        return jdbcTemplate.update("UPDATE companies SET company_name = ?, company_info = ?, company_memo = ?, " +
                        "company_status = ?, apply_source = ?, " +
                        "updated_at = CURRENT_TIMESTAMP WHERE company_id = ? AND user_id = ?",
                company.getCompanyName(), company.getCompanyInfo(), company.getCompanyMemo(),
                company.getCompanyStatus(), company.getApplySource(),
                company.getCompanyId(), company.getUserId());
    }

    /**
     * ログインユーザー本人の企業を、紐づく予定・振り返りごと削除する。
     * 外部キーに ON DELETE CASCADE が無いため、reflections → events → companies の順に消す。
     * どのSQLも companies.user_id を条件に含め、他人のデータを消さないようにする。
     * 呼び出し側でトランザクションを張ること。
     *
     * @return 削除した企業の件数（本人の企業でなければ0）
     */
    public int delete(Long companyId, Long userId) {
        jdbcTemplate.update("DELETE FROM reflections WHERE event_id IN (" +
                "SELECT e.event_id FROM events e JOIN companies c ON c.company_id = e.company_id " +
                "WHERE c.company_id = ? AND c.user_id = ?)", companyId, userId);
        jdbcTemplate.update("DELETE FROM events WHERE company_id IN (" +
                "SELECT c.company_id FROM companies c WHERE c.company_id = ? AND c.user_id = ?)", companyId, userId);
        return jdbcTemplate.update("DELETE FROM companies WHERE company_id = ? AND user_id = ?", companyId, userId);
    }
}

