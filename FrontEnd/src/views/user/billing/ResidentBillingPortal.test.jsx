import { ChakraProvider } from '@chakra-ui/react';
import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import ResidentBillingPortal from './index';
import { fetchInvoiceQr, fetchResidentBillingOverview } from './residentBillingApi';

jest.mock('./residentBillingApi', () => ({
  extractApiError: jest.fn(),
  fetchInvoiceQr: jest.fn(),
  fetchResidentBillingOverview: jest.fn(),
}));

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
