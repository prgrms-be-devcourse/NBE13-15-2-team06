import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { notificationApi } from '../api/endpoints';
import { Empty, ErrorNote, Loading } from '../components/ui';
import { formatDate, formatDateTime } from '../components/format';

const TYPE_LABEL = { EXPIRING_SOON: '기한 임박', EXPIRED: '기한 지남' };

export default function NotificationsPage() {
    const [notifications, setNotifications] = useState(null);
    const [nextCursor, setNextCursor] = useState(null); // 다음 페이지를 불러올 커서. 없으면 null
    const [loadingMore, setLoadingMore] = useState(false);
    const [error, setError] = useState(null);

    // 알림은 커서 방식으로 나눠서 온다: { content, nextCursor, hasNext }
    const load = async (cursor, loaded) => {
        setError(null);
        setLoadingMore(true);
        try {
            const data = await notificationApi.list(cursor);
            setNotifications([...loaded, ...data.content]);
            setNextCursor(data.hasNext ? data.nextCursor : null);
        } catch (e) {
            setError(e);
            if (!loaded.length) setNotifications([]);
        } finally {
            setLoadingMore(false);
        }
    };

    useEffect(() => {
        load(undefined, []);
    }, []);

    const markRead = async (id) => {
        try {
            await notificationApi.read(id);
            setNotifications((list) => list.map((n) => (n.notificationId === id ? { ...n, isRead: true } : n)));
        } catch {
            // 읽음 처리에 실패해도 이동은 계속한다.
        }
    };

    return (
        <>
            <h1 className="page__title">알림</h1>
            {notifications === null && <Loading />}
            <ErrorNote error={error} />
            {notifications?.length === 0 && !error && (
                <Empty>새 알림이 없어요. 기한이 다가오면 여기로 알려 드릴게요.</Empty>
            )}
            {notifications?.length > 0 && (
                <ul className="rows">
                    {notifications.map((n) => (
                        <li key={n.notificationId}>
                            <Link
                                to={n.ingredientId ? `/fridges/${n.groupId}/ingredients/${n.ingredientId}` : `/fridges/${n.groupId}`}
                                className={`row row--link${n.isRead ? ' is-read' : ''}`}
                                onClick={() => !n.isRead && markRead(n.notificationId)}
                            >
                <span className={`badge badge--${n.type === 'EXPIRED' ? 'gone' : 'soon'}`}>
                  {TYPE_LABEL[n.type] ?? n.type}
                </span>
                                <span className="row__main">{n.message}</span>
                                <span className="row__meta">
                  {n.expiresAt && <span>기한 {formatDate(n.expiresAt)}</span>}
                                    <span>{formatDateTime(n.createdAt)}</span>
                </span>
                            </Link>
                        </li>
                    ))}
                </ul>
            )}
            {nextCursor != null && (
                <div className="more">
                    <button
                        type="button"
                        className="button button--quiet"
                        disabled={loadingMore}
                        onClick={() => load(nextCursor, notifications ?? [])}
                    >
                        {loadingMore ? '불러오는 중…' : '알림 더 보기'}
                    </button>
                </div>
            )}
        </>
    );
}