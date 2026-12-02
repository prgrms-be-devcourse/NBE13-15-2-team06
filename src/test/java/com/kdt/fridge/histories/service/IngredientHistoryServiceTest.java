package com.kdt.fridge.histories.service;

import com.kdt.fridge.groupmember.repository.FridgeMemberRepository;
import com.kdt.fridge.histories.dto.HistoryListResponse;
import com.kdt.fridge.histories.entity.IngredientHistory;
import com.kdt.fridge.histories.repository.IngredientHistoryRepository;
import com.kdt.fridge.ingredient.entity.Ingredient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.SliceImpl;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// B-4: 히스토리 조회 페이징
@ExtendWith(MockitoExtension.class)
class IngredientHistoryServiceTest {

    private static final long USER_ID = 7L;
    private static final long GROUP_ID = 3L;

    @Mock
    private IngredientHistoryRepository ingredientHistoryRepository;
    @Mock
    private FridgeMemberRepository fridgeMemberRepository;
    @InjectMocks
    private IngredientHistoryService service;

    @Test
    void 범위를_벗어난_page와_size는_허용_범위로_맞추고_탈퇴한_사용자의_이력도_내려준다() {
        when(fridgeMemberRepository.existsByFridgeIdAndUserId(GROUP_ID, USER_ID)).thenReturn(true);
        // user가 null: 탈퇴로 user_id가 NULL이 된 이력
        IngredientHistory history = new IngredientHistory(mock(Ingredient.class), null, "CONSUMED", -1L, null);
        when(ingredientHistoryRepository.findVisibleSliceByGroupId(eq(GROUP_ID), eq(USER_ID), any(Pageable.class)))
                .thenAnswer(invocation -> new SliceImpl<>(List.of(history), invocation.getArgument(2), true));

        HistoryListResponse response = service.getHistories(USER_ID, GROUP_ID, -1, 100_000);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(ingredientHistoryRepository).findVisibleSliceByGroupId(eq(GROUP_ID), eq(USER_ID), pageable.capture());
        assertEquals(0, pageable.getValue().getPageNumber());
        assertEquals(IngredientHistoryService.MAX_PAGE_SIZE, pageable.getValue().getPageSize());

        assertTrue(response.hasNext());
        assertEquals(1, response.content().size());
        assertNull(response.content().get(0).nickname());
    }
}
