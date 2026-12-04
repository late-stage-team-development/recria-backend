package com.example.recria.dto;

import java.time.LocalDate;
import java.util.List;

/** ホーム画面で「1週目」「2週目」ごとにまとめた予定。 */
public class HomeWeek {
    private int number;
    private LocalDate from;
    private LocalDate to;
    private List<EventResponse> events;

    public HomeWeek() {
    }

    public HomeWeek(int number, LocalDate from, LocalDate to, List<EventResponse> events) {
        this.number = number;
        this.from = from;
        this.to = to;
        this.events = events;
    }

    public int getNumber() { return number; }
    public void setNumber(int number) { this.number = number; }
    public LocalDate getFrom() { return from; }
    public void setFrom(LocalDate from) { this.from = from; }
    public LocalDate getTo() { return to; }
    public void setTo(LocalDate to) { this.to = to; }
    public List<EventResponse> getEvents() { return events; }
    public void setEvents(List<EventResponse> events) { this.events = events; }
}
