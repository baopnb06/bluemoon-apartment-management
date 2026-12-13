export const endpoint = '/admin/utilities';

export const feeTypes = {
  ELECTRICITY: 'Điện',
  WATER: 'Nước',
  INTERNET: 'Internet',
};

const vnd = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' });

export const formatAmount = (value) => vnd.format(window.BigInt(value));

export function businessNow() {
  return new Intl.DateTimeFormat('sv-SE', {
    timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit',
    hour: '2-digit', minute: '2-digit', second: '2-digit', hourCycle: 'h23',
  }).format(new Date()).replace(' ', 'T');
}

export function householdLabel(household) {
  return `${household.householdCode} · ${household.apartmentNumber}`;
}
