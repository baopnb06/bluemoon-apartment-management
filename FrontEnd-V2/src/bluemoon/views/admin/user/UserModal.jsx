import {
  Alert, AlertIcon, Button, FormControl, FormErrorMessage, FormLabel, Input,
  Modal, ModalOverlay, ModalContent, ModalHeader, ModalBody, ModalFooter, ModalCloseButton,
  Select, SimpleGrid, Stack, Text,
} from '@/bluemoon/ui';
import { useEffect, useRef, useState } from 'react';
import SearchableSelect, { residentOptions } from '@/bluemoon/components/fields/SearchableSelect';
import { ResidentFormDialog } from '@/bluemoon/views/admin/residents/ResidentProfilesPanel';
import { codes, validPassword } from '@/bluemoon/utils/businessInput';
import api from '@/bluemoon/api';
import { errorMessage, residentStatuses } from '@/bluemoon/views/admin/residents/residentDisplay';
import { PasswordInput } from '@/components/password-input';

export default function UserModal({ isOpen, onClose, mode, userData, canManageAdmins, onSubmit, error }) {
  if (!isOpen) return null;
  return <AccountDialog key={mode + '-' + (userData?.id ?? '')} {...{ onClose, mode, userData, canManageAdmins, onSubmit, error }} />;
}

function AccountDialog({ onClose, mode, userData, canManageAdmins, onSubmit, error }) {
  const profile = userData ?? {};
  const creating = mode === 'create';
  const viewing = mode === 'view';
  const [form, setForm] = useState({ name: '', password: '', residentId: '', role: profile.role === 'ADMIN' ? 'ADMIN' : 'USER' });
  const [residents, setResidents] = useState([]);
  const [loading, setLoading] = useState(creating);
  const [loadError, setLoadError] = useState('');
  const [saving, setSaving] = useState(false);
  const [creatingResident, setCreatingResident] = useState(false);
  const [attempted, setAttempted] = useState(false);
  const pending = useRef(false);

  useEffect(() => {
    if (!creating) return;
    const request = new AbortController();
    api.get('/admin/households/residents', { signal: request.signal })
      .then(({ data }) => setResidents((current) => [...current, ...(Array.isArray(data) ? data.filter((item) =>
        !current.some((prior) => prior.id === item.id)) : [])]))
      .catch((err) => { if (!request.signal.aborted) setLoadError(errorMessage(err)); })
      .finally(() => { if (!request.signal.aborted) setLoading(false); });
    return () => request.abort();
  }, [creating]);

  const usernameValid = codes.username.test(form.name.trim());
  const passwordValid = validPassword(form.password);
  const change = ({ target }) => setForm((current) => ({ ...current, [target.name]: target.value }));

  async function submit(event) {
    event.preventDefault();
    setAttempted(true);
    if (pending.current || (creating && (!form.residentId || !usernameValid || !passwordValid))) return;
    pending.current = true;
    setSaving(true);
    try {
      const body = creating ? { ...form, name: form.name.trim() } : { role: form.role };
      if (await onSubmit(body)) onClose();
    } finally {
      pending.current = false;
      setSaving(false);
    }
  }

  return <>
    <Modal isOpen onClose={onClose} size="xl" scrollBehavior="inside" closeOnEsc={!saving} closeOnOverlayClick={!saving}>
      <ModalOverlay />
      <ModalContent as="form" onSubmit={submit} noValidate>
        <ModalHeader>{creating ? 'Tạo tài khoản' : viewing ? 'Chi tiết tài khoản' : 'Chỉnh sửa tài khoản'}</ModalHeader>
        <ModalCloseButton isDisabled={saving} />
        <ModalBody>
          <Stack spacing={4}>
            {error && <Alert status="error"><AlertIcon />{error}</Alert>}
            {creating ? <>
              <SearchableSelect label="Nhân khẩu" value={form.residentId} options={residentOptions(residents)}
                onChange={(residentId) => setForm((current) => ({ ...current, residentId }))}
                loading={loading} error={loadError} isRequired isDisabled={saving} placeholder="Tìm theo họ tên, số điện thoại hoặc email" />
              {attempted && !form.residentId && <Text color="red.500" fontSize="sm">Chọn hồ sơ nhân khẩu.</Text>}
              <Button alignSelf="start" size="sm" variant="outline" type="button" onClick={() => setCreatingResident(true)}>Tạo nhân khẩu mới</Button>
              <FormControl id="account-username" isRequired isInvalid={attempted && !usernameValid}>
                <FormLabel>Tên đăng nhập</FormLabel>
                <Input name="name" autoComplete="off" value={form.name} onChange={change} />
                <FormErrorMessage>Nhập tên đăng nhập gồm chữ, số, dấu chấm, gạch ngang hoặc gạch dưới.</FormErrorMessage>
              </FormControl>
              <FormControl id="admin-account-password" isRequired isInvalid={attempted && !passwordValid}>
                <FormLabel>Mật khẩu</FormLabel>
                <PasswordInput id="admin-account-password" name="password" required autoComplete="new-password"
                  aria-invalid={attempted && !passwordValid} value={form.password} onChange={change} />
                <FormErrorMessage>Dùng 8–16 ký tự, có chữ hoa, chữ thường, số và ký tự đặc biệt. Tránh khoảng trắng.</FormErrorMessage>
              </FormControl>
            </> : <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={3}>
              <Text>Tên đăng nhập · {profile.name || '—'}</Text><Text>Họ tên · {profile.fullName || '—'}</Text>
              <Text>Số điện thoại · {profile.phone || '—'}</Text><Text>Email · {profile.email || '—'}</Text>
              <Text>Tuổi · {profile.age ?? '—'}</Text>
              <Text>Căn hộ đang cư trú · {Array.isArray(profile.apartmentNumbers) ? profile.apartmentNumbers.join(', ') || '—' : '—'}</Text>
              <Text>Tình trạng cư trú · {residentStatuses[profile.status]?.label || '—'}</Text>
            </SimpleGrid>}
            <FormControl id="account-role">
              <FormLabel>Vai trò</FormLabel>
              <Select name="role" value={form.role} onChange={change} isDisabled={viewing || !canManageAdmins}>
                <option value="USER">Cư dân</option>
                {(canManageAdmins || form.role === 'ADMIN') && <option value="ADMIN">Quản trị viên</option>}
              </Select>
            </FormControl>
          </Stack>
        </ModalBody>
        <ModalFooter gap={2}>
          <Button type="button" onClick={onClose} variant="ghost" isDisabled={saving}>{viewing ? 'Đóng' : 'Hủy'}</Button>
          {!viewing && <Button type="submit" colorScheme="blue" isLoading={saving}>{creating ? 'Tạo tài khoản' : 'Lưu'}</Button>}
        </ModalFooter>
      </ModalContent>
    </Modal>
    {creatingResident && <ResidentFormDialog standaloneNotice onClose={() => setCreatingResident(false)}
      onSaved={(_, resident) => {
        setResidents((current) => [resident, ...current.filter((item) => item.id !== resident.id)]);
        setForm((current) => ({ ...current, residentId: String(resident.id) }));
        setCreatingResident(false);
      }} />}
  </>;
}
