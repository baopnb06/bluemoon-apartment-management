import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { transport } from '@/bluemoon/api-core';
import { compactParams, errorMessage } from '@/bluemoon/views/admin/residents/residentDisplay';

export default function usePagedList(url, params, revision, formatError = errorMessage) {
  const filters = compactParams(params);
  const query = useQuery({
    queryKey: ['business', url, filters, revision],
    queryFn: async ({ signal }) => (await transport.get(url, { params: filters, signal })).data,
    placeholderData: keepPreviousData,
  });
  return {
    listing: query.data ?? null,
    loading: query.isFetching || query.isPending,
    error: query.isError ? formatError(query.error) : '',
  };
}
