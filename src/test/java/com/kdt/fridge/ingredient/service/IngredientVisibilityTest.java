package com.kdt.fridge.ingredient.service;

import com.kdt.fridge.global.exception.BusinessException;
import com.kdt.fridge.global.exception.ErrorCode;
import com.kdt.fridge.groupmember.repository.FridgeMemberRepository;
import com.kdt.fridge.histories.repository.IngredientHistoryRepository;
import com.kdt.fridge.ingredient.repository.IngredientConsumptionRequestRepository;
import com.kdt.fridge.ingredient.repository.IngredientRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IngredientVisibilityTest {

    private static final long GROUP_ID = 3L;
    private static final long INGREDIENT_ID = 15L;
    private static final long USER_ID = 7L;

    @Mock
    private IngredientRepository ingredientRepository;
    @Mock
    private IngredientConsumptionRequestRepository consumptionRequestRepository;
    @Mock
    private IngredientHistoryRepository ingredientHistoryRepository;
    @Mock
    private FridgeMemberRepository fridgeMemberRepository;
    @InjectMocks
    private IngredientService ingredientService;

    @Test
    void 검색과_임박_필터를_함께_사용해도_조회_권한으로_제한한다() {
        when(fridgeMemberRepository.existsByFridgeIdAndUserId(GROUP_ID, USER_ID)).thenReturn(true);
        LocalDate today = LocalDate.now();
        Sort sort = Sort.by("expiresAt");
        when(ingredientRepository.findVisibleIngredients(
                GROUP_ID, USER_ID, "%100!%!_!!%", today, today.plusDays(3), sort
        )).thenReturn(List.of());

        assertEquals(List.of(), ingredientService.findAll(GROUP_ID, USER_ID, "100%_!", 3, "expiresAt,asc"));
    }

    @Test
    void 조회_권한이_없는_식재료의_상세와_개별_이력은_찾을_수_없음으로_처리한다() {
        when(fridgeMemberRepository.existsByFridgeIdAndUserId(GROUP_ID, USER_ID)).thenReturn(true);
        when(ingredientRepository.findVisibleIngredient(GROUP_ID, INGREDIENT_ID, USER_ID))
                .thenReturn(Optional.empty());

        BusinessException detail = assertThrows(BusinessException.class,
                () -> ingredientService.getDetail(GROUP_ID, INGREDIENT_ID, USER_ID));
        BusinessException history = assertThrows(BusinessException.class,
                () -> ingredientService.getHistories(GROUP_ID, INGREDIENT_ID, USER_ID));

        assertEquals(ErrorCode.INGREDIENT_NOT_FOUND, detail.getErrorCode());
        assertEquals(ErrorCode.INGREDIENT_NOT_FOUND, history.getErrorCode());
        verifyNoInteractions(ingredientHistoryRepository);
    }
}
