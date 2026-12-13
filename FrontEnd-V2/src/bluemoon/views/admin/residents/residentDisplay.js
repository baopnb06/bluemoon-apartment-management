export { errorMessage, formatDate, businessToday } from '@/bluemoon/views/admin/households/householdDisplay';

export const apartmentStatuses = {
  OCCUPIED: { label: 'Đang ở', color: 'green' },
  VACANT: { label: 'Trống', color: 'gray' },
  RENT: { label: 'Cho thuê', color: 'purple' },
};

export const apartmentTypes = {
  STANDARD: 'Tiêu chuẩn',
  KIOT: 'Ki-ốt',
  PENHOUSE: 'Căn hộ áp mái',
};

export const residentStatuses = {
  THUONGTRU: { label: 'Thường trú', color: 'green' },
  TAMTRU: { label: 'Tạm trú', color: 'blue' },
  TAMVANG: { label: 'Tạm vắng', color: 'orange' },
};

export const eventTypes = {
  MOVE_IN: 'Chuyển đến',
  MOVE_OUT: 'Chuyển đi',
  RELATIONSHIP_CHANGE: 'Đổi quan hệ chủ hộ',
  TEMPORARY_STAY: 'Tạm trú',
  TEMPORARY_ABSENCE: 'Tạm vắng',
  BIRTH: 'Khai sinh',
  DEATH: 'Khai tử',
  OTHER: 'Khác',
};

export const requestTypes = {
  UPDATE_INFO: 'Cập nhật thông tin',
  COMPLAINT: 'Khiếu nại',
  SUGGESTION: 'Góp ý',
};

export const requestStatuses = {
  PENDING: { label: 'Chờ xử lý', color: 'yellow' },
  APPROVED: { label: 'Đã duyệt', color: 'green' },
  REJECTED: { label: 'Từ chối', color: 'red' },
  RESOLVED: { label: 'Đã giải quyết', color: 'blue' },
};

export const updateInfoFields = {
  fullName: 'Họ tên',
  phone: 'Số điện thoại',
  email: 'Email',
  gender: 'Giới tính',
  birthDate: 'Ngày sinh',
};

export function formatDateTime(value) {
  if (!value) return '—';
  const [date, time = ''] = value.split('T');
  return `${date.split('-').reverse().join('/')} ${time.slice(0, 5)}`.trim();
}

export function compactParams(values) {
  return Object.fromEntries(
    Object.entries(values).filter(([, value]) => value !== '' && value !== null && value !== undefined),
  );
}
