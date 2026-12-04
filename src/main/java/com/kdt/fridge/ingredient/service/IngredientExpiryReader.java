package com.kdt.fridge.ingredient.service;

import com.kdt.fridge.ingredient.dto.IngredientStatusUpdateRequest.Status;
import com.kdt.fridge.ingredient.repository.IngredientRepository;
import com.kdt.fridge.notification.dto.ExpiringIngredient;
import com.kdt.fridge.notification.service.ExpiringIngredientReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
@RequiredArgsConstructor
public class IngredientExpiryReader implements ExpiringIngredientReader {
    private final IngredientRepository ingredientRepository;

    @Override
    public List<ExpiringIngredient> findStoredExpiring(LocalDate today, int defaultDays) {
        return ingredientRepository.findExpiringForNotification(Status.STORED.name(), today, defaultDays).stream()
                .map(i -> new ExpiringIngredient(i.getId(), i.getGroupId(), i.getOwnerId(),
                        i.getName(), i.getExpiresAt()))
                .toList();
    }
}