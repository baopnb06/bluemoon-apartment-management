import {
  Alert, AlertIcon, Badge, Button, FormControl, FormLabel, Input, Modal, ModalBody, ModalCloseButton,
  ModalContent, ModalFooter, ModalHeader, ModalOverlay, Select, SimpleGrid, Text,
} from '@chakra-ui/react';
import { useState } from 'react';
import api from 'services/apiConfig';
import { errorMessage } from '../vehicles/vehicleDisplay';
import { businessNow, endpoint, feeTypes, formatAmount, householdLabel } from './utilityDisplay';

function overlapsMonth(household, month) {
  const start = `${month}-01`;
  return household.startDate.slice(0, 7) <= month && (!household.endDate || household.endDate > start);
}

export default function UtilityChargeDialog({ charge, households, month, onClose, onSaved }) {
  const [form, setForm] = useState(() => ({
    householdId: charge?.householdId || '',
    billingMonth: charge?.billingMonth || month,
    feeTypeCode: charge?.feeTypeCode || 'ELECTRICITY',
    providerName: charge?.providerName || '',
    providerNoticeRef: charge?.providerNoticeRef || '',
    reportedAmount: charge?.reportedAmount || '',
    receivedAt: charge?.receivedAt.slice(0, 19) || businessNow(),
  }));
  const [saving, setSaving] = useState(false);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [error, setError] = useState('');
  const issued = charge?.issued;

  function change(event) {
    const { name, value } = event.target;
    setForm((current) => ({
      ...current, [name]: value,
      ...(name === 'billingMonth' && { householdId: '' }),
    }));
  }

  async function save(event) {
    event.preventDefault();
    if (saving || issued || confirmDelete) return;
    const { householdId, billingMonth, feeTypeCode, ...notice } = form;
    if (charge && notice.receivedAt === charge.receivedAt.slice(0, 19)) {
      notice.receivedAt = charge.receivedAt;
    }
    setSaving(true);
    setError('');
    try {
      if (charge) {
        await api.put(`${endpoint}/${charge.id}`, notice);
      } else {
        await api.post(endpoint, { householdId, billingMonth, feeTypeCode, ...notice });
      }
      onSaved(charge ? 'Đã cập nhật khoản chi.' : 'Đã thêm khoản chi.');
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSaving(false);
    }
  }

  async function remove() {
    if (saving || issued) return;
    setSaving(true);
    setError('');
    try {
      await api.delete(`${endpoint}/${charge.id}`);
      onSaved('Đã xóa bản nháp.');
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSaving(false);
    }
  }

  return (
    <Modal isOpen onClose={onClose} size="xl" closeOnOverlayClick={!saving} closeOnEsc={!saving}>
      <ModalOverlay />
      <ModalContent as="form" onSubmit={save}>
        <ModalHeader>{issued ? 'Chi tiết khoản đã phát hành' : charge ? 'Sửa khoản chi' : 'Thêm khoản chi'}</ModalHeader>
        <ModalCloseButton isDisabled={saving} />
        <ModalBody>
          {error && <Alert status="error" mb={3}><AlertIcon />{error}</Alert>}
          {charge ? (
            <Text mb={3}>
              {householdLabel(charge)} · {charge.billingMonth} · {feeTypes[charge.feeTypeCode]}
              {' '}<Badge colorScheme={issued ? 'green' : 'gray'}>{issued ? 'Đã phát hành' : 'Chưa phát hành'}</Badge>
            </Text>
          ) : (
            <SimpleGrid columns={{ base: 1, sm: 3 }} spacing={3} mb={3}>
              <FormControl isRequired>
                <FormLabel htmlFor="utility-form-month">Tháng</FormLabel>
                <Input id="utility-form-month" name="billingMonth" type="month" min="1000-01" max="9999-12"
                  value={form.billingMonth} onChange={change} />
              </FormControl>
              <FormControl isRequired>
                <FormLabel htmlFor="utility-form-household">Hộ gia đình</FormLabel>
                <Select id="utility-form-household" name="householdId" placeholder="Chọn hộ"
                  value={form.householdId} onChange={change}>
                  {households.filter((household) => overlapsMonth(household, form.billingMonth)).map((household) => (
                    <option key={household.id} value={household.id}>{householdLabel(household)}</option>
                  ))}
                </Select>
              </FormControl>
              <FormControl isRequired>
                <FormLabel htmlFor="utility-form-type">Loại phí</FormLabel>
                <Select id="utility-form-type" name="feeTypeCode" value={form.feeTypeCode} onChange={change}>
                  {Object.entries(feeTypes).map(([code, label]) => <option key={code} value={code}>{label}</option>)}
                </Select>
              </FormControl>
            </SimpleGrid>
          )}
          {issued ? (
            <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={3}>
              <Text>Nhà cung cấp · {charge.providerName || '—'}</Text>
              <Text>Mã thông báo · {charge.providerNoticeRef || '—'}</Text>
              <Text>Tiếp nhận · {charge.receivedAt.replace('T', ' ')}</Text>
              <Text>Số tiền · {formatAmount(charge.reportedAmount)}</Text>
              <Text>Mã khoản thu · {charge.billId}</Text>
            </SimpleGrid>
          ) : (
            <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={3}>
              <FormControl isRequired isDisabled={saving || confirmDelete}>
                <FormLabel htmlFor="utility-form-provider">Nhà cung cấp</FormLabel>
                <Input id="utility-form-provider" name="providerName" maxLength={120}
                  value={form.providerName} onChange={change} />
              </FormControl>
              <FormControl isRequired isDisabled={saving || confirmDelete}>
                <FormLabel htmlFor="utility-form-reference">Mã thông báo</FormLabel>
                <Input id="utility-form-reference" name="providerNoticeRef" maxLength={120}
                  value={form.providerNoticeRef} onChange={change} />
              </FormControl>
              <FormControl isRequired isDisabled={saving || confirmDelete}>
                <FormLabel htmlFor="utility-form-amount">Số tiền (VND)</FormLabel>
                <Input id="utility-form-amount" name="reportedAmount" type="number" min="1" max="999999999999999"
                  step="1" inputMode="numeric" value={form.reportedAmount} onChange={change} />
              </FormControl>
              <FormControl isRequired isDisabled={saving || confirmDelete}>
                <FormLabel htmlFor="utility-form-received">Tiếp nhận (giờ Việt Nam)</FormLabel>
                <Input id="utility-form-received" name="receivedAt" type="datetime-local" step="1"
                  value={form.receivedAt} onChange={change} />
              </FormControl>
            </SimpleGrid>
          )}
          {confirmDelete && <Alert status="warning" mt={3}><AlertIcon />Xóa bản nháp này?</Alert>}
        </ModalBody>
        <ModalFooter gap={2}>
          {charge && !issued && !confirmDelete && <Button variant="ghost" colorScheme="red" mr="auto"
            isDisabled={saving} onClick={() => setConfirmDelete(true)}>Xóa bản nháp</Button>}
          <Button variant="ghost" isDisabled={saving}
            onClick={confirmDelete ? () => setConfirmDelete(false) : onClose}>{confirmDelete ? 'Quay lại' : 'Đóng'}</Button>
          {confirmDelete && <Button colorScheme="red" isLoading={saving} onClick={remove}>Xác nhận xóa</Button>}
          {!issued && !confirmDelete && <Button type="submit" colorScheme="blue" isLoading={saving}>Lưu khoản chi</Button>}
        </ModalFooter>
      </ModalContent>
    </Modal>
  );
}
