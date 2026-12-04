package com.example.recria.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class CompanySearchRequest {
    @Size(max = 100)
    private String keyword;

    /** 選考状況での絞り込み（空ならすべて）。キーワードとの AND 条件。 */
    @Pattern(regexp = CompanyOptions.STATUS_PATTERN)
    private String status;

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
