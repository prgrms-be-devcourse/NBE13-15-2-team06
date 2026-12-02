// 모든 API 요청이 지나가는 곳.
// 1) 저장된 Access Token을 Authorization 헤더에 붙이고
// 2) 서버의 ApiResponse { status, message, data }에서 data만 꺼내 돌려주고
// 3) 401이 오면 Refresh Token으로 한 번 재발급한 뒤 원래 요청을 다시 보내고
// 4) 그래도 실패하면 ErrorResponse { status, code, message }를 ApiError로 바꿔 던진다.

const ACCESS_TOKEN_KEY = 'accessToken';
const REFRESH_TOKEN_KEY = 'refreshToken';

export const tokenStore = {
  get: () => localStorage.getItem(ACCESS_TOKEN_KEY),
  getRefresh: () => localStorage.getItem(REFRESH_TOKEN_KEY),
  // 로그인·재발급 응답을 그대로 넘기면 두 토큰을 함께 저장한다.
  set: ({ accessToken, refreshToken }) => {
    localStorage.setItem(ACCESS_TOKEN_KEY, accessToken);
    if (refreshToken) localStorage.setItem(REFRESH_TOKEN_KEY, refreshToken);
  },
  clear: () => {
    localStorage.removeItem(ACCESS_TOKEN_KEY);
    localStorage.removeItem(REFRESH_TOKEN_KEY);
  },
};

export class ApiError extends Error {
  constructor(status, code, message) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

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

// 진행 중인 재발급 요청. 화면 하나가 API를 여러 개 동시에 불러서 401이 한꺼번에 와도
// 재발급은 딱 한 번만 보내고, 나머지 요청은 그 결과를 같이 기다린다.
// (서버가 Refresh Token을 쓸 때마다 교체하기 때문에, 같은 토큰으로 두 번 보내면
//  두 번째 요청이 '재사용'으로 판정돼 로그인이 끊긴다.)
let reissuing = null;

function reissue() {
  const refreshToken = tokenStore.getRefresh();
  if (!refreshToken) return Promise.resolve(false);

  if (!reissuing) {
    reissuing = fetch(buildUrl('/auth/reissue'), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ refreshToken }),
    })
        .then(async (response) => {
          if (!response.ok) return false;
          const json = await response.json();
          tokenStore.set(json.data);
          return true;
        })
        .catch(() => false)
        .finally(() => {
          reissuing = null;
        });
  }
  return reissuing;
}

function expireSession() {
  tokenStore.clear();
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
  const token = tokenStore.get();
  const headers = { ...extraHeaders };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (token) headers.Authorization = `Bearer ${token}`;

  let response;
  try {
    response = await send(
        buildUrl(path, params),
        { method, headers, body: body !== undefined ? JSON.stringify(body) : undefined },
        timeoutMs,
    );
  } catch (e) {
    if (e?.name === 'AbortError') {
      throw new ApiError(0, 'TIMEOUT', '서버 응답이 너무 늦어요. 잠시 후 다시 시도해 주세요.');
    }
    throw new ApiError(0, 'NETWORK_ERROR', '서버에 연결할 수 없습니다. 스프링 서버가 8080 포트에서 실행 중인지 확인하세요.');
  }

  // 토큰을 보냈는데 401이면 Access Token이 만료됐거나 로그아웃된 것.
  // (로그인 실패처럼 토큰 없이 보낸 401은 여기에 해당하지 않는다.)
  // 재시도할 때는 options를 그대로 넘겨서, Idempotency-Key 같은 추가 헤더도 똑같이 보낸다.
  if (response.status === 401 && token && !isRetry) {
    const reissued = await reissue();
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