import { forwardRef, useCallback } from 'react';
import { Link as RouterLink, Navigate as RouterNavigate, useLocation as useRouterLocation, useNavigate as useRouterNavigate, useParams as useRouterParams } from '@tanstack/react-router';

function destination(to) {
  const url = new URL(to, window.location.origin);
  return { to: url.pathname, search: Object.fromEntries(url.searchParams), hash: url.hash.slice(1) };
}

export const Link = forwardRef(function Link({ to, state, replace, ...props }, ref) {
  return <RouterLink ref={ref} {...destination(to)} state={state} replace={replace} {...props} />;
});

export function Navigate({ to, state, replace }) {
  return <RouterNavigate {...destination(to)} state={state} replace={replace} />;
}

export function useNavigate() {
  const navigate = useRouterNavigate();
  return useCallback((to, options = {}) => {
    if (typeof to === 'number') {
      window.history.go(to);
      return;
    }
    return navigate({ ...destination(to), ...options });
  }, [navigate]);
}

export function useLocation() {
  const location = useRouterLocation();
  return { ...location, search: location.searchStr };
}

export function useParams() {
  return useRouterParams({ strict: false });
}

export function useSearchParams() {
  const { pathname, search } = useLocation();
  const navigate = useNavigate();
  const params = new URLSearchParams(search);
  return [params, (next, options) => {
    const value = typeof next === 'function' ? next(params) : next;
    navigate(`${pathname}?${new URLSearchParams(value)}`, options);
  }];
}
