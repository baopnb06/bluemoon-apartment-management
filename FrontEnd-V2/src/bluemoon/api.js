import { MutationObserver } from '@tanstack/react-query'
import { queryClient, transport } from './api-core'

// Adapt the response-shaped client used by the migrated screens. Keep their
// per-screen cancellation semantics and use the same cache as the new views.
function relativePath(path) {
  if (path.startsWith('/api/') || /^https?:/.test(path)) {
    const target = new URL(path, location.origin);
    const origin = import.meta.env.VITE_API_ORIGIN ? new URL(import.meta.env.VITE_API_ORIGIN, location.origin).origin : location.origin;
    if (target.origin !== origin || !target.pathname.startsWith('/api/')) {
      throw new Error('Đường dẫn API không hợp lệ.');
    }
    return target.pathname.slice(4) + target.search;
  }
  return path;
}

function read(path, config = {}) {
  path = relativePath(path);
  if (config.signal || path.startsWith('/auth/')) return transport.get(path, config);
  return queryClient.fetchQuery({
    queryKey: ['business', path, config.params ?? null, config.responseType ?? null],
    queryFn: () => transport.get(path, config),
  });
}

function write(method, path, data, config) {
  path = relativePath(path);
  if (config?.params?.preview || path.startsWith('/auth/')) {
    return transport.request({ ...config, method, url: path, data });
  }
  const observer = new MutationObserver(queryClient, {
    mutationFn: () => transport.request({ ...config, method, url: path, data }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['business'] }),
  });
  return observer.mutate();
}

export const get = read;
export const post = (path, data, config) => write('POST', path, data, config);
export const put = (path, data, config) => write('PUT', path, data, config);
export const patch = (path, data, config) => write('PATCH', path, data, config);
export const remove = (path, config) => write('DELETE', path, undefined, config);

export { queryClient, transport, errorMessage } from './api-core';
export default { get, post, put, patch, delete: remove };
