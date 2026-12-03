package com.example.recria.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public class HomeResponse {
    private List<EventResponse> upcomingEvents;
    private List<EventResponse> notifications;
    private List<EventResponse> unreflectedEvents;
    /** 今日の日付（日本時間）。 */
    private LocalDate today;
    /** 直近2週間の予定を週ごとにまとめたもの。予定がない週は含めない。 */
    private List<HomeWeek> weeks;
    /** ES締切の予定のうち残り3日以内のもの（予定ID → 残り日数。当日は0）。 */
    private Map<Long, Long> deadlineDaysLeft;

    public List<EventResponse> getUpcomingEvents() { return upcomingEvents; }
    public void setUpcomingEvents(List<EventResponse> upcomingEvents) { this.upcomingEvents = upcomingEvents; }
    public List<EventResponse> getNotifications() { return notifications; }
    public void setNotifications(List<EventResponse> notifications) { this.notifications = notifications; }
    public List<EventResponse> getUnreflectedEvents() { return unreflectedEvents; }
    public void setUnreflectedEvents(List<EventResponse> unreflectedEvents) { this.unreflectedEvents = unreflectedEvents; }
    public LocalDate getToday() { return today; }
    public void setToday(LocalDate today) { this.today = today; }
    public List<HomeWeek> getWeeks() { return weeks; }
    public void setWeeks(List<HomeWeek> weeks) { this.weeks = weeks; }
    public Map<Long, Long> getDeadlineDaysLeft() { return deadlineDaysLeft; }
    public void setDeadlineDaysLeft(Map<Long, Long> deadlineDaysLeft) { this.deadlineDaysLeft = deadlineDaysLeft; }
}
