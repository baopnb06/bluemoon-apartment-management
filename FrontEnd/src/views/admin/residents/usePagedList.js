import { useEffect, useState } from 'react';
import api from 'services/apiConfig';
import { compactParams, errorMessage } from './residentDisplay';

export default function usePagedList(url, params, revision, formatError = errorMessage) {
  const [listing, setListing] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const key = JSON.stringify(params);

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    setError('');
    api.get(url, { params: compactParams(JSON.parse(key)), signal: controller.signal })
      .then(({ data }) => {
        if (!controller.signal.aborted) setListing(data);
      })
      .catch((err) => {
        if (!controller.signal.aborted) setError(formatError(err));
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [url, key, revision, formatError]);

  return { listing, loading, error };
}
