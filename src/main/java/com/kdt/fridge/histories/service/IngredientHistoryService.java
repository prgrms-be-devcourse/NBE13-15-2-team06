package com.kdt.fridge.histories.service;

import com.kdt.fridge.global.exception.BusinessException;
import com.kdt.fridge.global.exception.ErrorCode;
import com.kdt.fridge.groupmember.repository.FridgeMemberRepository;
import com.kdt.fridge.histories.dto.IngredientHistoryResponse;
import com.kdt.fridge.histories.entity.IngredientHistory;
import com.kdt.fridge.histories.repository.IngredientHistoryRepository;
import com.kdt.fridge.ingredient.entity.Ingredient;
import com.kdt.fridge.user.entity.User;
import com.kdt.fridge.histories.dto.HistoryListResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class IngredientHistoryService {

    private final IngredientHistoryRepository ingredientHistoryRepository;
    private final FridgeMemberRepository fridgeMemberRepository;

    static final int MAX_PAGE_SIZE = 100;

    // 냉장고의 변경 이력 조회. 구성원만 가능하다.
    @Transactional(readOnly = true)
    public HistoryListResponse getHistories(Long userId, Long groupId, int page, int size) {
        if (!fridgeMemberRepository.existsByFridgeIdAndUserId(groupId, userId)) {
            throw new BusinessException(ErrorCode.NOT_FRIDGE_MEMBER);
        }

        // 범위를 벗어난 값은 400 대신 허용 범위로 맞춘다
        // ponytail: offset 페이징. 조회 중 새 이력이 쌓이면 다음 페이지에 같은 행이 다시 나올 수 있다.
        // 문제가 되면 마지막 id 기준(where h.id < :cursor) 커서 방식으로 바꾼다.
        Slice<IngredientHistory> slice = ingredientHistoryRepository.findVisibleSliceByGroupId(groupId, userId,
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE)));

        return new HistoryListResponse(
                slice.getContent().stream().map(IngredientHistoryResponse::from).toList(),
                slice.hasNext());
    }
    // 식재료 변경 이력 기록. 호출하는 쪽의 트랜잭션에 참여한다.
    @Transactional
    public void record(Ingredient ingredient, User user, String action,
                       Long quantityChange, String detail) {
        ingredientHistoryRepository.save(
                new IngredientHistory(ingredient, user, action, quantityChange, detail));
    }
}
