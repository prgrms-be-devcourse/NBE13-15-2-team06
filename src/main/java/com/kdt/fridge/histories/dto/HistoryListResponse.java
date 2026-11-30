package com.kdt.fridge.histories.dto;

import java.util.List;

// 이력 한 페이지. 전체 건수는 세지 않고 다음 페이지가 있는지만 알려준다.
public record HistoryListResponse(
        List<IngredientHistoryResponse> content,
        boolean hasNext
) {
}
