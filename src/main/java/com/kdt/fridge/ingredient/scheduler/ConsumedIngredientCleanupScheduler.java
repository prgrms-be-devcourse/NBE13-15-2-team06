package com.kdt.fridge.ingredient.scheduler;

import com.kdt.fridge.ingredient.repository.IngredientRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Slf4j
@Component
@RequiredArgsConstructor
public class ConsumedIngredientCleanupScheduler {
    private static final int RETENTION_DAYS = 3;
    private static final long CLEANUP_INTERVAL_MILLIS = 60_000;

    private final IngredientRepository ingredientRepository;

    @Scheduled(fixedDelay = CLEANUP_INTERVAL_MILLIS)
    public void deleteExpiredConsumedIngredients() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(RETENTION_DAYS);
        int deleted = ingredientRepository.deleteConsumedThrough(cutoff);

        if (deleted > 0) {
            log.info("Deleted {} consumed ingredients past their retention period", deleted);
        }
    }
}
