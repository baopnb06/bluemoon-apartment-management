import { Button, Flex, Text } from '@/bluemoon/ui';
import { CompactId, EnumBadge, feeTypeLabel, formatArea, formatDateTime, formatDay, formatPeriod, formatVnd } from '@/bluemoon/utils/formatters';
import { BillingList } from './BillingList';

export const canPayInvoice = (invoice) => invoice?.status === 'ISSUED' && Number(invoice.totalAmount) > 0;

const column = (key, label, render, numeric = false) => ({ key, label, render, numeric });

export function invoiceActions(invoice, onView, onPay, label) {
  return <Flex gap={2} wrap="wrap">
    <Button size="sm" variant="outline" onClick={() => onView(invoice.id)}>{label}</Button>
    {canPayInvoice(invoice) && <Button size="sm" onClick={() => onPay(invoice)}>Thanh toán QR</Button>}
    {invoice.status === 'ISSUED' && !canPayInvoice(invoice) && <Text fontSize="xs">Hóa đơn không có số tiền cần thanh toán.</Text>}
  </Flex>;
}

export function InvoiceList({ invoices, onView, onPay }) {
  return <BillingList rows={invoices} empty="Chưa có hóa đơn nào thuộc hộ hiện tại của bạn." columns={[
    column('number', 'Mã hóa đơn', (row) => <CompactId value={row.invoiceNumber} />),
    column('apartment', 'Căn hộ', (row) => row.apartmentNumber || '—'),
    column('due', 'Hạn thanh toán', (row) => formatDay(row.dueDate)),
    column('total', 'Tổng tiền', (row) => formatVnd(row.totalAmount), true),
    column('status', 'Trạng thái', (row) => <EnumBadge value={row.status} />),
    column('actions', 'Thao tác', (row) => invoiceActions(row, onView, onPay, `Xem (${row.bills?.length ?? 0} khoản)`)),
  ]} />;
}

export function BillList({ bills, invoicesById, onView, onPay }) {
  function action(bill) {
    const invoice = invoicesById.get(String(bill.billingInvoiceId));
    if (invoice) return invoiceActions(invoice, onView, onPay, 'Xem hóa đơn');
    if (bill.obligation === 'VOLUNTARY') return 'Đóng góp tùy chọn. Xem tab Đóng góp tự nguyện.';
    if (bill.obligation === 'MANDATORY' && bill.status === 'UNPAID') {
      return 'Chờ Ban quản trị phát hành hóa đơn để thanh toán qua QR.';
    }
    return '—';
  }
  return <BillingList rows={bills} empty="Chưa có khoản thu nào thuộc hộ hiện tại của bạn." columns={[
    column('apartment', 'Căn hộ', (row) => row.apartmentNumber || '—'),
    column('fee', 'Loại phí', (row) => <>
      {row.feeTypeName || feeTypeLabel(row.feeTypeCode)}
      {row.description && <Text fontSize="xs" color="gray.500">{row.description}</Text>}
    </>),
    column('period', 'Kỳ thu', (row) => formatPeriod(row.billingMonth)),
    column('quantity', 'SL / Diện tích', (row) => row.areaM2 != null ? formatArea(row.areaM2) : row.quantity ?? '—', true),
    column('price', 'Đơn giá', (row) => formatVnd(row.unitPriceSnapshot), true),
    column('amount', 'Số tiền', (row) => row.obligation === 'VOLUNTARY' && row.amountDue == null ? 'Tùy tâm' : formatVnd(row.amountDue), true),
    column('due', 'Hạn thu', (row) => formatDay(row.dueDate)),
    column('status', 'Trạng thái', (row) => <EnumBadge value={row.obligation === 'VOLUNTARY' && row.status === 'UNPAID'
      ? 'VOLUNTARY' : row.status} />),
    column('actions', 'Thanh toán', action),
  ]} />;
}

export function ContributionList({ campaigns, availability, onContribute }) {
  return <BillingList rows={campaigns} empty="Hiện chưa có đợt đóng góp tự nguyện nào đang mở." columns={[
    column('code', 'Mã đợt', (row) => row.campaignCode),
    column('name', 'Tên đợt đóng góp', (row) => row.name),
    column('date', 'Thời gian', (row) => `${formatDay(row.startsOn)} – ${formatDay(row.endsOn)}`),
    column('target', 'Mục tiêu', (row) => formatVnd(row.targetAmount), true),
    column('description', 'Mô tả', (row) => row.description || '—'),
    column('actions', 'Đóng góp', (row) => availability.data?.enabled
      ? <Button size="sm" onClick={() => onContribute(row)}>Đóng góp qua QR Demo</Button>
      : availability.isPending ? 'Đang kiểm tra QR…' : 'Liên hệ Ban quản trị để đóng góp.'),
  ]} />;
}

export function PaymentList({ payments, invoicesById, onView }) {
  return <BillingList rows={payments} empty="Chưa có giao dịch thanh toán nào được ghi nhận." columns={[
    column('receipt', 'Mã biên lai', (row) => <CompactId value={row.receiptNumber} />),
    column('target', 'Đích thanh toán', (row) => row.invoiceId ? 'Hóa đơn' : 'Khoản thu'),
    column('channel', 'Kênh / Phương thức', (row) => row.providerCode === 'BLUEMOON_DEMO'
      ? 'QR mô phỏng' : <EnumBadge value={row.paymentChannel || row.method} />),
    column('amount', 'Số tiền', (row) => formatVnd(row.amount), true),
    column('status', 'Trạng thái', (row) => <EnumBadge value={row.status} />),
    column('date', 'Thời điểm thu', (row) => formatDateTime(row.paidAt || row.recordedAt)),
    column('actions', 'Thao tác', (row) => row.invoiceId && invoicesById.has(String(row.invoiceId))
      ? <Button size="sm" variant="outline" onClick={() => onView(row.invoiceId)}>Xem hóa đơn</Button> : '—'),
  ]} />;
}
