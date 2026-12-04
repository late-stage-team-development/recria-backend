package com.example.recria.dev;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class DevelopmentUserContext {

    private final Long userId;

    public DevelopmentUserContext(
            @Value("${app.dev.user-id:1}") Long userId) {
        this.userId = userId;
    }

    public Long getUserId() {
        return userId;
    }
}

