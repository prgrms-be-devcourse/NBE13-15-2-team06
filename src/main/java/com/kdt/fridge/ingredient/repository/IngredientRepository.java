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
import java.util.List;
import java.util.Optional;

public interface IngredientRepository extends JpaRepository<Ingredient,Long> {
    @Query("""
        SELECT i
        FROM Ingredient i
        WHERE i.groupId = :groupId
          AND (i.shared = true OR i.ownerId = :userId)
        """)
    List<Ingredient> findVisibleIngredients(
            @Param("groupId") long groupId,
            @Param("userId") long userId
    );

    Optional<Ingredient> findByIdAndGroupId(Long id, Long groupId);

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

    List<Ingredient> findAllByGroupId(Long groupId,Sort sort);

    List<Ingredient> findAllByGroupIdAndNameContaining(
            Long groupId,String keyword,Sort sort);

    List<Ingredient> findAllByGroupIdAndExpiresAtBetween(
            Long groupId,LocalDate from,LocalDate to,Sort sort
    );

    List<Ingredient> findAllByGroupIdAndNameContainingAndExpiresAtBetween(
            Long groupId,String keyword,LocalDate from,LocalDate to,Sort sort
    );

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

    // 알림용: 만료일이 오늘이거나, 오늘 + 재료별 알림 일수(없으면 기본값)인 보관 중 재료
    @Query(value = """
        SELECT * FROM ingredients
        WHERE status = :status
          AND expires_at IS NOT NULL
          AND (
              expires_at = :today
              OR expires_at = DATE_ADD(:today, INTERVAL COALESCE(notify_days_before, :defaultDays) DAY)
          )
        """, nativeQuery = true)
    List<Ingredient> findExpiringForNotification(@Param("status") String status,
                                                 @Param("today") LocalDate today,
                                                 @Param("defaultDays") int defaultDays);
}