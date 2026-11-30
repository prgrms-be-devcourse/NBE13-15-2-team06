import { useEffect, useState } from 'react';
import { historyApi } from '../../api/endpoints';
import { Empty, ErrorNote, Loading } from '../../components/ui';
import { ACTION_LABEL, formatDateTime } from '../../components/format';

export default function HistoryTab({ fridgeId }) {
  const [histories, setHistories] = useState(null);
  const [nextPage, setNextPage] = useState(null); // 다음에 불러올 페이지. 없으면 null
  const [error, setError] = useState(null);

  const load = async (page, loaded) => {
    setError(null);
    try {
      const data = await historyApi.byGroup(fridgeId, page);
      setHistories([...loaded, ...data.content]);
      setNextPage(data.hasNext ? page + 1 : null);
    } catch (e) {
      setError(e);
    }
  };

  useEffect(() => {
    setHistories(null);
    load(0, []);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [fridgeId]);

  if (!histories && !error) return <Loading />;

  return (
    <>
      <ErrorNote error={error} />
      {histories?.length === 0 && <Empty>아직 기록이 없어요. 식재료를 먹거나 버리면 여기에 남아요.</Empty>}
      <ol className="timeline">
        {histories?.map((h) => (
          <li key={h.id}>
            <time className="timeline__time">{formatDateTime(h.createdAt)}</time>
            <span>
              <strong>{h.nickname ?? '알 수 없음'}</strong>님이 {h.ingredientName}을(를){' '}
              {ACTION_LABEL[h.action] ?? h.action}
              {h.quantityChange != null && h.quantityChange !== 0 && (
                <span className="muted"> ({h.quantityChange > 0 ? `+${h.quantityChange}` : h.quantityChange})</span>
              )}
            </span>
          </li>
        ))}
      </ol>
      {nextPage != null && (
        <button type="button" className="button button--quiet" onClick={() => load(nextPage, histories ?? [])}>
          더 보기
        </button>
      )}
    </>
  );
}
