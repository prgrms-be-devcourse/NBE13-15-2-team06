package com.kdt.fridge.histories.controller;

import com.kdt.fridge.global.response.ApiResponse;
import com.kdt.fridge.histories.dto.HistoryListResponse;
import com.kdt.fridge.histories.service.IngredientHistoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/groups")
@RequiredArgsConstructor
@Tag(name = "History", description = "냉장고 변경 이력")
public class IngredientHistoryController {

    private final IngredientHistoryService ingredientHistoryService;

    // 냉장고의 변경 이력 조회 (구성원만)
    @Operation(summary = "냉장고 변경 이력 조회", description = "냉장고 내 모든 식재료의 변경 이력을 최신순으로 조회. 구성원만 가능")
    @GetMapping("/{groupId}/histories")
    public ApiResponse<HistoryListResponse> getHistories(@AuthenticationPrincipal Long userId,
                                                         @PathVariable Long groupId,
                                                         @RequestParam(defaultValue = "0") int page,
                                                         @RequestParam(defaultValue = "20") int size) {
        HistoryListResponse response = ingredientHistoryService.getHistories(userId, groupId, page, size);
        return ApiResponse.of(HttpStatus.OK, "변경 이력을 조회했습니다", response);
    }
}