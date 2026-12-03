import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { authApi } from '../api/endpoints';
import { useAuth } from '../auth/AuthContext';
import { ErrorNote } from '../components/ui';
import AuthFrame from '../components/AuthFrame';

export default function KakaoCallbackPage() {
  const { status, signIn } = useAuth();
  const navigate = useNavigate();
  const [error, setError] = useState(null);
  // 개발 모드(StrictMode)에선 useEffect가 두 번 실행된다.
  // 인가 코드와 state는 한 번만 쓸 수 있어서, 두 번째 요청은 실패한다. 그래서 한 번만 보낸다.
  const sent = useRef(false);

  useEffect(() => {
    // 앱을 열 때 하는 로그인 복구가 끝난 뒤에 보낸다. 겹치면 복구 응답이 새로 받은 쿠키를 덮을 수 있다.
    if (status === 'restoring' || sent.current) return;
    sent.current = true;

    const params = new URLSearchParams(window.location.search);
    const code = params.get('code');
    const state = params.get('state');

    // 주소창·방문 기록에 인가 코드가 남지 않게 지운다.
    window.history.replaceState(null, '', window.location.pathname);

    if (!code || !state) {
      setError(new Error(params.get('error_description') ?? '카카오 로그인 정보가 올바르지 않습니다. 처음부터 다시 로그인해 주세요.'));
      return;
    }

    authApi
        .kakao(code, state)
        .then((result) => {
          signIn(result);
          navigate(result.nicknameRequired ? '/nickname' : '/fridges', { replace: true });
        })
        .catch(setError);
  }, [status, navigate, signIn]);

  return (
      <AuthFrame title="카카오 로그인">
        {error ? (
            <>
              <ErrorNote error={error} />
              <Link to="/login" className="button">
                로그인 화면으로
              </Link>
            </>
        ) : (
            <p className="muted">로그인하는 중…</p>
        )}
      </AuthFrame>
  );
}