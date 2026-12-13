import api from 'services/apiConfig';

export const extractApiError = (error, fallback = 'Không thể xử lý yêu cầu.') => {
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

export const listFeeTypes = async (params = {}) => {
  const response = await api.get('/admin/fee-types', { params });
  return response.data;
};

export const createFeeType = async (payload) => {
  const response = await api.post('/admin/fee-types', payload);
  return response.data;
};

export const updateFeeType = async (code, payload) => {
  const response = await api.put(`/admin/fee-types/${encodeURIComponent(code)}`, payload);
  return response.data;
};

export const listFeeCampaigns = async (params = {}) => {
  const response = await api.get('/admin/fee-campaigns', { params });
  return response.data;
};

export const getFeeCampaignDetail = async (id) => {
  const response = await api.get(`/admin/fee-campaigns/${encodeURIComponent(id)}`);
  return response.data;
};

export const getFeeCampaignContributions = async (id) => {
  const response = await api.get(`/admin/fee-campaigns/${encodeURIComponent(id)}/contributions`);
  return response.data;
};

export const getFeeCampaignParticipantOptions = async (id, params = {}) => {
  const response = await api.get(`/admin/fee-campaigns/${encodeURIComponent(id)}/participant-options`, { params });
  return response.data;
};

export const addFeeCampaignParticipant = async (id, householdId) => {
  const response = await api.post(`/admin/fee-campaigns/${encodeURIComponent(id)}/participants`, { householdId });
  return response.data;
};

export const addFeeCampaignParticipants = async (id, householdIds) => {
  const response = await api.post(`/admin/fee-campaigns/${encodeURIComponent(id)}/participants/batch`, { householdIds });
  return response.data;
};

export const listManualFeeTypes = async (signal) =>
  (await api.get('/admin/fee-campaigns/manual-types', { signal })).data;

export const createFeeCampaignBatch = async (items) =>
  (await api.post('/admin/fee-campaigns/batch', { items })).data;

export const createFeeCampaign = async (payload) => {
  const response = await api.post('/admin/fee-campaigns', payload);
  return response.data;
};

export const updateFeeCampaign = async (id, payload) => {
  const response = await api.put(`/admin/fee-campaigns/${encodeURIComponent(id)}`, payload);
  return response.data;
};

export const transitionFeeCampaignStatus = async (id, status) => {
  const response = await api.post(`/admin/fee-campaigns/${encodeURIComponent(id)}/status`, { status });
  return response.data;
};

export const previewFeeCampaign = async (id) => {
  const response = await api.get(`/admin/fee-campaigns/${encodeURIComponent(id)}/preview`);
  return response.data;
};

export const issueFeeCampaign = async (id, confirmationToken) => {
  const response = await api.post(`/admin/fee-campaigns/${encodeURIComponent(id)}/issue`, { confirmationToken });
  return response.data;
};
