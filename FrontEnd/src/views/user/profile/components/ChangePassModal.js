import {
  Button, FormControl, FormHelperText, FormLabel, Input, Modal, ModalBody,
  ModalCloseButton, ModalContent, ModalFooter, ModalHeader, ModalOverlay, Stack, Text,
} from '@chakra-ui/react';
import { useState } from 'react';

export default function AccountEditModal({ action, username, onClose, onSubmit, busy, error }) {
  const [name, setName] = useState(username);
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const usernameChange = action === 'username';

  function submit(event) {
    event.preventDefault();
    onSubmit(usernameChange ? { username: name, currentPassword } : { oldPassword: currentPassword, newPassword });
  }

  return (
    <Modal isOpen onClose={busy ? () => {} : onClose}>
      <ModalOverlay />
      <ModalContent as="form" onSubmit={submit}>
        <ModalHeader>{usernameChange ? 'Change username' : 'Change password'}</ModalHeader>
        <ModalCloseButton isDisabled={busy} />
        <ModalBody>
          <Stack spacing="4">
            <FormControl isRequired>
              <FormLabel>Current password</FormLabel>
              <Input type="password" autoComplete="current-password" maxLength={255}
                value={currentPassword} onChange={e => setCurrentPassword(e.target.value)} />
            </FormControl>
            {usernameChange ? (
              <FormControl isRequired>
                <FormLabel>New username</FormLabel>
                <Input autoComplete="username" value={name} maxLength={255} onChange={e => setName(e.target.value)} />
              </FormControl>
            ) : (
              <FormControl isRequired>
                <FormLabel>New password</FormLabel>
                <Input type="password" autoComplete="new-password" minLength={8} maxLength={16}
                  value={newPassword} onChange={e => setNewPassword(e.target.value)} />
                <FormHelperText>Use 8–16 characters with uppercase, lowercase, a number and a symbol. Avoid spaces and long sequences.</FormHelperText>
              </FormControl>
            )}
            {error && <Text role="alert" color="red.500">{error}</Text>}
          </Stack>
        </ModalBody>
        <ModalFooter gap="2">
          <Button onClick={onClose} isDisabled={busy}>Cancel</Button>
          <Button type="submit" variant="darkBrand" isLoading={busy}>Save</Button>
        </ModalFooter>
      </ModalContent>
    </Modal>
  );
}
