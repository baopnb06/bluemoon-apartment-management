/* global BigInt */
import React from 'react';
import { Badge, IconButton, Text, Tooltip } from '@/bluemoon/ui';
import { MdContentCopy } from '@/bluemoon/icons';

export const formatVnd = (value) => {
  if (value == null) return '—';
  const amount = /^-?\d+$/.test(String(value)) ? BigInt(value) : Number(value);
  return `${amount.toLocaleString('vi-VN')} đ`;
};
export const formatDay = (value) => value ? String(value).slice(0, 10).split('-').reverse().join('/') : '—';
export const formatPeriod = (value) => value ? String(value).slice(0, 7).split('-').reverse().join('/') : '—';
export const formatDateTime = (value) => value ? [formatDay(value), String(value).slice(11, 19)].filter(Boolean).join(' ') : '—';
export const formatArea = (value) => value == null ? '—' : `${Number(value).toLocaleString('vi-VN', { maximumFractionDigits: 2 })} m²`;
export const feeTypeLabel = (value, name) => ({
  UC004_SERVICE_COST: 'Phí dịch vụ riêng', UC004_FIXED_COST: 'Phí cố định riêng',
  SERVICE: 'Phí dịch vụ', MANAGEMENT: 'Phí quản lý', CONTRIBUTION: 'Đóng góp tự nguyện',
  MOTORBIKE_PARKING: 'Phí đỗ xe máy', CAR_PARKING: 'Phí đỗ ô tô',
  ELECTRICITY: 'Tiền điện', WATER: 'Tiền nước', INTERNET: 'Phí Internet',
}[value] || name || 'Khoản thu');

const enumLabels = {
  PAID: ['Đã thanh toán', 'green'], UNPAID: ['Chưa thanh toán', 'orange'], ISSUED: ['Đã phát hành', 'blue'],
  DRAFT: ['Bản nháp', 'gray'], CANCELLED: ['Đã hủy', 'red'], CANCELED: ['Đã hủy', 'red'],
  REFUNDED: ['Đã hoàn tiền', 'purple'], FAILED: ['Thất bại', 'red'], OPEN: ['Đang mở', 'green'],
  CLOSED: ['Đã đóng', 'blue'], ACTIVE: ['Đang hoạt động', 'green'], INACTIVE: ['Ngừng hoạt động', 'gray'],
  THUONGTRU: ['Thường trú', 'green'], TAMTRU: ['Tạm trú', 'orange'], SERVICE: ['Dịch vụ', 'blue'],
  CONTRIBUTION: ['Đóng góp', 'purple'], MANDATORY: ['Bắt buộc', 'blue'], VOLUNTARY: ['Tự nguyện', 'purple'],
  CASH: ['Tiền mặt', 'green'], BANK_TRANSFER: ['Chuyển khoản', 'blue'], TRANSFER: ['Chuyển khoản', 'blue'],
  QR: ['Mã QR', 'blue'], OTHER: ['Khác', 'gray'],
  ADMIN: ['Quản trị viên', 'purple'], RESIDENT: ['Cư dân', 'blue'], USER: ['Người dùng', 'gray'],
  INVOICE: ['Hóa đơn', 'blue'], BILL: ['Khoản thu', 'cyan'], VOLUNTARY_BILL: ['Khoản đóng góp', 'purple'],
  MALE: ['Nam', 'blue'], FEMALE: ['Nữ', 'pink'],
  TAMVANG: ['Tạm vắng', 'orange'], OCCUPIED: ['Đang ở', 'green'], VACANT: ['Trống', 'gray'], RENT: ['Cho thuê', 'purple'],
  AREA: ['Theo diện tích', 'blue'], VEHICLE_COUNT: ['Theo số xe', 'blue'],
  PROVIDER_AMOUNT: ['Theo số tiền nhập', 'blue'], OPEN_CONTRIBUTION: ['Đóng góp tự nguyện', 'purple'], FIXED: ['Mức cố định', 'purple'], PENDING: ['Chờ xử lý', 'orange'],
  APPROVED: ['Đã duyệt', 'green'], REJECTED: ['Từ chối', 'red'], RESOLVED: ['Đã giải quyết', 'blue'],
};

export function EnumBadge({ value, label, ...props }) {
  const [defaultLabel, color] = enumLabels[value] || [value || '—', 'gray'];
  return <Badge colorScheme={color} {...props}>{label || defaultLabel}</Badge>;
}

export function CompactId({ value, prefix, ...props }) {
  const full = String(value ?? '');
  if (!full) return <Text as="span" {...props}>—</Text>;
  const display = full.length > 20 ? `${full.slice(0, 12)}…${full.slice(-6)}` : full;
  const copy = async (event) => {
    event.stopPropagation();
    try { await navigator.clipboard.writeText(full); } catch { /* clipboard may be unavailable on HTTP */ }
  };
  return <Text as="span" whiteSpace="nowrap" {...props}>
    <Tooltip label={full}><Text as="span">{prefix || ''}{display}</Text></Tooltip>
    <Tooltip label="Sao chép">
      <IconButton aria-label="Sao chép mã" icon={<MdContentCopy />} size="xs" variant="ghost" ml={1}
        onClick={copy} onMouseDown={(event) => event.stopPropagation()} />
    </Tooltip>
  </Text>;
}
