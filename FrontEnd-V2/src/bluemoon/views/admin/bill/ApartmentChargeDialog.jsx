import { useEffect, useRef, useState } from 'react';
import {
  Alert, AlertIcon, Button, FormControl, FormErrorMessage, FormLabel, Input, Modal, ModalBody,
  ModalCloseButton, ModalContent, ModalFooter, ModalHeader, ModalOverlay, Select, Stack, Textarea,
} from '@/bluemoon/ui';
import api from '@/bluemoon/api';
import { requestKey } from '@/bluemoon/utils/requestKey';
import SearchableSelect, { householdOptions } from '@/bluemoon/components/fields/SearchableSelect';
import { businessToday } from '@/bluemoon/views/admin/households/householdDisplay';

const initialFields = { householdId: '', description: '', feeTypeCode: '', amount: '', dueDate: '' };

export default function ApartmentChargeDialog({ isOpen, onClose, onIssued }) {
  const [fields, setFields] = useState(initialFields);
  const [households, setHouseholds] = useState([]);
  const [chargeTypes, setChargeTypes] = useState([]);
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState('');
  const [error, setError] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [busy, setBusy] = useState(false);
  const pending = useRef(null);
  const saving = useRef(false);

  useEffect(() => {
    if (!isOpen) return undefined;
    let active = true;
    const controller = new AbortController();
    setLoading(true);
    setLoadError('');
    const prefix = '/admin/bills/apartment-charges';
    const config = { signal: controller.signal };
    Promise.all([api.get(`${prefix}/households`, config), api.get(`${prefix}/types`, config)]).then(([homes, types]) => {
      if (active) {
        setHouseholds(homes.data);
        setChargeTypes(types.data);
      }
    }).catch(() => {
      if (active) setLoadError('Không tải được căn hộ hoặc loại khoản thu. Hãy mở lại biểu mẫu để thử lại.');
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => { active = false; controller.abort(); };
  }, [isOpen]);

  const setField = (key, value) => {
    setFields((previous) => ({ ...previous, [key]: value }));
    setFieldErrors((previous) => ({ ...previous, [key]: undefined }));
    setError('');
  };
  const change = (key) => (event) => setField(key, event.target.value);

  async function submit(event) {
    event.preventDefault();
    if (saving.current || loading || loadError) return;
    const selected = households.find((household) => String(household.householdId) === fields.householdId);
    const errors = {};
    if (!selected) errors.householdId = 'Chọn căn hộ có hộ hiệu lực.';
    if (!fields.description.trim()) errors.description = 'Nhập mô tả khoản thu.';
    if (!fields.feeTypeCode) errors.feeTypeCode = 'Chọn loại khoản thu.';
    if (!/^[1-9][0-9]{0,14}$/.test(fields.amount)) errors.amount = 'Nhập số tiền nguyên dương, tối đa 15 chữ số.';
    if (!fields.dueDate || fields.dueDate <= businessToday()) errors.dueDate = 'Hạn nộp phải sau ngày hiện tại.';
    setFieldErrors(errors);
    if (Object.keys(errors).length) return;
    setError('');
    saving.current = true;
    setBusy(true);
    try {
      const body = { ...fields, description: fields.description.trim(), apartmentNumber: selected.apartmentNumber };
      const payload = JSON.stringify(body);
      if (pending.current?.payload !== payload) {
        pending.current = { payload, key: requestKey() };
      }
      const { data } = await api.post('/admin/bills/apartment-charges', {
        ...body, idempotencyKey: pending.current.key,
      });
      pending.current = null;
      setFields(initialFields);
      onIssued(data);
      onClose();
    } catch (failure) {
      const problems = failure.response?.data;
      if (problems?.fields) setFieldErrors(problems.fields);
      setError(problems?.detail || problems?.message || 'Không thể gửi yêu cầu tạo khoản thu. Vui lòng thử lại.');
    } finally {
      saving.current = false;
      setBusy(false);
    }
  }

  return (
    <Modal isOpen={isOpen} onClose={busy ? () => {} : onClose} closeOnOverlayClick={!busy} closeOnEsc={!busy} scrollBehavior="inside">
      <ModalOverlay />
      <ModalContent as="form" onSubmit={submit} noValidate>
        <ModalHeader>Tạo khoản thu riêng</ModalHeader>
        {!busy && <ModalCloseButton />}
        <ModalBody>
          <Stack spacing={4}>
            {(error || loadError) && <Alert status="error" role="alert"><AlertIcon />{error || loadError}</Alert>}
            <SearchableSelect id="apartment-charge-household" label="Căn hộ và hộ gia đình" isRequired
              value={fields.householdId} options={householdOptions(households)} placeholder="Chọn căn hộ"
              loading={loading} error={loadError} fieldError={fieldErrors.householdId || fieldErrors.apartmentNumber}
              isDisabled={busy} onChange={(id) => setField('householdId', id)} />
            <FormControl id="apartment-charge-description" isRequired isInvalid={Boolean(fieldErrors.description)}>
              <FormLabel htmlFor="apartment-charge-description">Mô tả khoản thu</FormLabel>
              <Textarea id="apartment-charge-description" value={fields.description} onChange={change('description')} maxLength={255} />
              <FormErrorMessage>{fieldErrors.description}</FormErrorMessage>
            </FormControl>
            <FormControl id="apartment-charge-type" isRequired isInvalid={Boolean(fieldErrors.feeTypeCode)}>
              <FormLabel htmlFor="apartment-charge-type">Loại khoản thu</FormLabel>
              <Select id="apartment-charge-type" value={fields.feeTypeCode} onChange={change('feeTypeCode')} placeholder="Chọn loại phí">
                {chargeTypes.map((type) => <option key={type.code} value={type.code}>{type.name}</option>)}
              </Select>
              <FormErrorMessage>{fieldErrors.feeTypeCode}</FormErrorMessage>
            </FormControl>
            <FormControl id="apartment-charge-amount" isRequired isInvalid={Boolean(fieldErrors.amount)}>
              <FormLabel htmlFor="apartment-charge-amount">Số tiền (VND)</FormLabel>
              <Input id="apartment-charge-amount" inputMode="numeric" pattern="[1-9][0-9]{0,14}"
                value={fields.amount} onChange={change('amount')} />
              <FormErrorMessage>{fieldErrors.amount}</FormErrorMessage>
            </FormControl>
            <FormControl id="apartment-charge-due" isRequired isInvalid={Boolean(fieldErrors.dueDate)}>
              <FormLabel htmlFor="apartment-charge-due">Hạn nộp</FormLabel>
              <Input id="apartment-charge-due" type="date" value={fields.dueDate} onChange={change('dueDate')} />
              <FormErrorMessage>{fieldErrors.dueDate}</FormErrorMessage>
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
