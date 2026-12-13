import { ChakraProvider } from '@chakra-ui/react';
import { fireEvent, render, screen, within } from '@testing-library/react';
import api from 'services/apiConfig';
import { BulkEntryDialog } from './BulkDialog';

jest.mock('services/apiConfig', () => ({ post: jest.fn() }));

test('generates editable rows, keeps failed input and confirms the previewed payload', async () => {
  const onSaved = jest.fn();
  api.post.mockRejectedValueOnce({ response: { data: {
    detail: 'Sửa dữ liệu.',
    errors: [{ row: 2, field: 'lotCode', message: 'Mã bị trùng.' }],
  } } }).mockResolvedValue({ data: { count: 2 } });
  render(<ChakraProvider><BulkEntryDialog title="Tạo nhiều vị trí" endpoint="/admin/bulk/parking-lots"
    fields={[{ key: 'lotCode', label: 'Mã vị trí' }]} generator="lotCode" onClose={jest.fn()} onSaved={onSaved} /></ChakraProvider>);
  const modal = await screen.findByRole('dialog');
  fireEvent.change(within(modal).getByLabelText('Tiền tố'), { target: { value: 'XM-A' } });
  fireEvent.change(within(modal).getByLabelText('Số lượng'), { target: { value: '2' } });
  fireEvent.click(within(modal).getByRole('button', { name: 'Sinh mã' }));
  const rows = within(modal).getAllByRole('textbox', { name: 'Mã vị trí' });
  expect(rows.map((row) => row.value)).toEqual(['XM-A001', 'XM-A002']);
  fireEvent.click(within(modal).getByRole('button', { name: 'Kiểm tra / Xem trước' }));
  await within(modal).findByText('Mã bị trùng.');
  expect(rows[1].value).toBe('XM-A002');
  fireEvent.change(rows[1], { target: { value: 'XM-A003' } });
  fireEvent.click(within(modal).getByRole('button', { name: 'Kiểm tra / Xem trước' }));
  await within(modal).findByText('2 dòng hợp lệ');
  fireEvent.click(within(modal).getByRole('button', { name: 'Lưu tất cả' }));
  expect(api.post).toHaveBeenCalledTimes(2);
  fireEvent.click(within(modal).getByRole('button', { name: 'Xác nhận' }));
  expect(api.post).toHaveBeenLastCalledWith('/admin/bulk/parking-lots',
    { rows: [{ lotCode: 'XM-A001' }, { lotCode: 'XM-A003' }] }, { params: { preview: false } });
  await screen.findByText('Đã xử lý 2 bản ghi.');
  expect(onSaved).toHaveBeenCalledTimes(1);
});
