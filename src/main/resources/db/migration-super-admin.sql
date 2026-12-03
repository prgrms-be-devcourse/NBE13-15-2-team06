-- =========================================
-- [1회 실행] 역할 3단계(SUPER_ADMIN) 도입 후 기존 로컬 데이터 정리
-- 대상: 이 변경 전에 만든 냉장고가 로컬 DB에 남아 있는 사람
-- 필요 없음: DB를 schema.sql + dummy-data.sql로 새로 만든 사람
-- 테이블 구조 변경은 없음 (role 컬럼 값만 변경)
-- =========================================

USE fridge;

-- [1] 확인: 슈퍼관리자가 없는 냉장고 목록
SELECT fg.id, fg.name
FROM fridge_groups fg
WHERE NOT EXISTS (
    SELECT 1 FROM group_members gm
    WHERE gm.group_id = fg.id AND gm.role = 'SUPER_ADMIN'
);

-- [2] 변경: 슈퍼관리자가 없는 냉장고만, 가장 먼저 관리자가 된 1명을 SUPER_ADMIN으로
--     이미 슈퍼관리자가 있는 냉장고는 건드리지 않으므로 여러 번 실행해도 안전
UPDATE group_members gm
    JOIN (SELECT group_id, MIN(id) AS id
    FROM group_members
    WHERE role = 'ADMIN'
    AND group_id NOT IN (SELECT group_id FROM group_members WHERE role = 'SUPER_ADMIN')
    GROUP BY group_id) f ON gm.id = f.id
    SET gm.role = 'SUPER_ADMIN';

-- [3] 결과 확인: [1]을 다시 실행해서 0줄이면 성공

-- [선택] 기존 냉장고를 아예 지우고 새로 시작하고 싶을 때만 주석을 풀고 실행
--        (구성원·식재료·알림 등 연결 데이터도 CASCADE로 함께 삭제, 되돌릴 수 없음)
-- DELETE FROM fridge_groups WHERE id > 0;