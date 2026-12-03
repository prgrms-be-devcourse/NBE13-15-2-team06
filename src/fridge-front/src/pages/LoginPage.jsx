import { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { authApi } from '../api/endpoints';
import { useAuth } from '../auth/AuthContext';
import { ErrorNote, Field, Notice } from '../components/ui';
import AuthFrame from '../components/AuthFrame';

export default function LoginPage() {
  const { token, status, signIn, expired } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [kakaoStarting, setKakaoStarting] = useState(false);

  if (token) return <Navigate to="/fridges" replace />;
  // 쿠키로 로그인을 되살리는 중에는 폼을 보여 주지 않는다.
  // 그 사이에 로그인하면, 늦게 끝난 복구 요청과 새 로그인이 엇갈릴 수 있다.
  if (status === 'restoring') {
    return (
        <AuthFrame title="로그인">
          <p className="muted" role="status">로그인 정보를 확인하는 중…</p>
        </AuthFrame>
    );
  }

  // 서버에서 state가 붙은 카카오 로그인 주소를 받아 이동한다.
  // state는 서버가 HttpOnly 쿠키로도 심어 두고, 돌아왔을 때 두 값이 같은지 확인한다.
  const handleKakao = async () => {
    setKakaoStarting(true);
    setError(null);
    try {
      const { authorizeUrl } = await authApi.kakaoAuthorizeUrl();
      window.location.assign(authorizeUrl);
    } catch (e) {
      setError(e);
      setKakaoStarting(false);
    }
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      const result = await authApi.login(email, password);
      signIn(result);
      navigate(result.nicknameRequired ? '/nickname' : location.state?.from ?? '/fridges', { replace: true });
    } catch (e) {
      setError(e);
    } finally {
      setSubmitting(false);
    }
  };

  return (
      <AuthFrame title="로그인" lead="같이 쓰는 냉장고, 뭐가 언제까지인지 한눈에 봐요.">
        {expired && <Notice>로그인이 만료됐습니다. 다시 로그인해 주세요.</Notice>}
        {location.state?.notice && <Notice>{location.state.notice}</Notice>}

        <form className="stack" onSubmit={handleSubmit}>
          <Field label="이메일">
            <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} autoComplete="email" required />
          </Field>
          <Field label="비밀번호">
            <input
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                autoComplete="current-password"
                required
            />
          </Field>
          <ErrorNote error={error} />
          <button type="submit" className="button" disabled={submitting}>
            {submitting ? '로그인 중…' : '로그인'}
          </button>
        </form>

        <div className="divider">
          <span>또는</span>
        </div>

        <button type="button" className="button button--kakao" onClick={handleKakao} disabled={kakaoStarting}>
          {kakaoStarting ? '카카오로 이동 중…' : '카카오로 로그인'}
        </button>

        <p className="auth__switch">
          처음이신가요? <Link to="/signup">회원가입</Link>
        </p>
      </AuthFrame>
  );
}