// 모든 API 요청이 지나가는 곳.
// 1) 메모리에 있는 Access Token을 Authorization 헤더에 붙이고
// 2) 서버의 ApiResponse { status, message, data }에서 data만 꺼내 돌려주고
// 3) 401이 오면 Refresh Token 쿠키로 한 번 재발급한 뒤 원래 요청을 다시 보내고
// 4) 그래도 실패하면 ErrorResponse { status, code, message }를 ApiError로 바꿔 던진다.
//
// 토큰 보관 방식
// - Access Token: 이 탭의 메모리(변수)에만 둔다. localStorage에 두지 않으므로 XSS로 꺼내 가기 어렵다.
// - Refresh Token: 서버가 HttpOnly 쿠키로 준다. 자바스크립트로는 읽을 수도 쓸 수도 없다.
// 새로고침하면 메모리가 비므로, 앱을 열 때 쿠키로 재발급해서 로그인 상태를 되살린다(restoreSession).

// 예전 버전이 localStorage에 남긴 토큰은 지운다.
try {
  localStorage.removeItem('accessToken');
  localStorage.removeItem('refreshToken');
} catch {
  // 저장소를 못 쓰는 환경이면 무시
}

const CSRF_HEADERS = { 'X-Requested-With': 'XMLHttpRequest' };
const REISSUE_LOCK = 'fridge-auth-reissue';

let accessToken = null;

// 같은 브라우저의 다른 탭과 토큰·로그아웃 소식을 나눈다.
const channel = typeof BroadcastChannel !== 'undefined' ? new BroadcastChannel('fridge-auth') : null;

channel?.addEventListener('message', (event) => {
  const message = event.data;
  if (message?.type === 'token') {
    // 다른 탭이 재발급·로그인했다. 같은 쿠키(세션)를 쓰므로 그 토큰을 그대로 쓴다.
    accessToken = message.accessToken;
    window.dispatchEvent(new Event('auth:token'));
  } else if (message?.type === 'logout') {
    // 다른 탭에서 로그아웃하면 서버 세션이 지워져 이 탭의 토큰도 이미 쓸 수 없다.
    accessToken = null;
    window.dispatchEvent(new Event('auth:logout'));
  }
});

export const tokenStore = {
  get: () => accessToken,
  set: (token) => {
    accessToken = token;
    channel?.postMessage({ type: 'token', accessToken: token });
  },
  clear: ({ broadcast = false } = {}) => {
    accessToken = null;
    if (broadcast) channel?.postMessage({ type: 'logout' });
  },
};

export class ApiError extends Error {
  constructor(status, code, message) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

const NETWORK_ERROR_MESSAGE = '서버에 연결할 수 없습니다. 스프링 서버가 8080 포트에서 실행 중인지 확인하세요.';

function buildUrl(path, params) {
  const url = `/api/v1${path}`;
  if (!params) return url;
  const query = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') query.append(key, value);
  });
  const qs = query.toString();
  return qs ? `${url}?${qs}` : url;
}

function parseJson(text) {
  try {
    return JSON.parse(text);
  } catch {
    return null;
  }
}

// 여러 탭이 동시에 재발급하지 않도록 브라우저 전체에서 하나씩만 실행한다(Web Locks API).
// 서버는 Refresh Token을 쓸 때마다 교체하고, 이미 교체된 토큰이 오면 세션을 끊는다.
// 탭 두 개가 같은 쿠키로 동시에 보내면 한쪽이 '재사용'으로 판정돼 로그아웃되므로 차례를 지킨다.
// 앞 탭의 응답에서 쿠키가 새 값으로 바뀐 다음에 잠금이 풀리므로, 뒤 탭은 새 쿠키로 보낸다.
function withReissueLock(task) {
  if (typeof navigator !== 'undefined' && navigator.locks?.request) {
    return navigator.locks.request(REISSUE_LOCK, task);
  }
  return task();
}

// 이 탭 안에서 진행 중인 재발급. 화면 하나가 API를 여러 개 동시에 불러서 401이 한꺼번에 와도
// 재발급은 한 번만 보내고, 나머지 요청은 그 결과를 같이 기다린다.
let reissuing = null;

/**
 * Refresh Token 쿠키로 Access Token을 새로 받는다.
 * @param staleToken 401을 받은 요청이 쓰던 토큰. 잠금을 기다리는 동안 다른 탭이 이미 새 토큰을 보내줬다면
 *                   다시 재발급하지 않고 그 토큰을 쓴다.
 * @returns 성공하면 true, 서버가 거절하면(세션 없음·재사용) false. 응답을 못 받으면 ApiError(0)을 던진다.
 */
export function reissue(staleToken = accessToken) {
  if (!reissuing) {
    reissuing = withReissueLock(async () => {
      if (accessToken && accessToken !== staleToken) return true;

      let response;
      try {
        response = await fetch(buildUrl('/auth/reissue'), {
          method: 'POST',
          credentials: 'same-origin',
          headers: CSRF_HEADERS,
        });
      } catch {
        throw new ApiError(0, 'NETWORK_ERROR', NETWORK_ERROR_MESSAGE);
      }
      if (!response.ok) return false;

      const json = await response.json();
      tokenStore.set(json.data.accessToken);
      return true;
    }).finally(() => {
      reissuing = null;
    });
  }
  return reissuing;
}

// 앱을 처음 열거나 새로고침했을 때. 쿠키가 살아 있으면 로그인 상태로 돌아간다.
export async function restoreSession() {
  if (accessToken) return true;
  try {
    return await reissue(null);
  } catch {
    return false;
  }
}

function expireSession() {
  accessToken = null;
  window.dispatchEvent(new Event('auth:expired'));
}

// 서버가 요청을 처리했는지 알 수 없는 실패인지 판단한다.
// - 응답 자체를 못 받음(네트워크 끊김, 시간 초과): status 0
// - 5xx: 서버나 프록시 쪽 오류라 처리 도중 끊겼을 수 있음
// 4xx는 서버가 요청을 받고 거절한 것이라 "처리되지 않았다"고 확신할 수 있다.
export function isOutcomeUnknown(error) {
  return error instanceof ApiError && (error.status === 0 || error.status >= 500);
}

async function send(url, options, timeoutMs) {
  if (!timeoutMs) return fetch(url, options);

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    return await fetch(url, { ...options, signal: controller.signal });
  } finally {
    clearTimeout(timer);
  }
}

/**
 * @param path     /api/v1 뒤의 경로
 * @param options  method, body, params, headers(추가 헤더), timeoutMs(응답 대기 한도)
 */
export async function request(path, options = {}, isRetry = false) {
  const { method = 'GET', body, params, headers: extraHeaders, timeoutMs } = options;
  const token = accessToken;
  const headers = { ...extraHeaders };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (token) headers.Authorization = `Bearer ${token}`;

  let response;
  try {
    response = await send(
        buildUrl(path, params),
        {
          method,
          headers,
          body: body !== undefined ? JSON.stringify(body) : undefined,
          credentials: 'same-origin',
        },
        timeoutMs,
    );
  } catch (e) {
    if (e?.name === 'AbortError') {
      throw new ApiError(0, 'TIMEOUT', '서버 응답이 너무 늦어요. 잠시 후 다시 시도해 주세요.');
    }
    throw new ApiError(0, 'NETWORK_ERROR', NETWORK_ERROR_MESSAGE);
  }

  // 토큰을 보냈는데 401이면 Access Token이 만료됐거나 세션이 끝난 것.
  // (로그인 실패처럼 토큰 없이 보낸 401은 여기에 해당하지 않는다.)
  // 재시도할 때는 options를 그대로 넘겨서, Idempotency-Key 같은 추가 헤더도 똑같이 보낸다.
  if (response.status === 401 && token && !isRetry) {
    const reissued = await reissue(token); // 응답을 못 받으면 ApiError(0)이 그대로 올라간다
    if (reissued) {
      return request(path, options, true);
    }
    expireSession();
  }

  // 204(로그아웃, 탈퇴)나 본문 없는 200(알림 읽음)도 있어서 텍스트로 먼저 읽는다.
  const text = await response.text();
  const json = text ? parseJson(text) : null;

  if (!response.ok) {
    if (response.status === 401 && token && isRetry) {
      expireSession();
    }
    throw new ApiError(
        response.status,
        json?.code ?? 'UNKNOWN',
        json?.message ?? `요청을 처리하지 못했습니다. (${response.status})`,
    );
  }

  return json?.data ?? null;
}