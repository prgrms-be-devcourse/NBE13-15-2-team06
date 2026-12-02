package com.kdt.fridge.ingredient.repository;

import com.kdt.fridge.ingredient.entity.Ingredient;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface IngredientRepository extends JpaRepository<Ingredient,Long> {
    @Query("""
        SELECT i
        FROM Ingredient i
        WHERE i.groupId = :groupId
          AND (i.shared = true OR i.ownerId = :userId)
          AND (:namePattern IS NULL OR i.name LIKE :namePattern ESCAPE '!')
          AND (:startDate IS NULL OR i.expiresAt BETWEEN :startDate AND :endDate)
        """)
    List<Ingredient> findVisibleIngredients(
            @Param("groupId") long groupId,
            @Param("userId") long userId,
            @Param("namePattern") String namePattern,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            Sort sort
    );

    @Query("""
        SELECT i
        FROM Ingredient i
        WHERE i.id = :ingredientId
          AND i.groupId = :groupId
          AND (i.shared = true OR i.ownerId = :userId)
        """)
    Optional<Ingredient> findVisibleIngredient(
            @Param("groupId") long groupId,
            @Param("ingredientId") long ingredientId,
            @Param("userId") long userId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
           SELECT i
           FROM Ingredient i
           WHERE i.id = :ingredientId AND i.groupId = :groupId
            """)
    Optional<Ingredient> findForUpdate(
            @Param("ingredientId")long ingredientId,
            @Param("groupId")long groupId
    );

    //알림 매서드 확인용
    List<Ingredient> findAllByStatusAndExpiresAtIn(String status, Collection<LocalDate> expiresAts);

    @Modifying
    @Transactional
    @Query(value = """
            DELETE FROM ingredients
            WHERE status = 'CONSUMED'
              AND COALESCE(
                  (SELECT MAX(h.created_at)
                   FROM ingredient_histories h
                   WHERE h.ingredient_id = ingredients.id AND h.action = 'CONSUME'),
                  updated_at
              ) <= :cutoff
            ORDER BY id
            LIMIT 500
            """, nativeQuery = true)
    int deleteConsumedThrough(@Param("cutoff") LocalDateTime cutoff);
}
