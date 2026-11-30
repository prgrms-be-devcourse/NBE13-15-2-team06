package com.kdt.fridge.notification.scheduler;

import com.kdt.fridge.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

@Component
@RequiredArgsConstructor
public class NotificationScheduler {
    private final NotificationService notificationService;

    //임박 알림 날짜 기준 받아오기
    @Value("${notification.scheduler.expiring-soon-days}")
    private int soonDays;

    //시간대 변수
    private static final ZoneId timeZone = ZoneId.of("Asia/Seoul");

    //(한국시간 사용)
    @Scheduled(cron="${notification.scheduler.cron}")
    public void checkAndSendNotification(){
        LocalDate today = LocalDate.now(timeZone);
        LocalDate soonDate = today.plusDays(soonDays);
        LocalTime time = LocalTime.now(timeZone).truncatedTo(ChronoUnit.HOURS);
        notificationService.sendNotifications(today, soonDate, time);
    }
}
