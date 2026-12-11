import { ChakraProvider } from '@chakra-ui/react';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import UserModal from './UserModal';
import api from 'services/apiConfig';

jest.mock('services/apiConfig', () => ({ get: jest.fn() }));

test('switches between edit and create with missing data and resets on reopen', async () => {
  api.get.mockResolvedValue({ data: null });
  const onSubmit = jest.fn();
  const onClose = jest.fn();
  const dialog = (mode, isOpen = true, userData) => (
    <ChakraProvider><UserModal {...{ mode, isOpen, userData, onSubmit, onClose }} /></ChakraProvider>
  );
  const view = render(dialog('edit', true, { id: 99, role: 'USER' }));
  expect(screen.getByText('Chỉnh sửa tài khoản')).toBeDefined();
  view.rerender(dialog('create'));
  const username = screen.getByRole('textbox', { name: /Tên đăng nhập/ });
  expect(username.value).toBe('');
  fireEvent.change(username, { target: { value: 'test-user' } });
  await waitFor(() => expect(api.get).toHaveBeenCalledTimes(1));
  fireEvent.click(screen.getByRole('button', { name: 'Tạo tài khoản' }));
  expect(onSubmit).not.toHaveBeenCalled();
  view.rerender(dialog('create', false));
  view.rerender(dialog('create'));
  expect(screen.getByRole('textbox', { name: /Tên đăng nhập/ }).value).toBe('');
  await waitFor(() => expect(api.get).toHaveBeenCalledTimes(2));
  view.rerender(dialog('edit'));
  expect(screen.getByText('Chỉnh sửa tài khoản')).toBeDefined();
});
