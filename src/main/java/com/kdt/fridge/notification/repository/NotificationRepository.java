package com.kdt.fridge.notification.repository;

import com.kdt.fridge.notification.entity.Notification;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification,Long> {

    List<Notification> findByUserIdAndIdLessThanOrderByIdDesc(Long userId, Long cursorId, Limit limit);
    List<Notification> findByUserIdAndGroupIdAndIdLessThanOrderByIdDesc(Long userId, Long groupId, Long cursorId, Limit limit);
    List<Notification> findByIngredientIdInAndExpiresAtIn(Collection<Long> ingredientIds, Collection<LocalDate> expiresAts);
}
