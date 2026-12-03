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
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Limit;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock NotificationRepository notificationRepository;
    @Mock NotificationSettingRepository notificationSettingRepository;
    @Mock FridgeMemberRepository fridgeMemberRepository;
    @Mock ExpiringIngredientReader expiringIngredientReader;
    @Mock GroupAdminReader groupAdminReader;

    @InjectMocks NotificationService notificationService;

    static final Long USER_ID = 1L;
    static final Long OTHER_ID = 2L;
    static final Long GROUP_ID = 10L;
    static final Long INGREDIENT_ID = 100L;
    static final int DEFAULT_DAYS = 3;
    static final LocalDate TODAY = LocalDate.of(2026, 12, 1);
    static final LocalDate SOON = TODAY.plusDays(DEFAULT_DAYS);
    static final LocalTime HOUR = LocalTime.of(9, 0);

    // Mock 테스트에서는 @Value가 주입되지 않아 직접 넣어줌
    // timeUnitMinutes는 "허용 단위가 아니면 예외" 검증을 위해 60으로 둠
    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(notificationService, "timeUnitMinutes", 60);
        ReflectionTestUtils.setField(notificationService, "maxPageSize", 50);
    }

    // ===== 알림 목록 조회 (전체, 커서 · 오래된 순) =====

    @Test
    @DisplayName("전체 알림 조회 - 첫 페이지, 다음 페이지 있음")
    void getAllNotifications_firstPage_hasNext() {
        // 커서 없음 → 0보다 큰 id부터, size 2 요청 → 3개(2+1) 조회되면 다음 페이지 있음
        given(notificationRepository.findByUserIdAndIdGreaterThanOrderByIdAsc(USER_ID, 0L, Limit.of(3)))
                .willReturn(List.of(notification(USER_ID, 1L), notification(USER_ID, 2L), notification(USER_ID, 3L)));

        NotificationCursorResponse result = notificationService.getAllNotifications(USER_ID, null, 2);

        assertThat(result.content()).hasSize(2);
        assertThat(result.content()).extracting(NotificationResponse::notificationId).containsExactly(1L, 2L);
        assertThat(result.hasNext()).isTrue();
        assertThat(result.nextCursor()).isEqualTo(2L);
    }

    @Test
    @DisplayName("전체 알림 조회 - 마지막 페이지, 다음 페이지 없음")
    void getAllNotifications_lastPage() {
        given(notificationRepository.findByUserIdAndIdGreaterThanOrderByIdAsc(USER_ID, 2L, Limit.of(3)))
                .willReturn(List.of(notification(USER_ID, 3L), notification(USER_ID, 4L)));

        NotificationCursorResponse result = notificationService.getAllNotifications(USER_ID, 2L, 2);

        assertThat(result.content()).extracting(NotificationResponse::notificationId).containsExactly(3L, 4L);
        assertThat(result.hasNext()).isFalse();
        assertThat(result.nextCursor()).isNull();
    }

    @Test
    @DisplayName("전체 알림 조회 - 알림 없으면 빈 목록")
    void getAllNotifications_empty() {
        given(notificationRepository.findByUserIdAndIdGreaterThanOrderByIdAsc(USER_ID, 0L, Limit.of(21)))
                .willReturn(List.of());

        NotificationCursorResponse result = notificationService.getAllNotifications(USER_ID, null, 20);

        assertThat(result.content()).isEmpty();
        assertThat(result.hasNext()).isFalse();
        assertThat(result.nextCursor()).isNull();
    }

    @Test
    @DisplayName("전체 알림 조회 - 요청 크기가 상한보다 크면 상한으로 제한")
    void getAllNotifications_maxPageSize() {
        given(notificationRepository.findByUserIdAndIdGreaterThanOrderByIdAsc(USER_ID, 0L, Limit.of(51)))
                .willReturn(List.of());

        notificationService.getAllNotifications(USER_ID, null, 1000);

        verify(notificationRepository).findByUserIdAndIdGreaterThanOrderByIdAsc(USER_ID, 0L, Limit.of(51));
    }

    // ===== 알림 목록 조회 (그룹별, 커서 · 오래된 순) =====

    @Test
    @DisplayName("그룹 알림 조회 - 정상")
    void getGroupNotifications() {
        given(fridgeMemberRepository.existsByFridgeIdAndUserId(GROUP_ID, USER_ID)).willReturn(true);
        given(notificationRepository.findByUserIdAndGroupIdAndIdGreaterThanOrderByIdAsc(
                USER_ID, GROUP_ID, 0L, Limit.of(21)))
                .willReturn(List.of(notification(USER_ID, 1L)));

        NotificationCursorResponse result = notificationService.getGroupNotifications(USER_ID, GROUP_ID, null, 20);

        assertThat(result.content()).hasSize(1);
        assertThat(result.hasNext()).isFalse();
    }

    @Test
    @DisplayName("그룹 알림 조회 - 커서 이후부터 조회")
    void getGroupNotifications_withCursor() {
        given(fridgeMemberRepository.existsByFridgeIdAndUserId(GROUP_ID, USER_ID)).willReturn(true);
        given(notificationRepository.findByUserIdAndGroupIdAndIdGreaterThanOrderByIdAsc(
                USER_ID, GROUP_ID, 5L, Limit.of(21)))
                .willReturn(List.of(notification(USER_ID, 6L)));

        NotificationCursorResponse result = notificationService.getGroupNotifications(USER_ID, GROUP_ID, 5L, 20);

        assertThat(result.content()).extracting(NotificationResponse::notificationId).containsExactly(6L);
    }

    @Test
    @DisplayName("그룹 알림 조회 - 그룹원 아님")
    void getGroupNotifications_notMember() {
        given(fridgeMemberRepository.existsByFridgeIdAndUserId(GROUP_ID, USER_ID)).willReturn(false);

        assertBusiness(() -> notificationService.getGroupNotifications(USER_ID, GROUP_ID, null, 20),
                ErrorCode.NOT_FRIDGE_MEMBER);
        verify(notificationRepository, never())
                .findByUserIdAndGroupIdAndIdGreaterThanOrderByIdAsc(anyLong(), anyLong(), anyLong(), any());
    }

    // ===== 알림 읽음 처리 =====

    @Test
    @DisplayName("읽음 처리 - 정상")
    void markAsRead() {
        Notification notification = mock(Notification.class);
        given(notification.getUserId()).willReturn(USER_ID);
        given(notificationRepository.findById(1L)).willReturn(Optional.of(notification));

        notificationService.markNotificationAsRead(USER_ID, 1L);

        verify(notification).markAsRead();
    }

    @Test
    @DisplayName("읽음 처리 - 없는 알림")
    void markAsRead_notFound() {
        given(notificationRepository.findById(1L)).willReturn(Optional.empty());

        assertBusiness(() -> notificationService.markNotificationAsRead(USER_ID, 1L),
                ErrorCode.NOTIFICATION_NOT_FOUND);
    }

    @Test
    @DisplayName("읽음 처리 - 소유자 다름")
    void markAsRead_denied() {
        Notification notification = mock(Notification.class);
        given(notification.getUserId()).willReturn(OTHER_ID);
        given(notificationRepository.findById(1L)).willReturn(Optional.of(notification));

        assertBusiness(() -> notificationService.markNotificationAsRead(USER_ID, 1L),
                ErrorCode.NOTIFICATION_ACCESS_DENIED);
        verify(notification, never()).markAsRead();
    }

    // ===== 그룹 알림 설정 조회 =====

    @Test
    @DisplayName("설정 조회 - 정상")
    void getSetting() {
        given(fridgeMemberRepository.existsByFridgeIdAndUserId(GROUP_ID, USER_ID)).willReturn(true);
        given(notificationSettingRepository.findByUserIdAndGroupId(USER_ID, GROUP_ID))
                .willReturn(Optional.of(new NotificationSetting(USER_ID, GROUP_ID)));

        assertThat(notificationService.getGroupNotificationSetting(USER_ID, GROUP_ID)).isNotNull();
    }

    @Test
    @DisplayName("설정 조회 - 세팅 없음")
    void getSetting_notFound() {
        given(fridgeMemberRepository.existsByFridgeIdAndUserId(GROUP_ID, USER_ID)).willReturn(true);
        given(notificationSettingRepository.findByUserIdAndGroupId(USER_ID, GROUP_ID)).willReturn(Optional.empty());

        assertBusiness(() -> notificationService.getGroupNotificationSetting(USER_ID, GROUP_ID),
                ErrorCode.NOTIFICATION_SETTING_NOT_FOUND);
    }

    // ===== 그룹 알림 설정 변경 =====

    @Test
    @DisplayName("설정 변경 - 정상")
    void updateSetting() {
        NotificationSetting setting = new NotificationSetting(USER_ID, GROUP_ID);
        given(fridgeMemberRepository.existsByFridgeIdAndUserId(GROUP_ID, USER_ID)).willReturn(true);
        given(notificationSettingRepository.findByUserIdAndGroupId(USER_ID, GROUP_ID)).willReturn(Optional.of(setting));

        notificationService.updateNotificationSetting(USER_ID, GROUP_ID, new NotificationSettingRequest(false, false));

        assertThat(setting.isEnabled()).isFalse();
        assertThat(setting.isReceiveOthers()).isFalse();
    }

    @Test
    @DisplayName("설정 변경 - 세팅 없음")
    void updateSetting_notFound() {
        given(fridgeMemberRepository.existsByFridgeIdAndUserId(GROUP_ID, USER_ID)).willReturn(true);
        given(notificationSettingRepository.findByUserIdAndGroupId(USER_ID, GROUP_ID)).willReturn(Optional.empty());

        assertBusiness(() -> notificationService.updateNotificationSetting(
                        USER_ID, GROUP_ID, new NotificationSettingRequest(false, false)),
                ErrorCode.NOTIFICATION_SETTING_NOT_FOUND);
    }

    // ===== 알림 시간 조회 =====

    @Test
    @DisplayName("시간 조회 - 정상")
    void getTime() {
        NotificationSetting setting = new NotificationSetting(USER_ID, GROUP_ID);
        setting.updateTime(LocalTime.of(20, 0));
        given(notificationSettingRepository.findFirstByUserId(USER_ID)).willReturn(Optional.of(setting));

        assertThat(notificationService.getNotificationTime(USER_ID).notifyTime()).isEqualTo(LocalTime.of(20, 0));
    }

    @Test
    @DisplayName("시간 조회 - 세팅 없으면 기본값 09:00")
    void getTime_default() {
        given(notificationSettingRepository.findFirstByUserId(USER_ID)).willReturn(Optional.empty());

        assertThat(notificationService.getNotificationTime(USER_ID).notifyTime()).isEqualTo(LocalTime.of(9, 0));
    }

    // ===== 알림 시간 변경 =====

    @Test
    @DisplayName("시간 변경 - 모든 그룹 설정 변경")
    void updateTime() {
        NotificationSetting s1 = new NotificationSetting(USER_ID, GROUP_ID);
        NotificationSetting s2 = new NotificationSetting(USER_ID, 20L);
        given(notificationSettingRepository.findAllByUserId(USER_ID)).willReturn(List.of(s1, s2));
        LocalTime newTime = LocalTime.of(21, 0);

        NotificationTimeResponse result =
                notificationService.updateNotificationTime(USER_ID, new NotificationTimeRequest(newTime));

        assertThat(s1.getNotifyTime()).isEqualTo(newTime);
        assertThat(s2.getNotifyTime()).isEqualTo(newTime);
        assertThat(result.notifyTime()).isEqualTo(newTime);
    }

    @Test
    @DisplayName("시간 변경 - 세팅 없음")
    void updateTime_empty() {
        given(notificationSettingRepository.findAllByUserId(USER_ID)).willReturn(List.of());

        assertBusiness(() -> notificationService.updateNotificationTime(
                        USER_ID, new NotificationTimeRequest(LocalTime.of(21, 0))),
                ErrorCode.NOTIFICATION_GROUP_REQUIRED);
    }

    @Test
    @DisplayName("시간 변경 - 허용 단위(60분)가 아니면 예외")
    void updateTime_invalidTime() {
        assertBusiness(() -> notificationService.updateNotificationTime(
                        USER_ID, new NotificationTimeRequest(LocalTime.of(21, 30))),
                ErrorCode.NOTIFICATION_INVALID_TIME);
        verify(notificationSettingRepository, never()).findAllByUserId(any());
    }

    // ===== 설정 생성 / 삭제 =====

    @Test
    @DisplayName("설정 생성 - 이미 있으면 저장 안 함")
    void createSetting_exists() {
        given(notificationSettingRepository.findByUserIdAndGroupId(USER_ID, GROUP_ID))
                .willReturn(Optional.of(new NotificationSetting(USER_ID, GROUP_ID)));

        notificationService.createSetting(USER_ID, GROUP_ID);

        verify(notificationSettingRepository, never()).save(any());
    }

    @Test
    @DisplayName("설정 생성 - 기존 시간 없으면 09:00")
    void createSetting_default() {
        given(notificationSettingRepository.findByUserIdAndGroupId(USER_ID, GROUP_ID)).willReturn(Optional.empty());
        given(notificationSettingRepository.findFirstByUserId(USER_ID)).willReturn(Optional.empty());
        given(notificationSettingRepository.save(any())).willAnswer(inv -> inv.getArgument(0));

        notificationService.createSetting(USER_ID, GROUP_ID);

        ArgumentCaptor<NotificationSetting> captor = ArgumentCaptor.forClass(NotificationSetting.class);
        verify(notificationSettingRepository).save(captor.capture());
        assertThat(captor.getValue().getNotifyTime()).isEqualTo(LocalTime.of(9, 0));
    }

    @Test
    @DisplayName("설정 생성 - 기존 시간 복사")
    void createSetting_copyTime() {
        NotificationSetting existing = new NotificationSetting(USER_ID, 20L);
        existing.updateTime(LocalTime.of(21, 0));
        given(notificationSettingRepository.findByUserIdAndGroupId(USER_ID, GROUP_ID)).willReturn(Optional.empty());
        given(notificationSettingRepository.findFirstByUserId(USER_ID)).willReturn(Optional.of(existing));
        given(notificationSettingRepository.save(any())).willAnswer(inv -> inv.getArgument(0));

        notificationService.createSetting(USER_ID, GROUP_ID);

        ArgumentCaptor<NotificationSetting> captor = ArgumentCaptor.forClass(NotificationSetting.class);
        verify(notificationSettingRepository).save(captor.capture());
        assertThat(captor.getValue().getNotifyTime()).isEqualTo(LocalTime.of(21, 0));
    }

    @Test
    @DisplayName("설정 삭제 - 그 냉장고의 내 알림도 함께 삭제")
    void deleteSetting() {
        notificationService.deleteSetting(USER_ID, GROUP_ID);

        verify(notificationSettingRepository).deleteByUserIdAndGroupId(USER_ID, GROUP_ID);
        verify(notificationRepository).deleteByUserIdAndGroupId(USER_ID, GROUP_ID);
    }

    //상태 변화시 알림삭제 테스트
    @Test
    @DisplayName("재료 알림 삭제 - 재료 id로 한 번에 삭제")
    void clearIngredientNotifications() {
        notificationService.clearIngredientNotifications(INGREDIENT_ID);

        verify(notificationRepository).deleteByIngredientId(INGREDIENT_ID);
    }

    // ===== 알림 생성 =====

    @Test
    @DisplayName("알림 생성 - 값 그대로 저장")
    void createNotification() {
        notificationService.createNotification(USER_ID, GROUP_ID, INGREDIENT_ID, NotificationType.EXPIRED, "msg", TODAY);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo(USER_ID);
        assertThat(captor.getValue().getType()).isEqualTo(NotificationType.EXPIRED);
        assertThat(captor.getValue().getExpiresAt()).isEqualTo(TODAY);
    }

    // ===== 스케줄러 알림 처리 =====

    @Test
    @DisplayName("스케줄러 - 재료 없으면 종료")
    void send_noIngredients() {
        given(expiringIngredientReader.findStoredExpiring(any(), anyInt())).willReturn(List.of());

        notificationService.sendNotifications(TODAY, DEFAULT_DAYS, HOUR);

        verify(notificationSettingRepository, never()).findAllByGroupIdInAndEnabledTrueAndNotifyTime(any(), any());
        verify(notificationRepository, never()).save(any());
    }

    @Test
    @DisplayName("스케줄러 - 기본 알림 일수를 재료 조회에 그대로 전달")
    void send_passesDefaultDays() {
        given(expiringIngredientReader.findStoredExpiring(any(), anyInt())).willReturn(List.of());

        notificationService.sendNotifications(TODAY, DEFAULT_DAYS, HOUR);

        verify(expiringIngredientReader).findStoredExpiring(TODAY, DEFAULT_DAYS);
    }

    @Test
    @DisplayName("스케줄러 - 설정 없으면 종료")
    void send_noSettings() {
        given(expiringIngredientReader.findStoredExpiring(any(), anyInt())).willReturn(List.of(ingredient(USER_ID, TODAY)));
        given(notificationSettingRepository.findAllByGroupIdInAndEnabledTrueAndNotifyTime(any(), eq(HOUR)))
                .willReturn(List.of());

        notificationService.sendNotifications(TODAY, DEFAULT_DAYS, HOUR);

        verify(groupAdminReader, never()).findAdminIdsByGroupIds(any());
        verify(notificationRepository, never()).save(any());
    }

    @Test
    @DisplayName("스케줄러 - 오늘 만료, 주인에게 EXPIRED")
    void send_ownerExpired() {
        stubSend(List.of(ingredient(USER_ID, TODAY)),
                List.of(new NotificationSetting(USER_ID, GROUP_ID)),
                Map.of());

        notificationService.sendNotifications(TODAY, DEFAULT_DAYS, HOUR);

        List<Notification> saved = captureSaved(1);
        assertThat(saved.getFirst().getUserId()).isEqualTo(USER_ID);
        assertThat(saved.getFirst().getType()).isEqualTo(NotificationType.EXPIRED);
        assertThat(saved.getFirst().getExpiresAt()).isEqualTo(TODAY);
    }

    @Test
    @DisplayName("스케줄러 - 임박, receiveOthers 켠 관리자에게 EXPIRING_SOON")
    void send_adminSoon() {
        stubSend(List.of(ingredient(OTHER_ID, SOON)),
                List.of(new NotificationSetting(USER_ID, GROUP_ID)),
                Map.of(GROUP_ID, Set.of(USER_ID)));

        notificationService.sendNotifications(TODAY, DEFAULT_DAYS, HOUR);

        List<Notification> saved = captureSaved(1);
        assertThat(saved.getFirst().getUserId()).isEqualTo(USER_ID);
        assertThat(saved.getFirst().getType()).isEqualTo(NotificationType.EXPIRING_SOON);
    }

    @Test
    @DisplayName("스케줄러 - 재료별 알림 일수가 달라도 오늘이 아니면 EXPIRING_SOON")
    void send_customDaysSoon() {
        // 재료별 알림 일수 7일: 쿼리가 7일 후 만료 재료를 찾아왔다고 가정
        LocalDate sevenDaysLater = TODAY.plusDays(7);
        stubSend(List.of(ingredient(USER_ID, sevenDaysLater)),
                List.of(new NotificationSetting(USER_ID, GROUP_ID)),
                Map.of());

        notificationService.sendNotifications(TODAY, DEFAULT_DAYS, HOUR);

        List<Notification> saved = captureSaved(1);
        assertThat(saved.getFirst().getType()).isEqualTo(NotificationType.EXPIRING_SOON);
        assertThat(saved.getFirst().getExpiresAt()).isEqualTo(sevenDaysLater);
    }

    @Test
    @DisplayName("스케줄러 - receiveOthers 끈 관리자는 안 받음")
    void send_adminOff() {
        NotificationSetting adminSetting = new NotificationSetting(USER_ID, GROUP_ID);
        adminSetting.updateSetting(true, false);
        stubSend(List.of(ingredient(OTHER_ID, TODAY)),
                List.of(adminSetting),
                Map.of(GROUP_ID, Set.of(USER_ID)));

        notificationService.sendNotifications(TODAY, DEFAULT_DAYS, HOUR);

        verify(notificationRepository, never()).save(any());
    }

    @Test
    @DisplayName("스케줄러 - 주인과 관리자 각각 받음")
    void send_ownerAndAdmin() {
        stubSend(List.of(ingredient(OTHER_ID, TODAY)),
                List.of(new NotificationSetting(USER_ID, GROUP_ID), new NotificationSetting(OTHER_ID, GROUP_ID)),
                Map.of(GROUP_ID, Set.of(USER_ID)));

        notificationService.sendNotifications(TODAY, DEFAULT_DAYS, HOUR);

        List<Notification> saved = captureSaved(2);
        assertThat(saved).extracting(Notification::getUserId).containsExactlyInAnyOrder(USER_ID, OTHER_ID);
    }

    @Test
    @DisplayName("스케줄러 - 주인이 관리자면 1건만")
    void send_ownerIsAdmin() {
        stubSend(List.of(ingredient(USER_ID, TODAY)),
                List.of(new NotificationSetting(USER_ID, GROUP_ID)),
                Map.of(GROUP_ID, Set.of(USER_ID)));

        notificationService.sendNotifications(TODAY, DEFAULT_DAYS, HOUR);

        captureSaved(1);
    }

    @Test
    @DisplayName("스케줄러 - 같은 재료·유형·유통기한으로 이미 보낸 알림이면 저장 안 함")
    void send_alreadySent() {
        stubSend(List.of(ingredient(USER_ID, TODAY)),
                List.of(new NotificationSetting(USER_ID, GROUP_ID)),
                Map.of());
        given(notificationRepository.findByIngredientIdInAndExpiresAtIn(any(), any()))
                .willReturn(List.of(notification(USER_ID)));

        notificationService.sendNotifications(TODAY, DEFAULT_DAYS, HOUR);

        verify(notificationRepository, never()).save(any());
    }

    @Test
    @DisplayName("스케줄러 - 유통기한이 바뀌었으면 다시 보냄")
    void send_expiresAtChanged() {
        stubSend(List.of(ingredient(USER_ID, SOON)),
                List.of(new NotificationSetting(USER_ID, GROUP_ID)),
                Map.of());
        // 예전 유통기한(TODAY) 기준으로 보낸 기록만 있음
        given(notificationRepository.findByIngredientIdInAndExpiresAtIn(any(), any()))
                .willReturn(List.of(notification(USER_ID)));

        notificationService.sendNotifications(TODAY, DEFAULT_DAYS, HOUR);

        List<Notification> saved = captureSaved(1);
        assertThat(saved.getFirst().getExpiresAt()).isEqualTo(SOON);
    }

    // ===== 헬퍼 =====

    // 유통기한 TODAY, EXPIRED 유형의 알림
    private Notification notification(Long userId) {
        return new Notification(userId, GROUP_ID, INGREDIENT_ID, NotificationType.EXPIRED, "msg", TODAY);
    }

    // 커서 테스트용: id가 들어간 알림 (DB가 넣어주는 id를 직접 지정)
    private Notification notification(Long userId, Long id) {
        Notification notification = notification(userId);
        ReflectionTestUtils.setField(notification, "id", id);
        return notification;
    }

    private ExpiringIngredient ingredient(Long ownerId, LocalDate expiresAt) {
        return new ExpiringIngredient(INGREDIENT_ID, GROUP_ID, ownerId, "우유", expiresAt);
    }

    private void stubSend(List<ExpiringIngredient> ingredients,
                          List<NotificationSetting> settings,
                          Map<Long, Set<Long>> adminMap) {
        given(expiringIngredientReader.findStoredExpiring(any(), anyInt())).willReturn(ingredients);
        given(notificationSettingRepository.findAllByGroupIdInAndEnabledTrueAndNotifyTime(any(), eq(HOUR)))
                .willReturn(settings);
        given(groupAdminReader.findAdminIdsByGroupIds(any())).willReturn(adminMap);
    }

    private List<Notification> captureSaved(int times) {
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(times)).save(captor.capture());
        return captor.getAllValues();
    }

    private void assertBusiness(ThrowingCallable call, ErrorCode errorCode) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(errorCode);
    }
}