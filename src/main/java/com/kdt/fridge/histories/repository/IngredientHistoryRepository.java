package com.kdt.fridge.histories.repository;

import com.kdt.fridge.histories.entity.IngredientHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Modifying;

import java.time.LocalDateTime;
import java.util.List;

public interface IngredientHistoryRepository extends JpaRepository<IngredientHistory, Long> {

    // 냉장고에 속한 모든 식재료의 변경 이력, 최신순
    List<IngredientHistory> findByIngredientGroupIdOrderByCreatedAtDesc(Long groupId);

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
