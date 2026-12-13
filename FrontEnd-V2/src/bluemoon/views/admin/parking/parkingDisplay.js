import { useEffect, useState } from 'react';
import api from '@/bluemoon/api';
import { errorMessage } from '@/bluemoon/views/admin/vehicles/vehicleDisplay';

export const lotsEndpoint = '/admin/parking-lots';
export const rentalsEndpoint = '/admin/parking-rentals';
export const householdsEndpoint = '/admin/vehicles/households';

export const lotStatuses = {
  AVAILABLE: { label: 'Có thể sử dụng', color: 'green' },
  OUT_OF_SERVICE: { label: 'Ngừng sử dụng', color: 'gray' },
};

export const rentalStatuses = {
  RESERVED: { label: 'Đã đặt chỗ', color: 'blue' },
  ACTIVE: { label: 'Đã kích hoạt', color: 'green' },
  ENDED: { label: 'Đã kết thúc', color: 'gray' },
  CANCELLED: { label: 'Đã hủy', color: 'red' },
};

export function withQuery(endpoint, values) {
  const query = new URLSearchParams(Object.entries(values).filter(([, value]) => value !== '' && value != null)).toString();
  return endpoint + (query ? '?' + query : '');
}

export function useParkingQuery(url) {
  const [result, setResult] = useState(null);
  const [revision, setRevision] = useState(0);
  useEffect(() => {
    if (!url) return;
    const controller = new AbortController();
    api.get(url, { signal: controller.signal })
      .then(({ data }) => {
        if (!controller.signal.aborted) setResult({ url, revision, data });
      })
      .catch((error) => {
        if (!controller.signal.aborted) setResult({ url, revision, error: errorMessage(error) });
      });
    return () => controller.abort();
  }, [url, revision]);
  const current = url && result?.url === url && result.revision === revision ? result : null;
  return {
    data: current?.data, error: current?.error, loading: Boolean(url && !current),
    reload: () => setRevision((revision) => revision + 1),
  };
}

export function rentalPeriod(rental, today) {
  if (rental.status === 'CANCELLED') return '—';
  if (rental.status === 'ENDED') return 'Đã qua kỳ';
  if (rental.startsOn > today) return 'Chưa đến kỳ';
  if (rental.endsOn && rental.endsOn <= today) return 'Đã qua kỳ';
  if (rental.effective) return 'Đang hiệu lực';
  return rental.canActivate ? 'Chờ kích hoạt' : 'Quá ngày kích hoạt';
}
