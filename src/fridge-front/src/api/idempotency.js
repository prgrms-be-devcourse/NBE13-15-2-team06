// 식재료 소비 요청의 중복 처리를 막기 위한 요청 키(Idempotency-Key) 관리.
//
// 규칙
// 1. 새 소비를 보낼 때마다 새 키를 만든다.
// 2. 성공 응답을 받거나, 서버가 분명히 거절(4xx)하면 그 키는 끝난 것이므로 버린다.
// 3. 응답을 못 받았거나(네트워크·시간 초과) 5xx면 서버가 수량을 줄였는지 알 수 없다.
//    이때는 키와 수량을 보관해 두고, 다시 시도할 때 "같은 키 + 같은 수량"으로 보낸다.
//    서버는 이미 처리한 키면 수량을 다시 줄이지 않고 처음 결과를 돌려준다.
//
// 보관은 sessionStorage에 한다. 결과를 모르는 상태에서 새로고침해도 같은 키로 재시도할 수 있다.

const STORAGE_PREFIX = 'consume-pending';

export function createIdempotencyKey() {
    if (globalThis.crypto?.randomUUID) {
        return crypto.randomUUID();
    }
    // randomUUID가 없는 환경(http로 접속한 일부 브라우저 등)을 위한 대체 방법
    const bytes = new Uint8Array(16);
    crypto.getRandomValues(bytes);
    return Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('');
}

function storageKey(fridgeId, ingredientId) {
    return `${STORAGE_PREFIX}:${fridgeId}:${ingredientId}`;
}

export const pendingConsumption = {
    // 결과를 모르는 소비 요청 { key, quantity }. 없으면 null
    get(fridgeId, ingredientId) {
        try {
            const raw = sessionStorage.getItem(storageKey(fridgeId, ingredientId));
            return raw ? JSON.parse(raw) : null;
        } catch {
            return null;
        }
    },
    save(fridgeId, ingredientId, pending) {
        sessionStorage.setItem(storageKey(fridgeId, ingredientId), JSON.stringify(pending));
    },
    clear(fridgeId, ingredientId) {
        sessionStorage.removeItem(storageKey(fridgeId, ingredientId));
    },
};