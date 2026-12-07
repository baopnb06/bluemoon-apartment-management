import {
  Alert, AlertIcon, Button, Checkbox, FormControl, FormHelperText, FormLabel, Input,
  Modal, ModalBody, ModalCloseButton, ModalContent, ModalFooter, ModalHeader, ModalOverlay,
  Select, SimpleGrid, Stack,
} from '@chakra-ui/react';
import { useState } from 'react';
import api from 'services/apiConfig';
import {
  apartmentLabel, businessToday, endpoint, errorMessage, residentLabel,
} from './householdDisplay';

export default function HouseholdCreateDialog({ apartments, residents, onClose, onSaved }) {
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
    setSaving(true);
    try {
      await api.post(endpoint, {
        ...form,
        endDate: form.endDate || null,
        contactPhone: form.contactPhone.trim() || null,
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
    <Modal isOpen onClose={onClose} closeOnOverlayClick={!saving} closeOnEsc={!saving} size="xl">
      <ModalOverlay />
      <ModalContent>
        <ModalHeader>Tạo hộ gia đình mới</ModalHeader>
        <ModalCloseButton isDisabled={saving} />
        <form onSubmit={submit}>
          <ModalBody>
            <Stack spacing={4}>
              {error && <Alert status="error"><AlertIcon />{error}</Alert>}
              <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={4}>
                <FormControl isRequired>
                  <FormLabel>Căn hộ</FormLabel>
                  <Select name="apartmentId" placeholder="Chọn căn hộ" value={form.apartmentId} onChange={changeField}>
                    {apartments.map((apartment) => (
                      <option key={apartment.id} value={apartment.id}>{apartmentLabel(apartment)}</option>
                    ))}
                  </Select>
                </FormControl>
                <FormControl isRequired>
                  <FormLabel>Mã hộ gia đình</FormLabel>
                  <Input name="householdCode" value={form.householdCode} onChange={changeField} maxLength={32}
                    placeholder="VD: H-101-2026" />
                </FormControl>
                <FormControl>
                  <FormLabel>SĐT liên hệ hộ</FormLabel>
                  <Input name="contactPhone" value={form.contactPhone} onChange={changeField} maxLength={32}
                    placeholder="09xxxxxxxx" />
                </FormControl>
                <FormControl isRequired>
                  <FormLabel>Chủ hộ</FormLabel>
                  <Select name="headResidentId" placeholder="Chọn cư dân làm chủ hộ"
                    value={form.headResidentId} onChange={changeField}>
                    {residents.map((resident) => (
                      <option key={resident.id} value={resident.id}>{residentLabel(resident)}</option>
                    ))}
                  </Select>
                </FormControl>
                <FormControl isRequired>
                  <FormLabel>Ngày bắt đầu</FormLabel>
                  <Input type="date" name="startDate" value={form.startDate} onChange={changeField} />
                </FormControl>
                <FormControl>
                  <FormLabel>Đến trước ngày</FormLabel>
                  <Input type="date" name="endDate" value={form.endDate} onChange={changeField} />
                  <FormHelperText>Để trống nếu hộ đang ở không thời hạn.</FormHelperText>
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
            <Button type="submit" colorScheme="blue" isLoading={saving}>Tạo hộ gia đình</Button>
          </ModalFooter>
        </form>
      </ModalContent>
    </Modal>
  );
}
