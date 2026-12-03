import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from './AuthContext';

// 토큰이 없으면 로그인으로, 닉네임이 없으면 닉네임 설정으로 보낸다.
// 새로고침 직후에는 쿠키로 로그인을 되살리는 중이라 잠깐 기다린다.
export default function RequireAuth({ children }) {
  const { token, status, me } = useAuth();
  const location = useLocation();

  if (status === 'restoring') {
    return (
        <p className="restoring" role="status">
          로그인 정보를 확인하는 중…
        </p>
    );
  }
  if (!token) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  if (me && me.nickname == null && location.pathname !== '/nickname') {
    return <Navigate to="/nickname" replace />;
  }
  return children;
}