package com.kdt.fridge.notification.repository;

import com.kdt.fridge.notification.entity.Notification;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification,Long> {

    List<Notification> findByUserIdAndIdLessThanOrderByIdDesc(Long userId, Long cursorId, Limit limit);
    List<Notification> findByUserIdAndGroupIdAndIdLessThanOrderByIdDesc(Long userId, Long groupId, Long cursorId, Limit limit);
    List<Notification> findByIngredientIdInAndExpiresAtIn(Collection<Long> ingredientIds, Collection<LocalDate> expiresAts);

    //삭제 매서드는 쿼리문을 사용해서 한번에 진행
    @Modifying
    @Query("DELETE FROM Notification n WHERE n.ingredientId = :ingredientId") //JPQL문법
    void deleteByIngredientId (@Param("ingredientId") Long ingredientId);


}
