import { Navigate } from 'react-router-dom';
import { jwtDecode } from 'jwt-decode';
import { useEffect, useState } from 'react';

export default function AuthGuard({ children, requiredRole }) {
  const [now, setNow] = useState(Date.now);
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 60_000);
    return () => clearInterval(timer);
  }, []);

  try {
    const token = jwtDecode(localStorage.getItem('token'));
    if (typeof token.exp !== 'number' || token.exp * 1000 <= Math.max(now, Date.now())) {
      return <Navigate to="/auth/sign-in" replace />;
    }
    if (requiredRole && token.role !== requiredRole) {
      return <Navigate to="/user/profile" replace />;
    }
    return children;
  } catch {
    return <Navigate to="/auth/sign-in" replace />;
  }
}
