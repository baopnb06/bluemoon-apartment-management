import {
  Alert, AlertIcon, Badge, Button, FormControl, FormErrorMessage, FormLabel, Input, Modal, ModalBody, ModalCloseButton,
  ModalContent, ModalFooter, ModalHeader, ModalOverlay, SimpleGrid, Stack, Text,
} from '@/bluemoon/ui';
import { useEffect, useState } from 'react';
import api from '@/bluemoon/api';
import SearchableHouseholdInput from '@/bluemoon/components/fields/SearchableHouseholdInput';
import { errorMessage } from '@/bluemoon/views/admin/vehicles/vehicleDisplay';
import { businessNow, endpoint, feeTypes, formatAmount, householdLabel } from '@/bluemoon/views/admin/utilities/utilityDisplay';

const types = Object.keys(feeTypes);
const emptyNotice = () => ({ providerName: '', providerNoticeRef: '', reportedAmount: '', receivedAt: businessNow() });

function overlapsMonth(household, month) {
  const start = `${month}-01`;
  return household.startDate.slice(0, 7) <= month && (!household.endDate || household.endDate > start);
}

export default function UtilityChargeDialog({ charge, households, month, onClose, onSaved }) {
  const [form, setForm] = useState(() => ({ householdId: charge?.householdId || '', billingMonth: charge?.billingMonth || month }));
  const [notices, setNotices] = useState(() => Object.fromEntries(types.map((type) => [type,
    charge?.feeTypeCode === type ? {
      providerName: charge.providerName || '', providerNoticeRef: charge.providerNoticeRef || '',
      reportedAmount: charge.reportedAmount || '', receivedAt: charge.receivedAt?.slice(0, 19) || businessNow(),
    } : emptyNotice(),
  ])));
  const [existing, setExisting] = useState(new Set(charge ? [] : []));
  const [saving, setSaving] = useState(false);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [error, setError] = useState('');
  const [rowErrors, setRowErrors] = useState({});
  const issued = charge?.issued;

  useEffect(() => {
    if (charge || !form.householdId || !form.billingMonth) { setExisting(new Set()); return undefined; }
    let cancelled = false;
    api.get(endpoint, { params: { month: form.billingMonth, householdId: form.householdId, page: 0, size: 100 } })
      .then(({ data }) => { if (!cancelled) setExisting(new Set(data.items.map((item) => item.feeTypeCode))); })
      .catch((err) => { if (!cancelled) setError(errorMessage(err)); });
    return () => { cancelled = true; };
  }, [charge, form.householdId, form.billingMonth]);

  function changeCommon(name, value) {
    setForm((current) => ({ ...current, [name]: value, ...(name === 'billingMonth' && { householdId: '' }) }));
    setRowErrors({}); setError('');
  }

  function changeNotice(type, event) {
    const { name, value } = event.target;
    setNotices((current) => ({ ...current, [type]: { ...current[type], [name]: value } }));
    setRowErrors((current) => ({ ...current, [`${type}:${name}`]: '' }));
  }

  async function save(event) {
    event.preventDefault();
    if (saving || issued || confirmDelete) return;
    setError(''); setRowErrors({});
    if (charge) {
      const notice = { ...notices[charge.feeTypeCode] };
      if (notice.receivedAt === charge.receivedAt.slice(0, 19)) notice.receivedAt = charge.receivedAt;
      setSaving(true);
      try { await api.put(`${endpoint}/${charge.id}`, notice); onSaved('Đã cập nhật khoản chi.'); }
      catch (err) { setError(errorMessage(err)); }
      finally { setSaving(false); }
      return;
    }
    const errors = {};
    const selected = [];
    types.forEach((type) => {
      if (existing.has(type)) return;
      const notice = notices[type];
      const provider = notice.providerName.trim(); const reference = notice.providerNoticeRef.trim();
      const amount = notice.reportedAmount;
      if (!provider && !reference && amount === '') return;
      if (!provider) errors[`${type}:providerName`] = 'Vui lòng nhập nhà cung cấp.';
      if (!reference) errors[`${type}:providerNoticeRef`] = 'Vui lòng nhập mã thông báo.';
      if (!/^\d{1,15}$/.test(amount)) errors[`${type}:reportedAmount`] = 'Nhập số tiền VND nguyên từ 0 đến 999.999.999.999.999.';
      else selected.push(type);
    });
    if (Object.keys(errors).length) { setRowErrors(errors); return; }
    if (!selected.length) { setError('Vui lòng nhập ít nhất một loại chi phí'); return; }
    setSaving(true);
    try {
      for (const type of selected) {
        await api.post(endpoint, { householdId: form.householdId, billingMonth: form.billingMonth, feeTypeCode: type, ...notices[type],
          providerName: notices[type].providerName.trim(), providerNoticeRef: notices[type].providerNoticeRef.trim() });
      }
      onSaved('Đã thêm khoản chi.');
    } catch (err) { setError(errorMessage(err)); }
    finally { setSaving(false); }
  }

  async function remove() {
    if (saving || issued) return;
    setSaving(true); setError('');
    try { await api.delete(`${endpoint}/${charge.id}`); onSaved('Đã xóa bản nháp.'); }
    catch (err) { setError(errorMessage(err)); }
    finally { setSaving(false); }
  }

  return (
    <Modal isOpen onClose={onClose} size={charge ? 'xl' : '6xl'} closeOnOverlayClick={!saving} closeOnEsc={!saving}>
      <ModalOverlay />
      <ModalContent as="form" onSubmit={save}>
        <ModalHeader>{issued ? 'Chi tiết khoản đã phát hành' : charge ? 'Sửa khoản chi' : 'Thêm khoản chi'}</ModalHeader>
        <ModalCloseButton isDisabled={saving} />
        <ModalBody>
          {error && <Alert status="error" mb={3}><AlertIcon />{error}</Alert>}
          {charge ? <Text mb={3}>{householdLabel(charge)} · {charge.billingMonth} · {feeTypes[charge.feeTypeCode]}{' '}<Badge>{issued ? 'Đã phát hành' : 'Chưa phát hành'}</Badge></Text> : (
            <SimpleGrid columns={{ base: 1, md: 2 }} spacing={3} mb={4}>
              <FormControl isRequired><FormLabel htmlFor="utility-form-month">Tháng *</FormLabel>
                <Input id="utility-form-month" type="month" min="1000-01" max="9999-12" value={form.billingMonth}
                  onChange={(event) => changeCommon('billingMonth', event.target.value)} /></FormControl>
              <SearchableHouseholdInput id="utility-form-household" label="Hộ gia đình *" value={form.householdId} isRequired
                options={households.filter((household) => overlapsMonth(household, form.billingMonth))} placeholder="Chọn hộ gia đình"
                onChange={(householdId) => changeCommon('householdId', householdId)} />
            </SimpleGrid>
          )}
          {issued ? <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={3}>
            <Text>Nhà cung cấp · {charge.providerName || '—'}</Text><Text>Mã thông báo · {charge.providerNoticeRef || '—'}</Text>
            <Text>Tiếp nhận · {charge.receivedAt.replace('T', ' ')}</Text><Text>Số tiền · {formatAmount(charge.reportedAmount)}</Text>
            <Text>Mã khoản thu · {charge.billId}</Text>
          </SimpleGrid> : charge ? (
            <NoticeFields type={charge.feeTypeCode} notice={notices[charge.feeTypeCode]} onChange={changeNotice} disabled={saving || confirmDelete} />
          ) : <Stack spacing={3}>{types.map((type) => (
            <NoticeFields key={type} type={type} notice={notices[type]} onChange={changeNotice}
              disabled={saving || !form.householdId || existing.has(type)} exists={existing.has(type)} errors={rowErrors} />
          ))}</Stack>}
          {confirmDelete && <Alert status="warning" mt={3}><AlertIcon />Xóa bản nháp này?</Alert>}
        </ModalBody>
        <ModalFooter gap={2}>
          {charge && !issued && !confirmDelete && <Button variant="ghost" colorScheme="red" mr="auto" isDisabled={saving} onClick={() => setConfirmDelete(true)}>Xóa bản nháp</Button>}
          <Button variant="ghost" isDisabled={saving} onClick={confirmDelete ? () => setConfirmDelete(false) : onClose}>{confirmDelete ? 'Quay lại' : 'Đóng'}</Button>
          {confirmDelete && <Button colorScheme="red" isLoading={saving} onClick={remove}>Xác nhận xóa</Button>}
          {!issued && !confirmDelete && <Button type="submit" colorScheme="blue" isLoading={saving}>Lưu khoản chi</Button>}
        </ModalFooter>
      </ModalContent>
    </Modal>
  );
}

function NoticeFields({ type, notice, onChange, disabled, exists = false, errors = {} }) {
  const fields = [
    ['providerName', 'Nhà cung cấp', 'text'], ['providerNoticeRef', 'Mã thông báo', 'text'],
    ['reportedAmount', 'Số tiền (VND)', 'number'], ['receivedAt', 'Thời điểm tiếp nhận', 'datetime-local'],
  ];
  return <Stack borderWidth="1px" borderRadius="md" p={3} spacing={3} opacity={exists ? 0.65 : 1}>
    <Text fontWeight="semibold">{feeTypes[type]} {exists && <Badge colorScheme="green" ml={2}>Đã nhập</Badge>}</Text>
    <SimpleGrid columns={{ base: 1, md: 4 }} spacing={3}>{fields.map(([name, label, inputType]) => (
      <FormControl key={name} isDisabled={disabled} isInvalid={Boolean(errors[`${type}:${name}`])}>
        <FormLabel htmlFor={`utility-${type}-${name}`}>{label}</FormLabel>
        <Input id={`utility-${type}-${name}`} name={name} type={inputType} maxLength={name === 'reportedAmount' ? undefined : 120}
          min={inputType === 'number' ? 0 : undefined} max={inputType === 'number' ? 999999999999999 : undefined}
          step={inputType === 'number' ? 1 : undefined} value={notice[name]} onChange={(event) => onChange(type, event)} />
        <FormErrorMessage>{errors[`${type}:${name}`]}</FormErrorMessage>
      </FormControl>
    ))}</SimpleGrid>
  </Stack>;
}
