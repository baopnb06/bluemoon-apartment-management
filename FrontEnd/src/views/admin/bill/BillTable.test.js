import { ChakraProvider } from '@chakra-ui/react';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import BillTable from './BillTable';
import api from 'services/apiConfig';

jest.mock('services/apiConfig', () => ({ get: jest.fn() }));

test('applies the selected household ID and clears it on reset', async () => {
  api.get.mockImplementation(async (path) => ({
    data: {
      '/admin/invoices/households': [{ id: 42, householdCode: 'TH-36', apartmentNumber: 'A0001' }],
      '/admin/fee-types': [{ code: 'SERVICE', name: 'Service fee' }],
      '/admin/bills': [{
        id: 10, apartmentNumber: 'A0001', householdCode: 'TH-36', dueDate: '2026-12-13',
        billingMonth: '2026-12', amountDue: 500000, status: 'UNPAID', feeTypeCode: 'SERVICE',
      }],
    }[path],
  }));
  render(<ChakraProvider><BillTable /></ChakraProvider>);
  await screen.findByText('500.000 đ');
  expect(screen.getByText('13/12/2026')).toBeTruthy();
  const household = screen.getByRole('combobox', { name: 'Hộ gia đình' });
  fireEvent.focus(household);
  fireEvent.change(household, { target: { value: 'TH-36' } });
  fireEvent.click(await screen.findByRole('option', { name: 'A0001 — TH-36' }));
  expect(api.get.mock.calls.filter(([path]) => path === '/admin/bills')).toHaveLength(1);
  fireEvent.click(screen.getByRole('button', { name: 'Áp dụng bộ lọc' }));
  await waitFor(() => expect(api.get).toHaveBeenCalledWith('/admin/bills', expect.objectContaining({
    params: { householdId: '42' },
  })));
  fireEvent.click(screen.getByRole('button', { name: 'Đặt lại' }));
  await waitFor(() => expect(api.get.mock.calls.filter(([path]) => path === '/admin/bills').at(-1)[1].params).toEqual({}));
  expect(screen.getByRole('combobox', { name: 'Hộ gia đình' }).value).toBe('');
});
