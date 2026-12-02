package com.kdt.fridge.notification.service;

import com.kdt.fridge.global.exception.BusinessException;
import com.kdt.fridge.global.exception.ErrorCode;
import com.kdt.fridge.groupmember.repository.FridgeMemberRepository;
import com.kdt.fridge.notification.dto.*;
import com.kdt.fridge.notification.entity.Notification;
import com.kdt.fridge.notification.entity.NotificationSetting;
import com.kdt.fridge.notification.entity.NotificationType;
import com.kdt.fridge.notification.repository.NotificationRepository;
import com.kdt.fridge.notification.repository.NotificationSettingRepository;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NotificationService implements NotificationSettingManager, NotificationCleaner {
    private final NotificationRepository notificationRepository;
    private final NotificationSettingRepository notificationSettingRepository;
    private final FridgeMemberRepository fridgeMemberRepository;
    private final ExpiringIngredientReader expiringIngredientReader;
    private final GroupAdminReader groupAdminReader;

    @Value("${notification.scheduler.time-unit-minutes}")
    private int timeUnitMinutes;

    //알림 목록 조회 페이지 상한 걸기
    @Value("${notification.paging.max-page-size}")
    private int maxPageSize;

    //알림 목록 조회 (전체)
    @Transactional(readOnly = true)
    public NotificationCursorResponse getAllNotifications(Long userId, Long cursor, int size) {
        int limit = Math.min(size, maxPageSize);
        Long cursorId = (cursor == null ? Long.MAX_VALUE : cursor);
        List<Notification>fetched = notificationRepository
                .findByUserIdAndIdLessThanOrderByIdDesc(userId, cursorId, Limit.of(limit+1));
        return getNotificationCursorResponse(fetched, limit);
    }

    //조회에 공통으로 쓰이는 부분 매서드 추출함.
    private static @NonNull NotificationCursorResponse getNotificationCursorResponse(List<Notification> fetched, int limit) {
        boolean hasNext = fetched.size()> limit;
        List<Notification> page = (hasNext ? fetched.subList(0, limit) : fetched);
        Long nextCursor = (hasNext ? page.getLast().getId() : null);
        return new NotificationCursorResponse(page.stream().map(NotificationResponse::from).toList(), nextCursor, hasNext);
    }

    //알림 목록 조회 (그룹별)
    @Transactional(readOnly = true)
    public NotificationCursorResponse getGroupNotifications(Long userId, Long groupId, Long cursor, int size) {
        validateGroupMember(userId, groupId);
        int limit = Math.min(size, maxPageSize);
        Long cursorId = (cursor == null ? Long.MAX_VALUE : cursor);
        List<Notification>fetched = notificationRepository
                .findByUserIdAndGroupIdAndIdLessThanOrderByIdDesc(userId, groupId, cursorId, Limit.of(limit + 1));
        return getNotificationCursorResponse(fetched, limit);
    }

    //그룹원 여부 확인 내부 매서드
    private void validateGroupMember(Long userId, Long groupId){
        if (!fridgeMemberRepository.existsByFridgeIdAndUserId(groupId, userId)){
            throw new BusinessException(ErrorCode.NOT_FRIDGE_MEMBER);
        }
    }

    //알림 읽음 처리
    @Transactional
    public void markNotificationAsRead(Long userId, Long notificationId){
        Notification notification = notificationRepository.findById(notificationId).orElseThrow(() -> new BusinessException(ErrorCode.NOTIFICATION_NOT_FOUND));
        if (!userId.equals(notification.getUserId())){
            throw new BusinessException(ErrorCode.NOTIFICATION_ACCESS_DENIED);
        }
        notification.markAsRead();
    }

    //그룹 알림 설정 조회
    @Transactional(readOnly = true)
    public NotificationSettingResponse getGroupNotificationSetting(Long userId, Long groupId){
        validateGroupMember(userId, groupId);
        NotificationSetting setting = notificationSettingRepository.findByUserIdAndGroupId(userId,groupId)
                .orElseThrow(()-> new BusinessException(ErrorCode.NOTIFICATION_SETTING_NOT_FOUND));
        return NotificationSettingResponse.from(setting);
    }

    //그룹 알림 설정 변경
    @Transactional
    public NotificationSettingResponse updateNotificationSetting(Long userId, Long groupId, NotificationSettingRequest settingRequest){
        validateGroupMember(userId, groupId);
        NotificationSetting setting = notificationSettingRepository.findByUserIdAndGroupId(userId,groupId)
                .orElseThrow(()-> new BusinessException(ErrorCode.NOTIFICATION_SETTING_NOT_FOUND));
        setting.updateSetting(settingRequest.enabled(),settingRequest.receiveOthers());
        return NotificationSettingResponse.from(setting);
    }

    //알림 시간 조회
    @Transactional(readOnly = true)
    public NotificationTimeResponse getNotificationTime(Long userId){
        LocalTime notifyTime = notificationSettingRepository
                .findFirstByUserId(userId)
                .map(NotificationSetting::getNotifyTime)
                .orElse(LocalTime.of(9, 0));
        return new NotificationTimeResponse(notifyTime);
    }

    //알림 시간 변경
    @Transactional
    public NotificationTimeResponse updateNotificationTime(Long userId, NotificationTimeRequest settingRequest){
        if (settingRequest.notifyTime().getMinute()%timeUnitMinutes!=0
        || settingRequest.notifyTime().getSecond()!=0) {
            throw new BusinessException(ErrorCode.NOTIFICATION_INVALID_TIME);
        }
        List<NotificationSetting> settings = notificationSettingRepository.findAllByUserId(userId);
        if (settings.isEmpty()){
            throw new BusinessException(ErrorCode.NOTIFICATION_GROUP_REQUIRED);
        }
        for (NotificationSetting setting : settings) {
            setting.updateTime(settingRequest.notifyTime());
        }
        return new NotificationTimeResponse(settingRequest.notifyTime());
    }

    //NotificationSettingManager의 매서드 구현
    @Transactional
    @Override
    public void createSetting(Long userId, Long groupId) {
        if (notificationSettingRepository.findByUserIdAndGroupId(userId,groupId).isPresent()){
            return;
        }
        Optional<NotificationSetting> timeSetting = notificationSettingRepository.findFirstByUserId(userId);
        NotificationSetting newSetting = notificationSettingRepository.save(new NotificationSetting(userId, groupId));
        timeSetting.ifPresent(setting->newSetting.updateTime(setting.getNotifyTime()));
    }
    @Transactional
    @Override
    public void deleteSetting(Long userId, Long groupId) {
        notificationSettingRepository.deleteByUserIdAndGroupId(userId, groupId);
    }

    //알림 생성 매서드
    @Transactional
    public void createNotification(Long userId, Long groupId, Long ingredientId, NotificationType type, String message, LocalDate expiresAt){
        Notification notification = new Notification(userId, groupId, ingredientId, type, message, expiresAt);
        notificationRepository.save(notification);
    }

    //스케줄러 알림 처리 매서드
    @Transactional
    public void sendNotifications(LocalDate today, int defaultDays, LocalTime currentTime) {
        //알림 대상인 ingredients List 조회
        List<ExpiringIngredient> ingredients =
                expiringIngredientReader.findStoredExpiring(today, defaultDays);
        if (ingredients.isEmpty()) return;

        //위 List의 재료가 들은 냉장고(group_id)를 Set에 모음
        Set<Long> groupIds = ingredients.stream()
                .map(ExpiringIngredient::groupId)
                .collect(Collectors.toSet());

        //이번 시각에 수신 설정이 켜진 사용자&냉장고 List 조회
        List<NotificationSetting> settings = notificationSettingRepository
                .findAllByGroupIdInAndEnabledTrueAndNotifyTime(groupIds, currentTime);
        if (settings.isEmpty()) return;

        //알림대상인 재료id List를 Set에 모음
        Set<Long> ingredientIds = ingredients.stream()
                .map(ExpiringIngredient::ingredientId)
                .collect(Collectors.toSet());

        //대상 재료들의 만료일을 Set에 모음
        Set<LocalDate> expiresAts = ingredients
                .stream()
                .map(ExpiringIngredient::expiresAt)
                .collect(Collectors.toSet());

        //위 두 Set으로 현존하는 알림 리스트 가져오고, Set 생성
        List<Notification> notificationList = notificationRepository
                .findByIngredientIdInAndExpiresAtIn(ingredientIds,expiresAts);
        Set<NotificationKey> historySet = notificationList.stream()
                .map(n-> new NotificationKey(n.getUserId(), n.getIngredientId(), n.getType(), n.getExpiresAt()))
                .collect(Collectors.toSet());

        // 알림 대상 사용자&냉장고 리스트를 Map으로 구성
        Map<Long, Map<Long, NotificationSetting>> settingMap = settings.stream()
                .collect(Collectors.groupingBy(NotificationSetting::getGroupId,
                        Collectors.toMap(NotificationSetting::getUserId, s -> s)));

        // 냉장고와 관리자도 Map으로 조회
        Map<Long, Set<Long>> adminMap = groupAdminReader.findAdminIdsByGroupIds(settingMap.keySet());

        //최종 수신자 Set을 만들고 알림 유형 결정, 중복확인, 생성
        for (ExpiringIngredient ingredient : ingredients) {
            Map<Long, NotificationSetting> groupSettings = settingMap.get(ingredient.groupId());
            if (groupSettings == null) continue;
            Set<Long> receivers = new HashSet<>();

            // 주인 본인
            if (groupSettings.containsKey(ingredient.ownerId())) {
                receivers.add(ingredient.ownerId());
            }
            // receiveOthers 켠 관리자
            for (Long adminId : adminMap.getOrDefault(ingredient.groupId(), Set.of())) {
                NotificationSetting s = groupSettings.get(adminId);
                if (s != null && s.isReceiveOthers()) {
                    receivers.add(adminId);
                }
            }

            boolean isToday = ingredient.expiresAt().equals(today);
            NotificationType type = isToday ? NotificationType.EXPIRED : NotificationType.EXPIRING_SOON;
            String message = isToday
                    ? ingredient.name() + "의 유통기한이 오늘까지예요."
                    : ingredient.name() + "의 유통기한이 " + ingredient.expiresAt() + "까지예요.";

            for (Long userId : receivers) {
                //이미 존재하는 알림인지 키를 통해 확인하고 있으면 패스
                NotificationKey newKey = new NotificationKey(userId, ingredient.ingredientId(), type, ingredient.expiresAt());
                if (historySet.contains(newKey)){continue;}
                createNotification(userId, ingredient.groupId(), ingredient.ingredientId(), type, message, ingredient.expiresAt());
            }
        }
    }

    //중복 확인을 위해 내부 레코드
    private record NotificationKey(
            Long userId,
            Long ingredientId,
            NotificationType type,
            LocalDate expiresAt
    ) {
    }

    //Notification Cleaner 구현
    @Override
    @Transactional
    public void clearIngredientNotifications(Long ingredientId){
        notificationRepository.deleteByIngredientId(ingredientId);
    }

}
