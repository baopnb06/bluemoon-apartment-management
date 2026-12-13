import { ChakraProvider } from '@chakra-ui/react';
import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { webcrypto } from 'crypto';
import ResidentBillingPortal from './index';
import {
  fetchDemoContributionAvailability, fetchDemoStatus, fetchInvoiceQr, fetchResidentBillingOverview, requestContributionQr,
} from './residentBillingApi';

jest.mock('./residentBillingApi', () => ({
  extractApiError: jest.fn(),
  fetchDemoContributionAvailability: jest.fn(),
  fetchDemoStatus: jest.fn(),
  fetchInvoiceQr: jest.fn(),
  fetchResidentBillingOverview: jest.fn(),
  requestContributionQr: jest.fn(),
}));

beforeEach(() => fetchDemoContributionAvailability.mockResolvedValue({ enabled: false }));

const originalCrypto = Object.getOwnPropertyDescriptor(window, 'crypto');
const needsWebCrypto = !window.crypto?.getRandomValues;

beforeAll(() => {
  if (needsWebCrypto) Object.defineProperty(window, 'crypto', { configurable: true, value: webcrypto });
});

afterAll(() => {
  if (!needsWebCrypto) return;
  if (originalCrypto) Object.defineProperty(window, 'crypto', originalCrypto);
  else Reflect.deleteProperty(window, 'crypto');
});

test('uses server VietQR for issued invoices and excludes cancelled charges from debt', async () => {
  fetchResidentBillingOverview.mockResolvedValue({
    invoices: [
      { id: '10', invoiceNumber: 'HD-ISSUED', status: 'ISSUED', totalAmount: '500000' },
      { id: '11', invoiceNumber: 'HD-CANCELLED', status: 'CANCELLED', totalAmount: '150000' },
    ],
    bills: [
      { id: '20', billingInvoiceId: '10', obligation: 'MANDATORY', status: 'UNPAID' },
      { id: '21', obligation: 'MANDATORY', status: 'CANCELLED' },
    ],
  });
  fetchInvoiceQr.mockResolvedValue({
    invoiceNumber: 'HD-ISSUED', amount: '500000', transferReference: 'BMHD000A',
    bankName: 'Ngân hàng QA', accountNumber: '000123', accountName: 'QA', pngBase64: 'YWJj',
  });
  render(<ChakraProvider><ResidentBillingPortal page="payment" /></ChakraProvider>);

  await screen.findByRole('tab', { name: 'Hóa đơn (2)' });
  const debt = screen.getByText('Khoản thu bắt buộc chưa nộp');
  expect(debt.nextElementSibling.textContent).toBe('1');
  expect(screen.queryByRole('tab', { name: /Thông báo/ })).toBeNull();

  const invoicePanel = screen.getByRole('tabpanel');
  expect(within(invoicePanel).getAllByText('Đã hủy').length).toBeGreaterThan(0);
  fireEvent.click(within(invoicePanel).getByRole('button', { name: 'Thanh toán QR' }));
  await waitFor(() => expect(fetchInvoiceQr).toHaveBeenCalledWith('10', expect.anything()));
  const dialog = await screen.findByRole('dialog');
  expect(await within(dialog).findByText('BMHD000A')).toBeTruthy();
  expect(within(dialog).getByRole('img').getAttribute('src')).toBe('data:image/png;base64,YWJj');
});

test('shows the demo URL and warning instead of bank instructions', async () => {
  fetchResidentBillingOverview.mockResolvedValue({
    invoices: [{ id: '12', invoiceNumber: 'HD-DEMO', status: 'ISSUED', totalAmount: '500000' }],
  });
  fetchInvoiceQr.mockResolvedValue({
    mode: 'DEMO', invoiceNumber: 'HD-DEMO', amount: '500000',
    paymentUrl: `http://192.168.50.20:3000/demo-payment/${'A'.repeat(43)}`, pngBase64: 'YWJj',
  });
  render(<ChakraProvider><ResidentBillingPortal page="payment" /></ChakraProvider>);

  fireEvent.click(await screen.findByRole('button', { name: 'Thanh toán QR' }));
  const dialog = await screen.findByRole('dialog');
  expect(await within(dialog).findByText('Thanh toán mô phỏng — Không phát sinh giao dịch ngân hàng thật')).toBeTruthy();
  expect(within(dialog).getByRole('link', { name: 'Mở thanh toán mô phỏng' }).getAttribute('href'))
    .toBe(`http://192.168.50.20:3000/demo-payment/${'A'.repeat(43)}`);
  expect(within(dialog).queryByText('Số tài khoản')).toBeNull();
});

test('polls every two seconds while a demo QR is open and reloads after payment', async () => {
  jest.useFakeTimers();
  const token = 'B'.repeat(43);
  const invoice = { id: '13', invoiceNumber: 'HD-POLL', status: 'ISSUED', totalAmount: '500000' };
  fetchResidentBillingOverview.mockReset()
    .mockResolvedValueOnce({ invoices: [invoice] })
    .mockResolvedValue({ invoices: [{ ...invoice, status: 'PAID' }] });
  fetchInvoiceQr.mockResolvedValue({
    mode: 'DEMO', invoiceNumber: invoice.invoiceNumber, amount: '500000', token,
    expiresAt: new Date(Date.now() + 600000).toISOString(),
  });
  fetchDemoStatus.mockReset().mockResolvedValueOnce({ status: 'ISSUED' }).mockResolvedValue({ status: 'PAID' });
  try {
    render(<ChakraProvider><ResidentBillingPortal page="payment" /></ChakraProvider>);
    fireEvent.click(await screen.findByRole('button', { name: 'Thanh toán QR' }));
    await screen.findByText('Thanh toán mô phỏng — Không phát sinh giao dịch ngân hàng thật');
    await act(async () => { jest.advanceTimersByTime(2000); });
    expect(fetchDemoStatus).toHaveBeenCalledTimes(1);
    expect(fetchDemoStatus).toHaveBeenCalledWith(token, expect.anything());
    await act(async () => { jest.advanceTimersByTime(2000); });
    expect(fetchDemoStatus).toHaveBeenCalledTimes(2);
    expect(fetchResidentBillingOverview).toHaveBeenCalledTimes(2);
    await act(async () => { jest.advanceTimersByTime(6000); });
    expect(fetchDemoStatus).toHaveBeenCalledTimes(2);
    expect(screen.queryByRole('button', { name: 'Thanh toán QR' })).toBeNull();
  } finally {
    jest.useRealTimers();
  }
});

test('labels voluntary contribution QR and distinguishes simulated receipts from bank QR', async () => {
  const campaign = { id: '21', name: 'Quỹ từ thiện' };
  const paymentUrl = `http://192.168.50.20:3000/demo-payment/${'C'.repeat(43)}`;
  fetchDemoContributionAvailability.mockResolvedValue({ enabled: true });
  fetchResidentBillingOverview.mockResolvedValue({
    households: [{ householdId: '7', apartmentNumber: 'A007' }],
    voluntaryCampaigns: [{ ...campaign, campaignCode: 'QUY-21' }],
    payments: [
      { id: '30', receiptNumber: 'BM-DEMO-INV', invoiceId: '10', providerCode: 'BLUEMOON_DEMO', paymentChannel: 'QR', status: 'PAID', amount: 500000 },
      { id: '31', receiptNumber: 'BM-DEMO-Q', billId: '22', providerCode: 'BLUEMOON_DEMO', paymentChannel: 'QR', status: 'PAID', amount: 100000 },
      { id: '32', receiptNumber: 'BM-BANK', invoiceId: '11', paymentChannel: 'QR', status: 'PAID', amount: 200000 },
    ],
  });
  requestContributionQr.mockResolvedValue({
    mode: 'DEMO', campaignName: campaign.name, invoiceNumber: 'QUY-21',
    amount: '100000', paymentUrl, pngBase64: 'YWJj',
  });
  render(<ChakraProvider><ResidentBillingPortal page="payment" /></ChakraProvider>);

  fireEvent.click(await screen.findByRole('tab', { name: 'Đóng góp tự nguyện (1)' }));
  fireEvent.click(await screen.findByRole('button', { name: 'Đóng góp qua QR Demo' }));
  const form = await screen.findByRole('dialog');
  fireEvent.change(within(form).getByRole('textbox', { name: 'Số tiền đóng góp (VND)' }), { target: { value: '100000' } });
  fireEvent.click(within(form).getByRole('button', { name: 'Tạo QR Demo' }));
  await waitFor(() => expect(requestContributionQr).toHaveBeenCalledWith({
    campaignId: '21', householdId: '7', amount: '100000',
    requestKey: expect.stringMatching(/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/),
  }));
  const warning = await screen.findByText('Thanh toán mô phỏng — Không phát sinh giao dịch ngân hàng thật');
  const qrDialog = warning.closest('[role="dialog"]');
  expect(qrDialog).toBeTruthy();
  expect(warning.getAttribute('role')).toBe('alert');
  expect(within(qrDialog).getByText('Đóng góp cho Quỹ từ thiện · QUY-21')).toBeTruthy();
  expect(within(qrDialog).getByRole('img', { name: 'Mã QR mở thanh toán mô phỏng' })).toBeTruthy();
  expect(within(qrDialog).getByRole('link', { name: 'Mở thanh toán mô phỏng' }).getAttribute('href')).toBe(paymentUrl);
  expect(within(qrDialog).queryByText('Số tài khoản')).toBeNull();

  fireEvent.click(within(qrDialog).getByRole('button', { name: 'Đóng' }));
  fireEvent.click(await screen.findByRole('tab', { name: 'Lịch sử thanh toán (3)' }));
  for (const receipt of ['BM-DEMO-INV', 'BM-DEMO-Q']) {
    const row = screen.getByRole('row', { name: new RegExp(receipt) });
    expect(within(row).getByText('QR mô phỏng')).toBeTruthy();
  }
  expect(within(screen.getByRole('row', { name: /BM-BANK/ })).getByText('QR')).toBeTruthy();
});
