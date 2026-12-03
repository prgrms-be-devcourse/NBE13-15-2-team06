export function daysUntil(dateString) {
  if (!dateString) return null;
  const [y, m, d] = dateString.split('-').map(Number);
  const target = new Date(y, m - 1, d);
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  return Math.round((target - today) / 86400000);
}

export function formatDate(value) {
  if (!value) return '-';
  return value.slice(0, 10).replaceAll('-', '.');
}

export function formatDateTime(value) {
  if (!value) return '-';
  return `${formatDate(value)} ${value.slice(11, 16)}`;
}

// 백엔드 구성원 역할 enum과 같은 값. 이름이 바뀌면 여기만 고친다.
export const ROLE = {
  SUPER_ADMIN: 'SUPER_ADMIN',
  ADMIN: 'ADMIN',
  MEMBER: 'MEMBER',
};

// 관리자 권한이 있는 역할: 관리자와, 그보다 위인 슈퍼 관리자
export function isAdminRole(role) {
  return role === ROLE.ADMIN || role === ROLE.SUPER_ADMIN;
}

export const STATUS_LABEL = { STORED: '보관 중', CONSUMED: '다 먹음', DISCARDED: '버림' };
export const ROLE_LABEL = {
  [ROLE.SUPER_ADMIN]: '슈퍼 관리자',
  [ROLE.ADMIN]: '관리자',
  [ROLE.MEMBER]: '구성원',
};
export const ACTION_LABEL = {
  CREATE: '등록',
  CONSUME: '소비',
  UPDATE: '수정',
  DISCARD: '버림',
  STATUS_CHANGE: '상태 변경',
};