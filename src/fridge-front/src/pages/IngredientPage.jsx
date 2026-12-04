import { useEffect, useRef, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { isOutcomeUnknown } from '../api/client';
import { fridgeApi, ingredientApi, memberApi } from '../api/endpoints';
import { createIdempotencyKey, pendingConsumption } from '../api/idempotency';
import { useLoad } from '../api/useLoad';
import { useAuth } from '../auth/AuthContext';
import ExpiryTape from '../components/ExpiryTape';
import { Empty, ErrorNote, Field, Loading } from '../components/ui';
import { ACTION_LABEL, formatDate, formatDateTime, isAdminRole, STATUS_LABEL } from '../components/format';

export default function IngredientPage() {
    const { fridgeId, ingredientId } = useParams();
    const { me } = useAuth();
    const { data: item, error, loading, setData, reload } = useLoad(
        () => ingredientApi.get(fridgeId, ingredientId),
        [fridgeId, ingredientId],
    );
    const { data: fridge } = useLoad(() => fridgeApi.get(fridgeId), [fridgeId]);
    const { data: members } = useLoad(() => memberApi.list(fridgeId), [fridgeId]);
    const histories = useLoad(() => ingredientApi.histories(fridgeId, ingredientId), [fridgeId, ingredientId]);

    // 이미 다 먹었거나 버린 식재료라면, 결과를 모르던 소비 요청을 더 재시도할 이유가 없다.
    useEffect(() => {
        if (item && item.status !== 'STORED') {
            pendingConsumption.clear(fridgeId, item.id);
        }
    }, [fridgeId, item]);

    if (loading && !item) return <Loading />;
    if (error) return <ErrorNote error={error} />;

    const owner = members?.find((m) => m.userId === item.ownerId);
    const isStored = item.status === 'STORED';

    // 서버 권한 규칙과 같게 맞춘다. 버튼을 미리 숨겨서 403을 보지 않게 하려는 용도이고, 최종 판단은 서버가 한다.
    const isOwner = me != null && item.ownerId === me.userId;
    const isAdmin = isAdminRole(fridge?.myRole); // 관리자·슈퍼 관리자
    const canConsume = item.shared || isOwner;
    const canManage = isAdmin || (!item.shared && isOwner); // 버리기, 메모, 공동·개인 전환
    const canEdit = item.shared ? isAdmin : isOwner; // 이름·기한 등 정보 수정

    // 변경 API는 바뀐 식재료를 돌려주니, 화면을 그 값으로 바로 갱신하고 기록도 다시 불러온다.
    const applyChange = (updated) => {
        setData(updated);
        histories.reload();
    };
    const refreshAll = () => {
        reload();
        histories.reload();
    };

    return (
        <>
            <Link to={`/fridges/${fridgeId}`} className="back-link">
                냉장고로 돌아가기
            </Link>

            <div className="ingredient-layout">
                <section className="label-sheet">
                    <ExpiryTape expiresAt={item.expiresAt} status={item.status} size="large" />
                    <h1 className="label-sheet__name">{item.name}</h1>
                    <p className="label-sheet__qty">
                        {item.quantity}
                        {item.unit ?? ''} 남음
                    </p>
                    <dl className="facts">
                        <dt>상태</dt>
                        <dd>{STATUS_LABEL[item.status] ?? item.status}</dd>
                        <dt>소비기한</dt>
                        <dd>{formatDate(item.expiresAt)}</dd>
                        <dt>구매일</dt>
                        <dd>{formatDate(item.purchasedAt)}</dd>
                        <dt>보관</dt>
                        <dd>{item.storageType ?? '-'}</dd>
                        <dt>주인</dt>
                        <dd>{item.shared ? '모두 같이' : owner?.nickname ?? '알 수 없음'}</dd>
                        <dt>알림</dt>
                        <dd>{item.notifyDaysBefore != null ? `기한 ${item.notifyDaysBefore}일 전` : '-'}</dd>
                        {item.memo && (
                            <>
                                <dt>메모</dt>
                                <dd>{item.memo}</dd>
                            </>
                        )}
                    </dl>
                </section>

                <aside className="action-panel">
                    {!isStored && (
                        <p className="muted">
                            {item.status === 'CONSUMED' ? '다 먹은 식재료예요.' : '버린 식재료예요.'} 기록은 아래에서 볼 수 있어요.
                        </p>
                    )}
                    {isStored && canConsume && (
                        <ConsumeSection fridgeId={fridgeId} item={item} onChange={applyChange} onRefresh={refreshAll} />
                    )}
                    {isStored && canManage && <StatusSection fridgeId={fridgeId} item={item} onChange={applyChange} />}
                    {isStored && !canConsume && !canManage && (
                        <p className="muted">다른 사람의 개인 식재료라 먹거나 버릴 수 없어요.</p>
                    )}
                </aside>
            </div>

            {(canManage || canEdit) && (
                <section className="section">
                    <h2 className="section__title">관리</h2>
                    {canManage && <MemoSection fridgeId={fridgeId} item={item} onChange={applyChange} />}
                    {canManage && <OwnershipSection fridgeId={fridgeId} item={item} onChange={applyChange} />}
                    {canEdit && <EditSection fridgeId={fridgeId} item={item} onChange={applyChange} />}
                </section>
            )}

            <section className="section">
                <h2 className="section__title">기록</h2>
                <ErrorNote error={histories.error} />
                {histories.data?.length === 0 && <Empty>아직 기록이 없어요.</Empty>}
                <ol className="timeline">
                    {histories.data?.map((h) => (
                        <li key={h.id}>
                            <time className="timeline__time">{formatDateTime(h.createdAt)}</time>
                            <span>
                {members?.find((m) => m.userId === h.userId)?.nickname ?? '알 수 없음'}님이{' '}
                                {ACTION_LABEL[h.action] ?? h.action}
                                {h.quantityChange != null && h.quantityChange !== 0 && (
                                    <span className="muted"> ({h.quantityChange})</span>
                                )}
              </span>
                        </li>
                    ))}
                </ol>
            </section>
        </>
    );
}

function useAction(onChange) {
    const [error, setError] = useState(null);
    const run = async (action) => {
        setError(null);
        try {
            onChange(await action());
            return true;
        } catch (e) {
            setError(e);
            return false;
        }
    };
    return { error, run };
}

/**
 * 먹은 만큼 빼기.
 *
 * 1. 새로 소비할 때마다 요청 키를 새로 만들어 Idempotency-Key 헤더로 보낸다. 응답을 기다리는 동안 버튼은 잠근다.
 * 2. 성공하면 응답의 남은 수량을 바로 보여 주고 키를 버린다. 다음 소비는 새 키로 보낸다.
 * 3. 응답을 못 받으면(네트워크 끊김, 시간 초과, 5xx) 서버가 수량을 줄였는지 알 수 없다.
 *    그 키와 수량을 그대로 보관하고, 재시도할 때 같은 키·같은 수량으로 보낸다.
 *    서버는 이미 처리한 키면 수량을 다시 줄이지 않고 처음 결과를 돌려준다.
 * 4. 서버가 분명히 거절하면(4xx: 수량 부족 등) 수량은 줄지 않았으니 키를 버린다.
 */
function ConsumeSection({ fridgeId, item, onChange, onRefresh }) {
    const [pending, setPending] = useState(() => pendingConsumption.get(fridgeId, item.id));
    const [quantity, setQuantity] = useState(pending?.quantity ?? 1);
    const [submitting, setSubmitting] = useState(false);
    const [error, setError] = useState(null);
    // 버튼을 아주 빠르게 두 번 누르면 화면이 잠기기 전에 두 번째 클릭이 들어올 수 있어서, 렌더링과 상관없는 값으로 한 번 더 막는다.
    const inFlight = useRef(false);
    const unit = item.unit ?? '';

    const finish = () => {
        pendingConsumption.clear(fridgeId, item.id);
        setPending(null);
    };

    const consume = async (amount) => {
        if (inFlight.current) return;
        inFlight.current = true;

        // 결과를 모르는 요청이 남아 있으면 그 키와 수량을 그대로 다시 보낸다.
        const attempt = pending ?? { key: createIdempotencyKey(), quantity: amount };
        setSubmitting(true);
        setError(null);

        try {
            const updated = await ingredientApi.consume(fridgeId, item.id, attempt.quantity, attempt.key);
            finish();
            setQuantity(1);
            onChange(updated);
        } catch (e) {
            if (isOutcomeUnknown(e)) {
                pendingConsumption.save(fridgeId, item.id, attempt);
                setPending(attempt);
                setQuantity(attempt.quantity);
            } else {
                finish();
                setError(e);
            }
        } finally {
            inFlight.current = false;
            setSubmitting(false);
        }
    };

    const handleSubmit = (event) => {
        event.preventDefault();
        consume(Number(quantity));
    };

    // 재시도하지 않고 서버의 실제 남은 양을 확인한다. 이미 반영됐다면 줄어든 수량이 보인다.
    const giveUpAndCheck = () => {
        finish();
        setQuantity(1);
        onRefresh();
    };

    if (pending) {
        return (
            <div className="panel-block">
                <h2 className="panel-block__title">먹었어요</h2>
                <div className="unknown-result" role="alert">
                    <p className="unknown-result__title">
                        {pending.quantity}
                        {unit} 소비가 반영됐는지 확인하지 못했어요.
                    </p>
                    <p className="unknown-result__body">
                        서버에 이미 반영됐을 수도 있어요. 같은 요청으로 다시 보내면 수량이 두 번 빠지지 않아요.
                    </p>
                    <button type="button" className="button" disabled={submitting} onClick={() => consume(pending.quantity)}>
                        {submitting
                            ? '다시 보내는 중…'
                            : `${pending.quantity}${unit} 소비 다시 보내기`}
                    </button>
                    <button
                        type="button"
                        className="link-button link-button--underline"
                        disabled={submitting}
                        onClick={giveUpAndCheck}
                    >
                        다시 보내지 않고 남은 양 확인하기
                    </button>
                </div>
            </div>
        );
    }

    return (
        <div className="panel-block">
            <h2 className="panel-block__title">먹었어요</h2>
            <form className="inline-form" onSubmit={handleSubmit}>
                <input
                    type="number"
                    min="1"
                    max={item.quantity}
                    value={quantity}
                    onChange={(e) => setQuantity(e.target.value)}
                    disabled={submitting}
                    aria-label="먹은 양"
                />
                <span className="unit">{unit}</span>
                <button type="submit" className="button" disabled={submitting}>
                    {submitting ? '반영하는 중…' : '먹은 만큼 빼기'}
                </button>
            </form>
            <button
                type="button"
                className="link-button link-button--underline"
                disabled={submitting}
                onClick={() => consume(item.quantity)}
            >
                남은 {item.quantity}
                {unit} 전부 먹음
            </button>
            <ErrorNote error={error} />
        </div>
    );
}

function StatusSection({ fridgeId, item, onChange }) {
    const { error, run } = useAction(onChange);

    const handleDiscard = () => {
        if (!window.confirm(`${item.name}을(를) 버린 것으로 처리할까요?`)) return;
        run(() => ingredientApi.updateStatus(fridgeId, item.id, 'DISCARDED'));
    };

    return (
        <div className="panel-block">
            <h2 className="panel-block__title">버리기</h2>
            <p className="muted">상했거나 기한이 지나 버렸다면 기록해 두세요. 되돌릴 수 없어요.</p>
            <button type="button" className="button button--danger-quiet" onClick={handleDiscard}>
                버림으로 처리
            </button>
            <ErrorNote error={error} />
        </div>
    );
}

function MemoSection({ fridgeId, item, onChange }) {
    const [memo, setMemo] = useState(item.memo ?? '');
    const { error, run } = useAction(onChange);

    const handleSubmit = (event) => {
        event.preventDefault();
        run(() => ingredientApi.updateMemo(fridgeId, item.id, memo));
    };

    return (
        <div className="sub-block">
            <h3 className="sub-block__title">메모</h3>
            <form className="inline-form" onSubmit={handleSubmit}>
                <input
                    value={memo}
                    onChange={(e) => setMemo(e.target.value)}
                    maxLength={255}
                    placeholder="예: 반은 찌개용"
                    aria-label="메모"
                />
                <button type="submit" className="button button--quiet">
                    메모 저장
                </button>
            </form>
            <ErrorNote error={error} />
        </div>
    );
}

function OwnershipSection({ fridgeId, item, onChange }) {
    const { error, run } = useAction(onChange);

    return (
        <div className="sub-block">
            <h3 className="sub-block__title">누구 거예요?</h3>
            <label className="check">
                <input
                    type="checkbox"
                    checked={item.shared}
                    onChange={(e) => run(() => ingredientApi.updateOwnership(fridgeId, item.id, e.target.checked))}
                />
                모두 같이 먹는 식재료
            </label>
            <ErrorNote error={error} />
        </div>
    );
}

function EditSection({ fridgeId, item, onChange }) {
    const [form, setForm] = useState({
        name: item.name,
        unit: item.unit ?? '',
        storageType: item.storageType ?? '',
        purchasedAt: item.purchasedAt ?? '',
        expiresAt: item.expiresAt ?? '',
        notifyDaysBefore: item.notifyDaysBefore ?? '',
    });
    const { error, run } = useAction(onChange);
    const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });

    const handleSubmit = (event) => {
        event.preventDefault();
        run(() =>
            ingredientApi.update(fridgeId, item.id, {
                name: form.name.trim(),
                unit: form.unit || null,
                storageType: form.storageType || null,
                purchasedAt: form.purchasedAt || null,
                expiresAt: form.expiresAt || null,
                notifyDaysBefore: form.notifyDaysBefore === '' ? null : Number(form.notifyDaysBefore),
            }),
        );
    };

    return (
        <details className="sub-block disclosure">
            <summary>정보 고치기</summary>
            <form className="grid-form" onSubmit={handleSubmit}>
                <Field label="이름">
                    <input value={form.name} onChange={set('name')} maxLength={50} required />
                </Field>
                <Field label="단위">
                    <input value={form.unit} onChange={set('unit')} maxLength={10} />
                </Field>
                <Field label="보관">
                    <input value={form.storageType} onChange={set('storageType')} maxLength={20} />
                </Field>
                <Field label="구매일">
                    <input type="date" value={form.purchasedAt} onChange={set('purchasedAt')} />
                </Field>
                <Field label="소비기한">
                    <input type="date" value={form.expiresAt} onChange={set('expiresAt')} />
                </Field>
                <Field label="며칠 전에 알림">
                    <input type="number" min="0" value={form.notifyDaysBefore} onChange={set('notifyDaysBefore')} />
                </Field>
                <div className="grid-form__actions">
                    <ErrorNote error={error} />
                    <button type="submit" className="button">
                        변경 저장
                    </button>
                </div>
            </form>
        </details>
    );
}