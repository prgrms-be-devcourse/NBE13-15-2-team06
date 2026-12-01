package com.kdt.fridge.notification.repository;

import com.kdt.fridge.notification.entity.Notification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification,Long> {

    Page<Notification> findByUserId(Long userId, Pageable pageable);
    Page<Notification> findByUserIdAndGroupId(Long userId, Long groupId, Pageable pageable);
    List<Notification> findByIngredientIdInAndExpiresAtIn(Collection<Long> ingredientIds, Collection<LocalDate> expiresAts);
}
