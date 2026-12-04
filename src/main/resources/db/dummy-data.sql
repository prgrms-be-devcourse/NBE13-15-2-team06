-- =========================================
-- 초기 데이터 (시연·테스트용)
-- 실행 순서: users → fridge_groups → group_members → notification_settings → ingredients
-- =========================================

USE fridge;

-- 유저 3명
INSERT INTO users (id, email, password, nickname) VALUES
                                                      (1, 'a@test.com', '$2a$10$ZkcVXaO5tsJarUZr/tXA2OsTbCvvzSEmq7yecWg/FzrzfGuzSsrwK', '유저A'),
                                                      (2, 'b@test.com', '$2a$10$ZkcVXaO5tsJarUZr/tXA2OsTbCvvzSEmq7yecWg/FzrzfGuzSsrwK', '유저B'),
                                                      (3, 'c@test.com', '$2a$10$ZkcVXaO5tsJarUZr/tXA2OsTbCvvzSEmq7yecWg/FzrzfGuzSsrwK', '유저C');

-- 냉장고 그룹 '가'
INSERT INTO fridge_groups (id, name, invite_code) VALUES
    (1, '가', 'GAINVITE');

-- 구성원: A 슈퍼관리자(냉장고를 만든 사람), B 멤버 (C는 그룹 없음)
INSERT INTO group_members (id, group_id, user_id, role) VALUES
                                                            (1, 1, 1, 'SUPER_ADMIN'),
                                                            (2, 1, 2, 'MEMBER');

-- 알림 설정: A, B 기본값 (enabled TRUE, receive_others TRUE)
-- notify_time: 시연 시각의 정시로 바꾸면 그 시각에 스케줄러가 알림을 생성합니다.
INSERT INTO notification_settings (id, user_id, group_id, enabled, receive_others, notify_time) VALUES
                                                                                                    (1, 1, 1, TRUE, TRUE, '09:00:00'),
                                                                                                    (2, 2, 1, TRUE, TRUE, '09:00:00');

-- 식재료 (유통기한은 실행일 기준 상대 날짜)
INSERT INTO ingredients
(id, group_id, owner_id, name, quantity, unit, is_shared, purchased_at, expires_at, status, created_at, updated_at)
VALUES
    -- A 소유, 오늘 만료 → A에게 EXPIRED
    (1, 1, 1, '계란',   10, '개', FALSE, CURDATE() - INTERVAL 7 DAY, CURDATE(),                   'STORED',   NOW(), NOW()),
    -- A 소유, 7일 후 만료, 공유 → 알림 없음
    (2, 1, 1, '사과',    5, '개', TRUE,  CURDATE() - INTERVAL 1 DAY, CURDATE() + INTERVAL 7 DAY, 'STORED',   NOW(), NOW()),
    -- B 소유, 5일 후 만료 → 알림 없음
    (3, 1, 2, '요거트',  4, '개', FALSE, CURDATE() - INTERVAL 2 DAY, CURDATE() + INTERVAL 5 DAY, 'STORED',   NOW(), NOW()),
    -- B 소유, 오늘 만료, 소비됨 → 알림 없음
    (4, 1, 2, '샐러드',  0, '개', FALSE, CURDATE() - INTERVAL 3 DAY, CURDATE(),                   'CONSUMED', NOW(), NOW()),
    -- B 소유, 3일 후 만료 → B와 슈퍼관리자 A에게 EXPIRING_SOON
    (5, 1, 2, '오렌지',  3, '개', FALSE, CURDATE() - INTERVAL 1 DAY, CURDATE() + INTERVAL 3 DAY, 'STORED',   NOW(), NOW());