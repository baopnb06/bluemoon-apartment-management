import { Navigate } from './navigation';
import { homeFor, readSession } from './session';

export default function AuthGuard({ children, requiredRole, signInPath = '/auth/sign-in' }) {
  const session = readSession();
  if (!session) return <Navigate to={signInPath} replace />;
  if (requiredRole && session.role !== requiredRole) return <Navigate to={homeFor(session.role)} replace />;
  return children;
}
