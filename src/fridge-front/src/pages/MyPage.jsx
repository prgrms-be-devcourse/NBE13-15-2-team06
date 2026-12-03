import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { userApi } from '../api/endpoints';
import { useAuth } from '../auth/AuthContext';
import { ErrorNote, Field, Loading, Notice } from '../components/ui';
import { formatDate } from '../components/format';

export default function MyPage() {
  const { me } = useAuth();
  if (!me) return <Loading />;

  return (
      <>
        <h1 className="page__title">내 정보</h1>

        <section className="section">
          <dl className="facts">
            <dt>닉네임</dt>
            <dd>
              {me.nickname} <Link to="/nickname">변경</Link>
            </dd>
            <dt>로그인 방식</dt>
            <dd>{me.loginType === 'KAKAO' ? '카카오' : '이메일'}</dd>
            {me.email && (
                <>
                  <dt>이메일</dt>
                  <dd>{me.email}</dd>
                </>
            )}
            <dt>가입일</dt>
            <dd>{formatDate(me.createdAt)}</dd>
          </dl>
        </section>

        <NotificationTimeSection />
        {me.loginType === 'LOCAL' && <PasswordSection />}
      </>
  );
}

// 서버가 알림 시각을 분 단위로 받는다(notification.scheduler.time-unit-minutes = 1, 스케줄러는 매분 실행).
// 브라우저 시간 입력(step 60초)으로 시:분을 고르고 "HH:mm"으로 보낸다. 초는 서버가 받지 않으므로 보내지 않는다.
const DEFAULT_TIME = '09:00';

function NotificationTimeSection() {
  const [time, setTime] = useState('');
  const [savedTime, setSavedTime] = useState('');
  const [error, setError] = useState(null);
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);

  useEffect(() => {
    userApi
        .getNotificationTime()
        .then((data) => {
          // 서버는 "09:30:00"처럼 초까지 주므로 시:분만 쓴다.
          const value = data?.notifyTime?.slice(0, 5) ?? DEFAULT_TIME;
          setTime(value);
          setSavedTime(value);
        })
        .catch(setError);
  }, []);

  const handleChange = (event) => {
    setTime(event.target.value);
    setSaved(false);
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (!time) return;
    setError(null);
    setSaved(false);
    setSaving(true);
    try {
      const result = await userApi.updateNotificationTime(time);
      const value = result?.notifyTime?.slice(0, 5) ?? time;
      setTime(value);
      setSavedTime(value);
      setSaved(true);
    } catch (e) {
      setError(e);
    } finally {
      setSaving(false);
    }
  };

  return (
      <section className="section">
        <h2 className="section__title">알림 받을 시간</h2>
        <p className="muted">소비기한이 다가온 식재료를 매일 이 시간에 알려 드려요. 모든 냉장고에 똑같이 적용돼요.</p>
        <form className="inline-form" onSubmit={handleSubmit}>
          <input
              type="time"
              step="60"
              value={time}
              onChange={handleChange}
              required
              aria-label="알림 시간"
          />
          <button type="submit" className="button button--quiet" disabled={saving || !time || time === savedTime}>
            {saving ? '저장 중…' : '시간 저장'}
          </button>
        </form>
        <ErrorNote error={error} />
        {saved && <Notice>매일 {savedTime}에 알려 드릴게요.</Notice>}
      </section>
  );
}

function PasswordSection() {
  const { signOut } = useAuth();
  const navigate = useNavigate();
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [error, setError] = useState(null);

  // 비밀번호를 바꾸면 서버가 모든 기기의 로그인을 끊는다. 이 기기도 바로 로그아웃하고 다시 로그인하게 한다.
  const handleSubmit = async (event) => {
    event.preventDefault();
    setError(null);
    try {
      await userApi.updatePassword(currentPassword, newPassword);
      await signOut();
      navigate('/login', {
        replace: true,
        state: { notice: '비밀번호를 변경했어요. 새 비밀번호로 다시 로그인해 주세요.' },
      });
    } catch (e) {
      setError(e);
    }
  };

  return (
      <section className="section">
        <h2 className="section__title">비밀번호 변경</h2>
        <form className="stack stack--narrow" onSubmit={handleSubmit}>
          <Field label="현재 비밀번호">
            <input
                type="password"
                value={currentPassword}
                onChange={(e) => setCurrentPassword(e.target.value)}
                autoComplete="current-password"
                required
            />
          </Field>
          <Field label="새 비밀번호" hint="8~20자, 영문·숫자·특수문자를 모두 포함">
            <input
                type="password"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                autoComplete="new-password"
                required
            />
          </Field>
          <p className="field__hint">변경하면 모든 기기에서 로그아웃돼요.</p>
          <ErrorNote error={error} />
          <button type="submit" className="button">
            비밀번호 변경
          </button>
        </form>
      </section>
  );
}