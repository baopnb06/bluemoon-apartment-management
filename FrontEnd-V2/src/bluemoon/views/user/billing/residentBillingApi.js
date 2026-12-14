import api from '@/bluemoon/api';

export const extractApiError = (error, fallback = 'Không thể tải dữ liệu.') => {
  const data = error?.response?.data;
  if (typeof data === 'string' && data.trim()) {
    return data;
  }
  if (data?.detail) {
    return data.detail;
  }
  if (data?.message) {
    return data.message;
  }
  return fallback;
};

export const fetchResidentBillingOverview = async (householdId, signal) => {
  const params = householdId ? { householdId } : {};
  const response = await api.get('/user/billing/overview', { params, signal });
  return response.data;
};

export const fetchResidentInvoice = async (id, signal) =>
  (await api.get(`/user/billing/invoices/${encodeURIComponent(id)}`, { signal })).data;

export const fetchInvoiceQr = async (invoiceId, signal) => {
  const response = await api.get(`/user/billing/invoices/${encodeURIComponent(invoiceId)}/qr`, { signal });
  return response.data;
};

export const fetchDemoContributionAvailability = async (signal) =>
  (await api.get('/user/billing/demo-contributions', { signal })).data;

export const requestContributionQr = async (payload) =>
  (await api.post('/user/billing/demo-contributions', payload)).data;

const demoPaymentPath = (token) => `/user/billing/demo-payments/${encodeURIComponent(token)}`;

export const fetchDemoInvoice = async (token, signal) => (await api.get(demoPaymentPath(token), { signal })).data;

export const fetchDemoStatus = async (token, signal) => (await api.get(`${demoPaymentPath(token)}/status`, { signal })).data;

export const confirmDemoInvoice = async (token) => (await api.post(demoPaymentPath(token))).data;
export const markResidentNotificationRead = async (notificationId) => {
  const response = await api.post(`/user/notifications/${encodeURIComponent(notificationId)}/read`);
  return response.data;
};

export const markAllResidentNotificationsRead = async () => {
  const response = await api.post('/user/notifications/read-all');
  return response.data;
};
