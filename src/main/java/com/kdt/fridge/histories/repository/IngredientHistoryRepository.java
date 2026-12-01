package com.kdt.fridge.histories.repository;

import com.kdt.fridge.histories.entity.IngredientHistory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Modifying;

import java.time.LocalDateTime;
import java.util.List;

public interface IngredientHistoryRepository extends JpaRepository<IngredientHistory, Long> {

    // 냉장고에 속한 식재료의 변경 이력 한 페이지
    @Query("""
        SELECT h
        FROM IngredientHistory h
        JOIN FETCH h.ingredient i
        LEFT JOIN FETCH h.user
        WHERE i.groupId = :groupId
        ORDER BY h.createdAt DESC, h.id DESC
        """)
    Slice<IngredientHistory> findSliceByGroupId(@Param("groupId") Long groupId, Pageable pageable);

    @Query("""
        SELECT new com.kdt.fridge.ingredient.dto.IngredientHistoryResponse(
            h.id, u.id, h.action, h.quantityChange, h.detail, h.createdAt
        )
        FROM IngredientHistory h
        LEFT JOIN h.user u
        WHERE h.ingredient.id = :ingredientId
        ORDER BY h.createdAt DESC, h.id DESC
        """)
    List<com.kdt.fridge.ingredient.dto.IngredientHistoryResponse> findResponsesByIngredientId(
            @Param("ingredientId") long ingredientId
    );

    @Modifying
    @Query(value = """
            INSERT INTO ingredient_histories
                 (ingredient_id,user_id,action,quantity_change,created_at)
            VALUES
                 (:ingredientId,:userId,:action,:quantityChange,:createdAt)
            """,nativeQuery = true)
    void insertQuantityHistory(
            @Param("ingredientId") long ingredientId,
            @Param("userId") long userId,
            @Param("action") String action,
            @Param("quantityChange") long quantityChange,
            @Param("createdAt") LocalDateTime createdAt
    );
}
