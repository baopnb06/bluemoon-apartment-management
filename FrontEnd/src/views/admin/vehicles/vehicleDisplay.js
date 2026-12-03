export const endpoint = '/admin/vehicles';

export const types = { MOTORBIKE: 'Xe máy', CAR: 'Ô tô' };
export const statuses = {
  SCHEDULED: { label: 'Chờ hiệu lực', color: 'blue' },
  ACTIVE: { label: 'Đang hiệu lực', color: 'green' },
  ENDED: { label: 'Đã kết thúc', color: 'gray' },
};

export function householdLabel(household) {
  return household.householdCode + ' · ' + household.apartmentNumber;
}

export function formatDate(value) {
  return value ? value.split('-').reverse().join('/') : '—';
}

export function businessToday() {
  return new Intl.DateTimeFormat('sv-SE', {
    timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit',
  }).format(new Date());
}

export function errorMessage(error) {
  const response = error.response;
  if (response?.status === 403) return 'Bạn cần quyền quản trị để thao tác.';
  if (response?.data?.detail) return response.data.detail;
  if (response?.status === 400) return 'Vui lòng kiểm tra định dạng dữ liệu.';
  return 'Không thể xử lý yêu cầu. Vui lòng thử lại.';
}
