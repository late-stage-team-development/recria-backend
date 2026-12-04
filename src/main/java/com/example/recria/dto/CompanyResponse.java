
package com.example.recria.dto;

import java.util.List;

public class CompanyResponse {

    private Long companyId;
    private String companyName;
    private String companyInfo;
    private String companyMemo;
    private List<EventResponse> events;
    /** 一覧画面用：これから始まる予定のうち最も近いもの（なければ null）。 */
    private EventResponse nextEvent;
    private String companyStatus;
    private String applySource;
    /** 詳細画面用：開始日時を過ぎた予定のうち最新のものの予定名（選考段階）。なければ null。 */
    private String selectionStage;
    /** 詳細画面用：開始日時を過ぎた予定の予定名を古い順に並べたもの（選考の経過）。 */
    private List<String> selectionHistory;

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public String getCompanyInfo() {
        return companyInfo;
    }

    public void setCompanyInfo(String companyInfo) {
        this.companyInfo = companyInfo;
    }

    public String getCompanyMemo() {
        return companyMemo;
    }

    public void setCompanyMemo(String companyMemo) {
        this.companyMemo = companyMemo;
    }

    public List<EventResponse> getEvents() {
        return events;
    }

    public void setEvents(List<EventResponse> events) {
        this.events = events;
    }

    public EventResponse getNextEvent() {
        return nextEvent;
    }

    public void setNextEvent(EventResponse nextEvent) {
        this.nextEvent = nextEvent;
    }

    public String getCompanyStatus() {
        return companyStatus;
    }

    public void setCompanyStatus(String companyStatus) {
        this.companyStatus = companyStatus;
    }

    public String getApplySource() {
        return applySource;
    }

    public void setApplySource(String applySource) {
        this.applySource = applySource;
    }

    public String getSelectionStage() {
        return selectionStage;
    }

    public void setSelectionStage(String selectionStage) {
        this.selectionStage = selectionStage;
    }

    public List<String> getSelectionHistory() {
        return selectionHistory;
    }

    public void setSelectionHistory(List<String> selectionHistory) {
        this.selectionHistory = selectionHistory;
    }
}
