package com.kdt.fridge.notification.dto;

import java.util.List;

public record NotificationCursorResponse(
        List<NotificationResponse> content,
        Long nextCursor,
        boolean hasNext
) {}
