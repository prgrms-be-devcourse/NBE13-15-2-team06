package com.kdt.fridge.histories.dto;

import com.kdt.fridge.histories.entity.IngredientHistory;
import com.kdt.fridge.user.entity.User;

import java.time.LocalDateTime;

public record IngredientHistoryResponse(
        Long id,
        String ingredientName,
        Long userId,
        String nickname,
        String action,
        Long quantityChange,
        String detail,
        LocalDateTime createdAt
) {
    public static IngredientHistoryResponse from(IngredientHistory history){
        // 탈퇴한 사용자의 이력은 user_id가 NULL이다 (ON DELETE SET NULL)
        User user = history.getUser();
        return new IngredientHistoryResponse(
                history.getId(),
                history.getIngredient().getName(),
                user == null ? null : user.getId(),
                user == null ? null : user.getNickname(),
                history.getAction(),
                history.getQuantityChange(),
                history.getDetail(),
                history.getCreatedAt()
        );
    }
}
