import {
  Alert, AlertIcon, Button, Checkbox, FormControl, FormErrorMessage, FormHelperText, FormLabel, Input,
  Modal, ModalBody, ModalCloseButton, ModalContent, ModalFooter, ModalHeader, ModalOverlay,
  SimpleGrid, Stack,
} from '@/bluemoon/ui';
import { useState } from 'react';
import api from '@/bluemoon/api';
import SearchableSelect, { residentOptions } from '@/bluemoon/components/fields/SearchableSelect';
import { ResidentFormDialog } from '@/bluemoon/views/admin/residents/ResidentProfilesPanel';
import { codes, phoneValue, validInterval } from '@/bluemoon/utils/businessInput';
import {
  businessToday, endpoint, errorMessage,
} from '@/bluemoon/views/admin/households/householdDisplay';

export default function HouseholdCreateDialog({ apartments, residents, onClose, onSaved, onResidentCreated }) {
  const today = businessToday();
  const [form, setForm] = useState({
    apartmentId: '',
    householdCode: '',
    contactPhone: '',
    startDate: today,
    endDate: '',
    headResidentId: '',
    headRelationshipToHead: 'Chủ hộ',
    headPrimaryResidence: true,
  });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [fields, setFields] = useState({});
  const [creatingResident, setCreatingResident] = useState(false);

  function changeField(event) {
    const { name, value, type, checked } = event.target;
    setForm((current) => ({
      ...current,
      [name]: type === 'checkbox' ? checked : value,
    }));
  }

  async function submit(event) {
    event.preventDefault();
    if (saving) return;
    setError('');
    const validation = {};
    const phone = phoneValue(form.contactPhone);
    if (!codes.household.test(form.householdCode.trim())) validation.householdCode = 'Mã hộ chỉ gồm chữ, số và dấu gạch ngang phân cách.';
    if (phone === null) validation.contactPhone = 'Số điện thoại không đúng định dạng.';
    if (!validInterval(form.startDate, form.endDate)) validation.endDate = 'Ngày kết thúc phải sau ngày bắt đầu.';
    setFields(validation);
    if (Object.keys(validation).length || !form.apartmentId || !form.headResidentId) return;
    setSaving(true);
    try {
      await api.post(endpoint, {
        ...form,
        endDate: form.endDate || null,
        householdCode: form.householdCode.trim(),
        contactPhone: phone || null,
        headRelationshipToHead: form.headRelationshipToHead.trim() || 'Chủ hộ',
      });
      onSaved('Đã tạo hộ gia đình và chủ hộ.');
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSaving(false);
    }
  }

  return (
    <><Modal isOpen onClose={onClose} closeOnOverlayClick={!saving} closeOnEsc={!saving} size="xl" scrollBehavior="inside">
      <ModalOverlay />
      <ModalContent>
        <ModalHeader>Tạo hộ gia đình mới</ModalHeader>
        <ModalCloseButton isDisabled={saving} />
        <form onSubmit={submit}>
          <ModalBody>
            <Stack spacing={4}>
              {error && <Alert status="error"><AlertIcon />{error}</Alert>}
              <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={4}>
                <SearchableSelect label="Căn hộ" options={apartments.map((item) => ({ id: item.id, label: item.apartmentNumber }))}
                  value={form.apartmentId} onChange={(apartmentId) => setForm((current) => ({ ...current, apartmentId }))} isRequired />
                <FormControl id="household-code" isRequired isInvalid={Boolean(fields.householdCode)}>
                  <FormLabel>Mã hộ gia đình</FormLabel>
                  <Input name="householdCode" value={form.householdCode} onChange={changeField} maxLength={32}
                    placeholder="VD: H-101-2026" />
                  <FormErrorMessage>{fields.householdCode}</FormErrorMessage>
                </FormControl>
                <FormControl id="household-phone" isInvalid={Boolean(fields.contactPhone)}>
                  <FormLabel>SĐT liên hệ hộ</FormLabel>
                  <Input name="contactPhone" type="tel" value={form.contactPhone} onChange={changeField} maxLength={32}
                    placeholder="09xxxxxxxx" />
                  <FormErrorMessage>{fields.contactPhone}</FormErrorMessage>
                </FormControl>
                <Stack spacing={1}>
                  <SearchableSelect label="Chủ hộ" value={form.headResidentId}
                    options={residentOptions(residents)}
                    onChange={(headResidentId) => setForm((current) => ({ ...current, headResidentId }))} isRequired />
                  <Button size="xs" variant="outline" alignSelf="start" type="button" onClick={() => setCreatingResident(true)}>Tạo nhân khẩu mới</Button>
                </Stack>
                <FormControl isRequired>
                  <FormLabel>Ngày bắt đầu</FormLabel>
                  <Input type="date" name="startDate" value={form.startDate} onChange={changeField} />
                </FormControl>
                <FormControl id="household-end-date" isInvalid={Boolean(fields.endDate)}>
                  <FormLabel>Đến trước ngày</FormLabel>
                  <Input type="date" name="endDate" value={form.endDate} onChange={changeField} />
                  <FormHelperText>Để trống nếu hộ đang ở không thời hạn.</FormHelperText>
                  <FormErrorMessage>{fields.endDate}</FormErrorMessage>
                </FormControl>
                <FormControl>
                  <FormLabel>Quan hệ chủ hộ</FormLabel>
                  <Input name="headRelationshipToHead" value={form.headRelationshipToHead}
                    onChange={changeField} maxLength={40} />
                </FormControl>
                <FormControl display="flex" alignItems="center" pt={{ base: 0, sm: 7 }}>
                  <Checkbox name="headPrimaryResidence" isChecked={form.headPrimaryResidence} onChange={changeField}>
                    Là nơi ở chính của chủ hộ
                  </Checkbox>
                </FormControl>
              </SimpleGrid>
            </Stack>
          </ModalBody>
          <ModalFooter gap={2}>
            <Button variant="ghost" onClick={onClose} isDisabled={saving}>Hủy</Button>
            <Button type="submit" colorScheme="blue" isLoading={saving} isDisabled={!form.apartmentId || !form.headResidentId}>Tạo hộ gia đình</Button>
          </ModalFooter>
        </form>
      </ModalContent>
    </Modal>
    {creatingResident && <ResidentFormDialog standaloneNotice onClose={() => setCreatingResident(false)}
      onSaved={(_, resident) => {
        onResidentCreated(resident);
        setForm((current) => ({ ...current, headResidentId: String(resident.id) }));
        setCreatingResident(false);
      }} />}
    </>
  );
}
