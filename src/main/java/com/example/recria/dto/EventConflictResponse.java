package com.example.recria.dto;

import java.util.List;

/** 予定の重複確認結果。 */
public class EventConflictResponse {
    private boolean hasConflict;
    private String message;
    private List<EventResponse> conflicts;

    public EventConflictResponse() {
    }

    public EventConflictResponse(boolean hasConflict, String message, List<EventResponse> conflicts) {
        this.hasConflict = hasConflict;
        this.message = message;
        this.conflicts = conflicts;
    }

    public boolean isHasConflict() {
        return hasConflict;
    }

    public void setHasConflict(boolean hasConflict) {
        this.hasConflict = hasConflict;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public List<EventResponse> getConflicts() {
        return conflicts;
    }

    public void setConflicts(List<EventResponse> conflicts) {
        this.conflicts = conflicts;
    }
}
