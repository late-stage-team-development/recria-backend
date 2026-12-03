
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
}
