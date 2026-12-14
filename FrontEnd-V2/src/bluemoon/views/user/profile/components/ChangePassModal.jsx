import {
  Button, FormControl, FormHelperText, FormLabel, Input, Modal, ModalBody,
  ModalCloseButton, ModalContent, ModalFooter, ModalHeader, ModalOverlay, Stack, Text,
} from '@/bluemoon/ui';
import { useState } from 'react';
import { codes } from '@/bluemoon/utils/businessInput';
import { PasswordInput } from '@/components/password-input';

export default function AccountEditModal({ action, username, onClose, onSubmit, busy, error }) {
  const [name, setName] = useState(username ?? '');
  const [invalidName, setInvalidName] = useState(false);
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const usernameChange = action === 'username';

  function submit(event) {
    event.preventDefault();
    if (busy) return;
    if (usernameChange && !codes.username.test(name.trim())) {
      setInvalidName(true);
      return;
    }
    onSubmit(usernameChange ? { username: name, currentPassword } : { oldPassword: currentPassword, newPassword });
  }

  return (
    <Modal isOpen onClose={busy ? () => {} : onClose}>
      <ModalOverlay />
      <ModalContent as="form" onSubmit={submit}>
        <ModalHeader>{usernameChange ? 'Đổi tên đăng nhập' : 'Đổi mật khẩu'}</ModalHeader>
        <ModalCloseButton isDisabled={busy} />
        <ModalBody>
          <Stack spacing="4">
            <FormControl isRequired>
              <FormLabel htmlFor="account-current-password">Mật khẩu hiện tại</FormLabel>
              <PasswordInput id="account-current-password" required autoComplete="current-password" maxLength={255}
                value={currentPassword} onChange={e => setCurrentPassword(e.target.value)} />
            </FormControl>
            {usernameChange ? (
              <FormControl isRequired>
                <FormLabel>Tên đăng nhập mới</FormLabel>
                <Input autoComplete="username" value={name} maxLength={255} onChange={e => {
                  setName(e.target.value); setInvalidName(false);
                }} />
                {invalidName && <Text role="alert" color="red.500">Dùng chữ, số, dấu chấm, gạch ngang hoặc gạch dưới.</Text>}
              </FormControl>
            ) : (
              <FormControl isRequired>
                <FormLabel htmlFor="account-new-password">Mật khẩu mới</FormLabel>
                <PasswordInput id="account-new-password" required autoComplete="new-password" minLength={8} maxLength={16}
                  value={newPassword} onChange={e => setNewPassword(e.target.value)} />
                <FormHelperText>Dùng 8–16 ký tự, có chữ hoa, chữ thường, số và ký tự đặc biệt. Tránh khoảng trắng và chuỗi liên tiếp.</FormHelperText>
              </FormControl>
            )}
            {error && <Text role="alert" color="red.500">{error}</Text>}
          </Stack>
        </ModalBody>
        <ModalFooter gap="2">
          <Button onClick={onClose} isDisabled={busy}>Hủy</Button>
          <Button type="submit" variant="darkBrand" isLoading={busy}>Lưu</Button>
        </ModalFooter>
      </ModalContent>
    </Modal>
  );
}
