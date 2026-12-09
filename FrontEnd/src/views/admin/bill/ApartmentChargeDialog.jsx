import { useEffect, useRef, useState } from 'react';
import {
  Alert, AlertIcon, Button, FormControl, FormLabel, Input, Modal, ModalBody,
  ModalCloseButton, ModalContent, ModalFooter, ModalHeader, ModalOverlay, Select, Stack, Textarea,
} from '@chakra-ui/react';
import api from 'services/apiConfig';

const initialFields = { householdId: '', description: '', billType: '', amount: '', dueDate: '' };

export default function ApartmentChargeDialog({ isOpen, onClose, onIssued }) {
  const [fields, setFields] = useState(initialFields);
  const [households, setHouseholds] = useState([]);
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const pending = useRef(null);

  useEffect(() => {
    if (!isOpen) return undefined;
    let active = true;
    setLoading(true);
    setLoadError('');
    api.get('/admin/bills/apartment-charges/households').then(({ data }) => {
      if (active) setHouseholds(data);
    }).catch(() => {
      if (active) setLoadError('Không tải được danh sách căn hộ. Hãy mở lại biểu mẫu để thử lại.');
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => { active = false; };
  }, [isOpen]);

  const change = (key) => (event) => {
    const value = event.target.value;
    setFields((previous) => ({ ...previous, [key]: value }));
    setError('');
  };

  async function submit(event) {
    event.preventDefault();
    if (busy) return;
    const selected = households.find((household) => household.householdId === fields.householdId);
    if (!selected) {
      setError('Hãy chọn căn hộ có hộ hiệu lực.');
      return;
    }
    setError('');
    setBusy(true);
    try {
      const body = { ...fields, description: fields.description.trim(), apartmentNumber: selected.apartmentNumber };
      const payload = JSON.stringify(body);
      if (pending.current?.payload !== payload) {
        pending.current = { payload, key: window.crypto.randomUUID() };
      }
      const { data } = await api.post('/admin/bills/apartment-charges', {
        ...body, idempotencyKey: pending.current.key,
      });
      pending.current = null;
      setFields(initialFields);
      onIssued(data);
      onClose();
    } catch (failure) {
      setError(failure.response?.data?.detail || 'Không thể tạo khoản thu. Hãy thử lại.');
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal isOpen={isOpen} onClose={onClose} closeOnOverlayClick={!busy} closeOnEsc={!busy}>
      <ModalOverlay />
      <ModalContent as="form" onSubmit={submit}>
        <ModalHeader>Tạo khoản thu riêng</ModalHeader>
        {!busy && <ModalCloseButton />}
        <ModalBody>
          <Stack spacing={4}>
            {(error || loadError) && <Alert status="error" role="alert"><AlertIcon />{error || loadError}</Alert>}
            <FormControl isRequired>
              <FormLabel htmlFor="apartment-charge-household">Căn hộ và hộ gia đình</FormLabel>
              <Select id="apartment-charge-household" value={fields.householdId} onChange={change('householdId')}
                placeholder={loading ? 'Đang tải danh sách…' : 'Chọn căn hộ'} isDisabled={busy || loading || !!loadError}>
                {households.map((household) => (
                  <option key={household.householdId} value={household.householdId}>
                    {household.apartmentNumber} · {household.householdCode}
                  </option>
                ))}
              </Select>
            </FormControl>
            <FormControl isRequired>
              <FormLabel htmlFor="apartment-charge-description">Mô tả khoản thu</FormLabel>
              <Textarea id="apartment-charge-description" value={fields.description} onChange={change('description')} maxLength={255} />
            </FormControl>
            <FormControl isRequired>
              <FormLabel htmlFor="apartment-charge-type">Loại khoản thu</FormLabel>
              <Select id="apartment-charge-type" value={fields.billType} onChange={change('billType')} placeholder="Chọn loại phí">
                <option value="FIXED_COST">Phí cố định</option>
                <option value="SERVICE_COST">Phí dịch vụ</option>
              </Select>
            </FormControl>
            <FormControl isRequired>
              <FormLabel htmlFor="apartment-charge-amount">Số tiền (VND)</FormLabel>
              <Input id="apartment-charge-amount" inputMode="numeric" pattern="[1-9][0-9]{0,14}"
                value={fields.amount} onChange={change('amount')} />
            </FormControl>
            <FormControl isRequired>
              <FormLabel htmlFor="apartment-charge-due">Hạn nộp</FormLabel>
              <Input id="apartment-charge-due" type="date" value={fields.dueDate} onChange={change('dueDate')} />
            </FormControl>
          </Stack>
        </ModalBody>
        <ModalFooter gap={3}>
          <Button onClick={onClose} isDisabled={busy}>Đóng</Button>
          <Button type="submit" colorScheme="blue" isLoading={busy} isDisabled={loading || !!loadError}>
            Tạo khoản thu
          </Button>
        </ModalFooter>
      </ModalContent>
    </Modal>
  );
}
