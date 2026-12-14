import {
  Alert, AlertIcon, Badge, Button, Flex, FormControl, FormHelperText, FormLabel, Input,
  Modal, ModalBody, ModalCloseButton, ModalContent, ModalFooter, ModalHeader, ModalOverlay,
  Select, SimpleGrid, Spinner, Stack, Text,
} from '@/bluemoon/ui';
import { useEffect, useState } from 'react';
import api from '@/bluemoon/api';
import SearchableHouseholdInput from '@/bluemoon/components/fields/SearchableHouseholdInput';
import { businessToday, endpoint, errorMessage, formatDate, householdLabel, statuses, types } from '@/bluemoon/views/admin/vehicles/vehicleDisplay';

export function covers(option, start, end) {
  return start && option.startDate <= start && (!option.endDate || (end && option.endDate >= end));
}

export default function VehicleDialog({ id, households, onClose, onSaved }) {
  const today = businessToday();
  const url = id ? endpoint + '/' + id : endpoint;
  const [mode, setMode] = useState(id ? 'detail' : 'create');
  const [vehicle, setVehicle] = useState(null);
  const [form, setForm] = useState({
    licensePlate: '', vehicleType: 'MOTORBIKE', householdId: '', registeredByMembershipId: '',
    registeredFrom: today, registeredUntil: '',
  });
  const [end, setEnd] = useState('');
  const [memberships, setMemberships] = useState([]);
  const [membershipLoading, setMembershipLoading] = useState(false);
  const [membershipError, setMembershipError] = useState('');
  const [loading, setLoading] = useState(Boolean(id));
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const householdId = mode === 'create' ? form.householdId : vehicle?.householdId;

  useEffect(() => {
    if (!id) return;
    const controller = new AbortController();
    api.get(url, { signal: controller.signal })
      .then(({ data }) => {
        setVehicle(data);
        setForm({
          licensePlate: data.licensePlate, vehicleType: data.vehicleType, householdId: data.householdId,
          registeredByMembershipId: data.registeredByMembershipId ?? '',
          registeredFrom: data.registeredFrom, registeredUntil: data.registeredUntil ?? '',
        });
      })
      .catch((err) => {
        if (!controller.signal.aborted) setError(errorMessage(err));
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [id, url]);

  useEffect(() => {
    setMemberships([]);
    setMembershipError('');
    setMembershipLoading(Boolean(householdId));
    if (!householdId) return;
    const controller = new AbortController();
    api.get(endpoint + '/households/' + householdId + '/memberships', { signal: controller.signal })
      .then(({ data }) => setMemberships(data))
      .catch((err) => {
        if (!controller.signal.aborted) setMembershipError(errorMessage(err));
      })
      .finally(() => {
        if (!controller.signal.aborted) setMembershipLoading(false);
      });
    return () => controller.abort();
  }, [householdId]);

  function changeField(event) {
    const { name, value } = event.target;
    setForm((current) => ({
      ...current,
      ...(['householdId', 'registeredFrom', 'registeredUntil'].includes(name) && { registeredByMembershipId: '' }),
      [name]: value,
    }));
  }

  async function save(event) {
    event.preventDefault();
    if (saving) return;
    setError('');
    setSaving(true);
    try {
      if (mode === 'end') {
        await api.put(url + '/end-registration', { registeredUntil: end });
        onSaved('Đã cập nhật ngày kết thúc đăng ký.');
      } else {
        const payload = {
          ...form, registeredUntil: form.registeredUntil || null,
          registeredByMembershipId: form.registeredByMembershipId || null,
        };
        if (mode === 'create') {
          await api.post(url, payload);
          onSaved('Đã đăng ký phương tiện.');
        } else {
          await api.put(url, payload);
          onSaved('Đã cập nhật người đăng ký.');
        }
      }
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSaving(false);
    }
  }

  function show(nextMode) {
    setError('');
    setForm((current) => ({ ...current, registeredByMembershipId: vehicle.registeredByMembershipId ?? '' }));
    const tomorrowAfterStart = new Date(vehicle.registeredFrom + 'T00:00:00Z');
    tomorrowAfterStart.setUTCDate(tomorrowAfterStart.getUTCDate() + 1);
    const firstEnd = tomorrowAfterStart.toISOString().slice(0, 10);
    setEnd(firstEnd > today ? firstEnd : today);
    setMode(nextMode);
  }

  const household = households.find((option) => option.id === vehicle?.householdId);
  const registrant = memberships.find((option) => option.id === vehicle?.registeredByMembershipId);
  const eligible = memberships.filter((option) => covers(option, form.registeredFrom, form.registeredUntil));
  const selectedHousehold = households.find((option) => String(option.id) === String(form.householdId));
  const title = {
    detail: 'Chi tiết đăng ký', create: 'Đăng ký phương tiện', edit: 'Chỉnh sửa người đăng ký', end: 'Kết thúc đăng ký',
  }[mode];

  return (
    <Modal isOpen onClose={onClose} closeOnOverlayClick={!saving} closeOnEsc={!saving} size="lg">
      <ModalOverlay />
      <ModalContent>
        <ModalHeader>{title}</ModalHeader>
        <ModalCloseButton isDisabled={saving} />
        <form onSubmit={save}>
          <ModalBody>
            <Stack spacing={4}>
              {error && <Alert status="error"><AlertIcon />{error}</Alert>}
              {loading && <Spinner label="Đang tải chi tiết" />}
              {mode === 'detail' && vehicle && (
                <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={4}>
                  <Field label="Biển số">{vehicle.licensePlate}</Field>
                  <Field label="Loại xe">{types[vehicle.vehicleType]}</Field>
                  <Field label="Hộ">{household ? householdLabel(household) : vehicle.householdId}</Field>
                  <Field label="Người đăng ký">{registrant?.fullName ?? vehicle.registeredByMembershipId ?? '—'}</Field>
                  <Field label="Từ ngày">{formatDate(vehicle.registeredFrom)}</Field>
                  <Field label="Đến trước ngày">{formatDate(vehicle.registeredUntil)}</Field>
                  <Field label="Trạng thái">
                    <Badge colorScheme={statuses[vehicle.status].color}>{statuses[vehicle.status].label}</Badge>
                  </Field>
                </SimpleGrid>
              )}
              {mode === 'create' && (
                <>
                  <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={4}>
                    <FormControl isRequired>
                      <FormLabel>Biển số</FormLabel>
                      <Input name="licensePlate" value={form.licensePlate} onChange={changeField} placeholder="30A-123.45"
                        pattern="[A-Za-z0-9 .\-]+" title="Chữ, số, dấu chấm, dấu gạch ngang và khoảng trắng" />
                    </FormControl>
                    <FormControl isRequired>
                      <FormLabel>Loại xe</FormLabel>
                      <Select name="vehicleType" value={form.vehicleType} onChange={changeField}>
                        {Object.entries(types).map(([key, label]) => <option key={key} value={key}>{label}</option>)}
                      </Select>
                    </FormControl>
                  </SimpleGrid>
                  <SearchableHouseholdInput id="vehicle-household" label="Hộ" value={form.householdId} options={households} isRequired
                    placeholder="Chọn hộ gia đình" helperText={selectedHousehold?.endDate ? `Hộ kết thúc vào ${formatDate(selectedHousehold.endDate)}.` : undefined}
                    onChange={(householdId) => setForm((current) => ({ ...current, householdId, registeredByMembershipId: '' }))} />
                  <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={4}>
                    <FormControl isRequired>
                      <FormLabel>Từ ngày</FormLabel>
                      <Input type="date" name="registeredFrom" min={selectedHousehold?.startDate || '1000-01-01'}
                        max="9999-12-31" value={form.registeredFrom} onChange={changeField} />
                    </FormControl>
                    <FormControl isRequired={Boolean(selectedHousehold?.endDate)}>
                      <FormLabel>Đến trước ngày</FormLabel>
                      <Input type="date" name="registeredUntil" min={form.registeredFrom || '1000-01-01'}
                        max={selectedHousehold?.endDate || '9999-12-31'} value={form.registeredUntil} onChange={changeField} />
                      {!selectedHousehold?.endDate &&
                        <FormHelperText>Để trống nếu chưa có ngày kết thúc.</FormHelperText>}
                    </FormControl>
                  </SimpleGrid>
                </>
              )}
              {(mode === 'create' || mode === 'edit') && (
                <FormControl>
                  <FormLabel>Người đăng ký</FormLabel>
                  <Select name="registeredByMembershipId" placeholder="Không chỉ định" value={form.registeredByMembershipId}
                    isDisabled={!householdId || membershipLoading || Boolean(membershipError)} onChange={changeField}>
                    {eligible.map((option) => <option key={option.id} value={option.id}>{option.fullName} · {formatDate(option.startDate)}</option>)}
                  </Select>
                  <FormHelperText>{membershipLoading ? 'Đang tải thành viên…' : 'Chỉ hiển thị thành viên có hiệu lực trong cả khoảng đăng ký.'}</FormHelperText>
                </FormControl>
              )}
              {membershipError && mode !== 'end' && <Alert status="error"><AlertIcon />Không tải được thành viên. {membershipError}</Alert>}
              {mode === 'end' && (
                <FormControl isRequired>
                  <FormLabel>Ngày kết thúc</FormLabel>
                  <Input type="date" min={today} max={vehicle.registeredUntil || '9999-12-31'}
                    value={end} onChange={(event) => setEnd(event.target.value)} />
                  <FormHelperText>Xe hết hiệu lực từ ngày này. Lịch sử đăng ký được giữ lại.</FormHelperText>
                </FormControl>
              )}
            </Stack>
          </ModalBody>
          <ModalFooter gap={2} flexWrap="wrap">
            {mode === 'detail' && vehicle?.status === 'SCHEDULED' &&
              <Button variant="outline" onClick={() => show('edit')}>Chỉnh sửa</Button>}
            {mode === 'detail' && vehicle && vehicle.status !== 'ENDED' &&
              <Button colorScheme="orange" onClick={() => show('end')}>Kết thúc đăng ký</Button>}
            {mode === 'detail' || mode === 'create' ?
              <Button variant="ghost" onClick={onClose} isDisabled={saving}>Đóng</Button> :
              <Button variant="ghost" onClick={() => show('detail')} isDisabled={saving}>Quay lại</Button>}
            {mode !== 'detail' && <Button type="submit" variant="brand" isLoading={saving}
              isDisabled={mode === 'edit' && (membershipLoading || Boolean(membershipError))}>
              {mode === 'end' ? 'Xác nhận kết thúc' : 'Lưu đăng ký'}
            </Button>}
          </ModalFooter>
        </form>
      </ModalContent>
    </Modal>
  );
}

function Field({ label, children }) {
  return <Flex direction="column"><Text fontSize="sm" fontWeight="semibold">{label}</Text><Text as="div">{children}</Text></Flex>;
}
