package com.kdt.fridge.notification.repository;

import com.kdt.fridge.notification.entity.Notification;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification,Long> {

    List<Notification> findByUserIdAndIdGreaterThanOrderByIdAsc(Long userId, Long cursorId, Limit limit);
    List<Notification> findByUserIdAndGroupIdAndIdGreaterThanOrderByIdAsc(Long userId, Long groupId, Long cursorId, Limit limit);
    List<Notification> findByIngredientIdInAndExpiresAtIn(Collection<Long> ingredientIds, Collection<LocalDate> expiresAts);

    //삭제 매서드는 쿼리문을 사용해서 한번에 진행
    @Modifying
    @Query("DELETE FROM Notification n WHERE n.ingredientId = :ingredientId") //JPQL문법
    void deleteByIngredientId (@Param("ingredientId") Long ingredientId);

    //그룹 탈퇴에 따른 삭제용 매서드
    @Modifying
    @Query("DELETE FROM Notification n WHERE n.userId = :userId AND n.groupId = :groupId") //JPQL문법
    void deleteByUserIdAndGroupId (@Param("userId") Long userId, @Param("groupId") Long groupId);

}
