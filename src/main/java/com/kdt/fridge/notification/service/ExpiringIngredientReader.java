package com.kdt.fridge.notification.service;

import com.kdt.fridge.notification.dto.ExpiringIngredient;

import java.time.LocalDate;
import java.util.List;

public interface ExpiringIngredientReader {
    List<ExpiringIngredient> findStoredExpiring(LocalDate today, int defaultDays);
}