import { ChakraProvider } from '@chakra-ui/react';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import AdminFeePayments from './AdminFeePayments';
import api from 'services/apiConfig';

jest.mock('services/apiConfig', () => ({ get: jest.fn() }));

test('loads dated voluntary payers and submits the selected resident ID', async () => {
  const previousFetch = global.fetch;
  const bill = { id: 31, householdId: 42, description: 'Đóng góp QA', directPaymentEligible: true };
  api.get.mockImplementation(async (path) => ({
    data: path === '/admin/bills' ? [bill] : path === '/admin/payments/voluntary-bills/31/payers'
      ? [{ id: '91', fullName: 'Cư dân QA', email: 'resident@example.invalid' }] : [],
  }));
  global.fetch = jest.fn(async (_url, options) => ({
    ok: true,
    json: async () => [],
    text: async () => options?.method === 'POST' ? JSON.stringify({ receiptNumber: 'QA-31', amount: 123000 }) : '[]',
  }));
  try {
    render(<ChakraProvider><AdminFeePayments initialBill={bill} /></ChakraProvider>);
    await waitFor(() => expect(api.get).toHaveBeenCalledWith('/admin/payments/voluntary-bills/31/payers',
      expect.objectContaining({ params: expect.objectContaining({ paidOn: expect.stringMatching(/^[0-9]{4}-[0-9]{2}-[0-9]{2}$/) }) })));
    fireEvent.focus(screen.getByRole('combobox', { name: /Người thanh toán/ }));
    fireEvent.click(await screen.findByRole('option', { name: /Cư dân QA/ }));
    fireEvent.change(screen.getByRole('textbox', { name: /Số tiền đóng góp/ }), { target: { value: '123000' } });
    fireEvent.click(screen.getByRole('button', { name: 'Ghi nhận' }));
    await waitFor(() => {
      const post = global.fetch.mock.calls.find(([, options]) => options?.method === 'POST');
      expect(post).toBeDefined();
      expect(JSON.parse(post[1].body)).toMatchObject({
        billId: '31', invoiceId: null, payerResidentId: '91', amount: '123000', method: 'CASH',
      });
    });
    await screen.findByText('QA-31');
  } finally {
    global.fetch = previousFetch;
  }
});
