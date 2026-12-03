import { request } from './client';

// 백엔드 컨트롤러와 1:1로 대응한다. 주소가 바뀌면 여기만 고치면 된다.

export const authApi = {
  signup: (email, password) => request('/auth/signup', { method: 'POST', body: { email, password } }),
  login: (email, password) => request('/auth/login', { method: 'POST', body: { email, password } }),
  // 서버가 state를 만들어 쿠키로 내려주고, state가 붙은 카카오 로그인 주소를 돌려준다.
  kakaoAuthorizeUrl: () => request('/auth/kakao/authorize-url'),
  kakao: (authorizationCode, state) =>
      request('/auth/kakao', { method: 'POST', body: { authorizationCode, state } }),
  logout: () => request('/auth/logout', { method: 'POST' }),
};

export const userApi = {
  me: () => request('/users/me'),
  updatePassword: (currentPassword, newPassword) =>
      request('/users/me', { method: 'PATCH', body: { currentPassword, newPassword } }),
  updateNickname: (nickname) => request('/users/me/nickname', { method: 'PATCH', body: { nickname } }),
  getNotificationTime: () => request('/users/me/notification-time'),
  updateNotificationTime: (notifyTime) =>
      request('/users/me/notification-time', { method: 'PATCH', body: { notifyTime } }),
};

export const fridgeApi = {
  list: () => request('/fridges'),
  create: (name) => request('/fridges', { method: 'POST', body: { name } }),
  get: (fridgeId) => request(`/fridges/${fridgeId}`),
  rename: (fridgeId, name) => request(`/fridges/${fridgeId}`, { method: 'PATCH', body: { name } }),
  inviteCode: (fridgeId) => request(`/fridges/${fridgeId}/invite-code`),
  remove: (fridgeId) => request(`/fridges/${fridgeId}`, { method: 'DELETE' }),
};

export const memberApi = {
  list: (fridgeId) => request(`/fridges/${fridgeId}/members`),
  leave: (fridgeId) => request(`/fridges/${fridgeId}/members/me`, { method: 'DELETE' }),
  kick: (fridgeId, memberId) => request(`/fridges/${fridgeId}/members/${memberId}`, { method: 'DELETE' }),
  changeRole: (fridgeId, memberId, role) =>
      request(`/fridges/${fridgeId}/members/${memberId}/role`, { method: 'PATCH', body: { role } }),
};

export const joinRequestApi = {
  request: (inviteCode) => request('/fridge-join-requests', { method: 'POST', body: { inviteCode } }),
  pending: (fridgeId) => request(`/fridges/${fridgeId}/join-requests`),
  approve: (fridgeId, requestId) =>
      request(`/fridges/${fridgeId}/join-requests/${requestId}/approve`, { method: 'POST' }),
  reject: (fridgeId, requestId) =>
      request(`/fridges/${fridgeId}/join-requests/${requestId}/reject`, { method: 'POST' }),
};

// 식재료 API는 /groups/{groupId}를 쓴다. 냉장고 id와 같은 값이다.
export const ingredientApi = {
  list: (groupId, { keyword, expiringWithinDays, sort } = {}) =>
      request(`/groups/${groupId}/ingredients`, { params: { keyword, expiringWithinDays, sort } }),
  create: (groupId, body) => request(`/groups/${groupId}/ingredients`, { method: 'POST', body }),
  get: (groupId, id) => request(`/groups/${groupId}/ingredients/${id}`),
  update: (groupId, id, body) => request(`/groups/${groupId}/ingredients/${id}`, { method: 'PATCH', body }),
  // idempotencyKey: 같은 소비를 재시도할 때 서버가 수량을 두 번 줄이지 않도록 붙이는 요청 키
  consume: (groupId, id, quantity, idempotencyKey) =>
      request(`/groups/${groupId}/ingredients/${id}/consumptions`, {
        method: 'POST',
        body: { quantity },
        headers: { 'Idempotency-Key': idempotencyKey },
        timeoutMs: 10000,
      }),
  updateStatus: (groupId, id, status) =>
      request(`/groups/${groupId}/ingredients/${id}/status`, { method: 'PATCH', body: { status } }),
  histories: (groupId, id) => request(`/groups/${groupId}/ingredients/${id}/histories`),
  updateMemo: (groupId, id, memo) =>
      request(`/groups/${groupId}/ingredients/${id}/memo`, { method: 'PATCH', body: { memo } }),
  updateOwnership: (groupId, id, shared) =>
      request(`/groups/${groupId}/ingredients/${id}/ownership`, { method: 'PATCH', body: { shared } }),
};

export const historyApi = {
  byGroup: (groupId, page = 0) => request(`/groups/${groupId}/histories`, { params: { page } }),
};

export const notificationApi = {
  // 커서 기반 페이지. 응답: { content, nextCursor, hasNext }
  list: (cursor) => request('/notifications', { params: { cursor } }),
  byFridge: (fridgeId, cursor) => request(`/fridges/${fridgeId}/notifications`, { params: { cursor } }),
  read: (notificationId) => request(`/notifications/${notificationId}/read`, { method: 'PATCH' }),
  getSetting: (fridgeId) => request(`/fridges/${fridgeId}/members/me/notification-settings`),
  updateSetting: (fridgeId, enabled, receiveOthers) =>
      request(`/fridges/${fridgeId}/members/me/notification-settings`, {
        method: 'PATCH',
        body: { enabled, receiveOthers },
      }),
};