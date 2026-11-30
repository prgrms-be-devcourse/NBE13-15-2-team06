package com.kdt.fridge.notification.dto;


import java.time.LocalDate;

//재료->알림으로 정보를 옮기는 DTO
public record ExpiringIngredient(Long ingredientId, Long groupId, Long ownerId,
                                 String name, LocalDate expiresAt) {}
