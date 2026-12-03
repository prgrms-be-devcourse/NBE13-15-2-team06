import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { restoreSession, tokenStore } from '../api/client';
import { authApi, userApi } from '../api/endpoints';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => tokenStore.get());
  // Access Token은 메모리에만 있어서 새로고침하면 비어 있다. 쿠키로 되살리는 동안은 'restoring'
  const [status, setStatus] = useState(() => (tokenStore.get() ? 'ready' : 'restoring'));
  const [me, setMe] = useState(null);
  const [expired, setExpired] = useState(false);

  useEffect(() => {
    let active = true;
    restoreSession().then(() => {
      if (!active) return;
      setToken(tokenStore.get());
      setStatus('ready');
    });
    return () => {
      active = false;
    };
  }, []);

  const refreshMe = useCallback(async () => {
    if (!tokenStore.get()) {
      setMe(null);
      return null;
    }
    const profile = await userApi.me();
    setMe(profile);
    return profile;
  }, []);

  useEffect(() => {
    refreshMe().catch(() => {});
  }, [token, refreshMe]);

  useEffect(() => {
    // 재발급까지 실패했다 → 로그인 화면으로
    const onExpired = () => {
      setToken(null);
      setMe(null);
      setExpired(true);
    };
    // 다른 탭에서 로그인·재발급했다 → 같은 세션의 토큰을 이어받는다
    const onToken = () => {
      setToken(tokenStore.get());
      setExpired(false);
      setStatus('ready');
    };
    // 다른 탭에서 로그아웃했다
    const onLogout = () => {
      setToken(null);
      setMe(null);
    };
    window.addEventListener('auth:expired', onExpired);
    window.addEventListener('auth:token', onToken);
    window.addEventListener('auth:logout', onLogout);
    return () => {
      window.removeEventListener('auth:expired', onExpired);
      window.removeEventListener('auth:token', onToken);
      window.removeEventListener('auth:logout', onLogout);
    };
  }, []);

  // 로그인·카카오 로그인 응답을 그대로 받는다. Refresh Token은 서버가 쿠키로 이미 넣어 두었다.
  const signIn = useCallback((result) => {
    tokenStore.set(result.accessToken);
    setExpired(false);
    setStatus('ready');
    setToken(result.accessToken);
  }, []);

  const signOut = useCallback(async () => {
    try {
      await authApi.logout();
    } catch {
      // 서버가 이 기기의 세션을 지우고 Refresh Token 쿠키를 삭제한다.
      // 요청이 실패해도 이 탭의 토큰은 버린다.
    }
    tokenStore.clear({ broadcast: true });
    setToken(null);
    setMe(null);
  }, []);

  return (
      <AuthContext.Provider value={{ token, status, me, expired, signIn, signOut, refreshMe }}>
        {children}
      </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}