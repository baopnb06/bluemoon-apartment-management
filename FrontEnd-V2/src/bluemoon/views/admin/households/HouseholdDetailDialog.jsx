import {
  Alert, AlertIcon, Badge, Box, Button, Checkbox, Divider, Flex, FormControl, FormErrorMessage, FormLabel,
  Heading, Input, Modal, ModalBody, ModalCloseButton, ModalContent, ModalFooter, ModalHeader,
  ModalOverlay, Select, SimpleGrid, Spinner, Stack, Table, TableContainer, Tbody, Td, Text,
  Th, Thead, Tr,
} from '@/bluemoon/ui';
import { useEffect, useRef, useState } from 'react';
import api from '@/bluemoon/api';
import SearchableSelect, { residentOptions } from '@/bluemoon/components/fields/SearchableSelect';
import { ResidentFormDialog } from '@/bluemoon/views/admin/residents/ResidentProfilesPanel';
import { codes, phoneValue, validInterval } from '@/bluemoon/utils/businessInput';
import { formatArea } from '@/bluemoon/utils/formatters';
import {
  businessToday, endpoint, errorMessage, formatDate, statuses,
} from '@/bluemoon/views/admin/households/householdDisplay';

function Field({ label, children }) {
  return (
    <Box>
      <Text fontSize="xs" color="gray.500" textTransform="uppercase">{label}</Text>
      <Text fontWeight="medium">{children}</Text>
    </Box>
  );
}

export default function HouseholdDetailDialog({ id, residents, onClose, onSaved, onResidentCreated }) {
  const today = businessToday();
  const [detail, setDetail] = useState(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const savingRef = useRef(false);
  const [error, setError] = useState('');
  const [panel, setPanel] = useState('none');

  const [editHousehold, setEditHousehold] = useState({
    apartmentId: '', householdCode: '', contactPhone: '', startDate: '', endDate: '',
  });
  const [endHouseholdDate, setEndHouseholdDate] = useState(today);
  const [periodChange, setPeriodChange] = useState(null);
  const [extendMemberIds, setExtendMemberIds] = useState([]);
  const [addMember, setAddMember] = useState({
    residentId: '', relationshipToHead: 'Thành viên', primaryResidence: true, startDate: today, endDate: '',
  });
  const [transfer, setTransfer] = useState({
    newHeadMembershipId: '', effectiveDate: today, newHeadRelationship: 'Chủ hộ',
    keepPreviousHeadAsMember: true, previousHeadRelationship: 'Thành viên',
  });
  const [editingMember, setEditingMember] = useState(null);
  const [endingMember, setEndingMember] = useState(null);
  const [memberStatus, setMemberStatus] = useState('');
  const [creatingResident, setCreatingResident] = useState(false);
  const [editFields, setEditFields] = useState({});
  const [refreshKey, setRefreshKey] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    setError('');
    api.get(`${endpoint}/${id}`, { signal: controller.signal })
      .then(({ data }) => {
        setDetail(data);
        setEditHousehold({
          apartmentId: data.apartmentId,
          householdCode: data.householdCode,
          contactPhone: data.contactPhone ?? '',
          startDate: data.startDate,
          endDate: data.endDate ?? '',
        });
        setAddMember((current) => ({
          ...current,
          startDate: data.startDate > today ? data.startDate : today,
          endDate: data.endDate ?? '',
        }));
      })
      .catch((err) => {
        if (!controller.signal.aborted) setError(errorMessage(err));
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [id, refreshKey, today]);

  async function runAction(action, message) {
    if (savingRef.current) return;
    savingRef.current = true;
    setError('');
    setSaving(true);
    try {
      const { data } = await action();
      setDetail(data);
      setPanel('none');
      setPeriodChange(null);
      setEditingMember(null);
      setEndingMember(null);
      setRefreshKey((k) => k + 1);
      onSaved(message);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      savingRef.current = false;
      setSaving(false);
    }
  }

  async function preparePeriodChange(payload) {
    if (savingRef.current) return;
    savingRef.current = true;
    setSaving(true);
    setError('');
    setExtendMemberIds([]);
    try {
      const { data } = await api.post(`${endpoint}/${id}/period-preview`, payload);
      setPeriodChange({ payload, preview: data });
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      savingRef.current = false;
      setSaving(false);
    }
  }

  const eligibleTransferTargets = (detail?.memberships ?? []).filter(
    (m) => !m.head && !m.systemProfile && m.status !== 'ENDED',
  );

  function openPanel(next) {
    setError('');
    setPeriodChange(null);
    setEditingMember(null);
    setEndingMember(null);
    setPanel(next);
    if (next === 'transfer' && eligibleTransferTargets.length > 0) {
      setTransfer((current) => ({
        ...current,
        newHeadMembershipId: eligibleTransferTargets[0].id,
      }));
    }
  }

  return (
    <Modal isOpen onClose={onClose} closeOnOverlayClick={!saving} closeOnEsc={!saving} size="4xl" scrollBehavior="inside">
      <ModalOverlay />
      <ModalContent>
        <ModalHeader>
          {detail ? `Chi tiết hộ ${detail.householdCode}` : 'Chi tiết hộ gia đình'}
        </ModalHeader>
        <ModalCloseButton isDisabled={saving} />
        <ModalBody>
          <Stack spacing={5}>
            {error && <Alert status="error"><AlertIcon />{error}</Alert>}
            {loading && <Flex justify="center" py={6}><Spinner label="Đang tải chi tiết hộ" /></Flex>}

            {!loading && detail && (
              <>
                <SimpleGrid columns={{ base: 1, sm: 3 }} spacing={4}>
                  <Field label="Mã hộ">{detail.householdCode}</Field>
                  <Field label="Căn hộ">
                    {detail.apartmentNumber}
                    {detail.apartmentFloor != null ? ` · Tầng ${detail.apartmentFloor}` : ''}
                    {detail.apartmentArea != null ? ` · ${formatArea(detail.apartmentArea)}` : ''}
                  </Field>
                  <Field label="Trạng thái">
                    <Badge colorScheme={statuses[detail.status].color}>{statuses[detail.status].label}</Badge>
                  </Field>
                  <Field label="SĐT liên hệ">{detail.contactPhone || '—'}</Field>
                  <Field label="Từ ngày">{formatDate(detail.startDate)}</Field>
                  <Field label="Đến trước ngày">{formatDate(detail.endDate)}</Field>
                </SimpleGrid>

                <Flex gap={2} wrap="wrap">
                  <Button size="sm" variant="outline" isDisabled={saving} onClick={() => openPanel(panel === 'edit' ? 'none' : 'edit')}>
                    Chỉnh sửa hộ
                  </Button>
                  <Button size="sm" colorScheme="orange" variant="outline"
                    isDisabled={saving}
                    onClick={() => openPanel(panel === 'end' ? 'none' : 'end')}>
                    Kết thúc hộ
                  </Button>
                  <Button size="sm" colorScheme="blue"
                    isDisabled={saving}
                    onClick={() => openPanel(panel === 'addMember' ? 'none' : 'addMember')}>
                    Thêm thành viên
                  </Button>
                  <Button size="sm" colorScheme="purple" variant="outline"
                    isDisabled={saving || eligibleTransferTargets.length === 0}
                    onClick={() => openPanel(panel === 'transfer' ? 'none' : 'transfer')}>
                    Chuyển chủ hộ
                  </Button>
                </Flex>

                {panel === 'edit' && !periodChange && (
                  <Box as="form" p={4} borderWidth="1px" borderRadius="md"
                    onSubmit={(e) => {
                      e.preventDefault();
                      const validation = {};
                      const phone = phoneValue(editHousehold.contactPhone);
                      if (!codes.household.test(editHousehold.householdCode.trim())) validation.code = 'Mã hộ không đúng định dạng.';
                      if (phone === null) validation.phone = 'Số điện thoại không đúng định dạng.';
                      if (!validInterval(editHousehold.startDate, editHousehold.endDate)) validation.end = 'Ngày kết thúc phải sau ngày bắt đầu.';
                      setEditFields(validation);
                      if (Object.keys(validation).length) return;
                      const payload = {
                        ...editHousehold,
                        householdCode: editHousehold.householdCode.trim(),
                        contactPhone: phone || null,
                        endDate: editHousehold.endDate || null,
                      };
                      if (payload.endDate !== (detail.endDate ?? null)) {
                        preparePeriodChange(payload);
                      } else {
                        runAction(() => api.put(`${endpoint}/${id}`, payload), 'Đã cập nhật thông tin hộ.');
                      }
                    }}>
                    <Heading size="xs" mb={3}>Cập nhật thông tin hộ</Heading>
                    <SimpleGrid as="fieldset" disabled={saving} columns={{ base: 1, sm: 2 }} spacing={3}>
                      <FormControl id="edit-household-code" isRequired isInvalid={Boolean(editFields.code)}>
                        <FormLabel>Mã hộ</FormLabel>
                        <Input value={editHousehold.householdCode} maxLength={32}
                          onChange={(e) => setEditHousehold({ ...editHousehold, householdCode: e.target.value })} />
                        <FormErrorMessage>{editFields.code}</FormErrorMessage>
                      </FormControl>
                      <FormControl id="edit-household-phone" isInvalid={Boolean(editFields.phone)}>
                        <FormLabel>SĐT liên hệ</FormLabel>
                        <Input value={editHousehold.contactPhone} maxLength={32}
                          onChange={(e) => setEditHousehold({ ...editHousehold, contactPhone: e.target.value })} />
                        <FormErrorMessage>{editFields.phone}</FormErrorMessage>
                      </FormControl>
                      <FormControl isRequired>
                        <FormLabel>Từ ngày</FormLabel>
                        <Input type="date" value={editHousehold.startDate}
                          onChange={(e) => setEditHousehold({ ...editHousehold, startDate: e.target.value })} />
                      </FormControl>
                      <FormControl id="edit-household-end" isInvalid={Boolean(editFields.end)}>
                        <FormLabel>Đến trước ngày</FormLabel>
                        <Input type="date" value={editHousehold.endDate}
                          onChange={(e) => setEditHousehold({ ...editHousehold, endDate: e.target.value })} />
                        <Text fontSize="sm" color="gray.600">Để trống nếu cư trú vô thời hạn.</Text>
                        <FormErrorMessage>{editFields.end}</FormErrorMessage>
                      </FormControl>
                    </SimpleGrid>
                    <Flex mt={3} gap={2} justify="flex-end">
                      <Button size="sm" variant="ghost" isDisabled={saving} onClick={() => openPanel('none')}>Đóng</Button>
                      <Button size="sm" type="submit" colorScheme="blue" isLoading={saving}>
                        {editHousehold.endDate !== (detail.endDate ?? '') ? 'Xem trước thay đổi' : 'Lưu'}
                      </Button>
                    </Flex>
                  </Box>
                )}

                {panel === 'end' && !periodChange && (
                  <Box as="form" p={4} borderWidth="1px" borderRadius="md"
                    onSubmit={(e) => {
                      e.preventDefault();
                      if (detail.endDate && endHouseholdDate >= detail.endDate) {
                        setError('Chọn ngày sớm hơn ngày kết thúc hiện tại. Để gia hạn, dùng Chỉnh sửa hộ.');
                        return;
                      }
                      preparePeriodChange({
                        apartmentId: detail.apartmentId, householdCode: detail.householdCode,
                        contactPhone: detail.contactPhone, startDate: detail.startDate, endDate: endHouseholdDate,
                      });
                    }}>
                    <Heading size="xs" mb={2}>Kết thúc hộ gia đình</Heading>
                    <Text fontSize="sm" color="gray.600" mb={3}>
                      Các thành viên còn hiệu lực của hộ sẽ kết thúc cùng mốc ngày này và vẫn giữ nguyên lịch sử.
                    </Text>
                    <Flex gap={3} align="flex-end" wrap="wrap">
                      <FormControl id="close-household-end" isRequired isDisabled={saving} maxW="240px">
                        <FormLabel>Ngày kết thúc</FormLabel>
                        <Input type="date" value={endHouseholdDate}
                          onChange={(e) => setEndHouseholdDate(e.target.value)} />
                      </FormControl>
                      <Button size="sm" type="submit" colorScheme="orange" isLoading={saving}>Xem trước thay đổi</Button>
                      <Button size="sm" variant="ghost" isDisabled={saving} onClick={() => openPanel('none')}>Hủy</Button>
                    </Flex>
                  </Box>
                )}

                {periodChange && (
                  <Stack p={4} borderWidth="1px" borderRadius="md" spacing={3}>
                    <Heading size="sm">{periodChange.preview.shortening ? 'Rút ngắn thời hạn hộ' : 'Gia hạn thời hạn hộ'}</Heading>
                    <Text>
                      Ngày kết thúc {periodChange.preview.currentEndDate ? formatDate(periodChange.preview.currentEndDate) : 'vô thời hạn'}
                      {' → '}
                      {periodChange.preview.proposedEndDate ? formatDate(periodChange.preview.proposedEndDate) : 'vô thời hạn'}
                    </Text>
                    <Alert status={periodChange.preview.shortening ? 'warning' : 'info'}>
                      <AlertIcon />
                      {periodChange.preview.shortening
                        ? 'Các thành viên dưới đây sẽ kết thúc tư cách thành viên cùng ngày kết thúc mới của hộ.'
                        : 'Chủ hộ ở giai đoạn cuối sẽ được gia hạn để phụ trách đến hết thời hạn mới của hộ.'}
                    </Alert>
                    <Stack as="ul" pl={5} spacing={1}>
                      {periodChange.preview.requiredMembers.map((member) => (
                        <Text as="li" key={member.id}>
                          {member.fullName} · {member.head ? 'Chủ hộ' : member.relationshipToHead}
                          {member.endDate ? ` · Đến trước ${formatDate(member.endDate)}` : ' · Vô thời hạn'}
                        </Text>
                      ))}
                    </Stack>
                    {periodChange.preview.optionalMembers.length > 0 && (
                      <Stack spacing={1}>
                        <Text fontWeight="medium">Chọn thêm thành viên cần gia hạn</Text>
                        {periodChange.preview.optionalMembers.map((member) => (
                          <Checkbox key={member.id} isDisabled={saving} isChecked={extendMemberIds.includes(member.id)}
                            onChange={(event) => {
                              const checked = event.target.checked;
                              setExtendMemberIds((ids) => checked ? [...ids, member.id] : ids.filter((memberId) => memberId !== member.id));
                            }}>
                            {member.fullName} · {member.relationshipToHead}
                          </Checkbox>
                        ))}
                      </Stack>
                    )}
                    <Flex gap={2} justify="flex-end">
                      <Button size="sm" variant="ghost" isDisabled={saving}
                        onClick={() => { setPeriodChange(null); setError(''); }}>Quay lại</Button>
                      <Button size="sm" colorScheme={periodChange.preview.shortening ? 'orange' : 'blue'} isLoading={saving}
                        onClick={() => runAction(() => api.put(`${endpoint}/${id}`, {
                          ...periodChange.payload,
                          periodConfirmation: { revision: periodChange.preview.revision, extendMemberIds },
                        }), 'Đã cập nhật thời hạn hộ và các thành viên liên quan.')}>
                        Xác nhận thay đổi
                      </Button>
                    </Flex>
                  </Stack>
                )}

                {panel === 'addMember' && (
                  <Box as="form" p={4} borderWidth="1px" borderRadius="md"
                    onSubmit={(e) => {
                      e.preventDefault();
                      if (!addMember.residentId) { setError('Chọn nhân khẩu trước khi thêm thành viên.'); return; }
                      if (!validInterval(addMember.startDate, addMember.endDate)) { setError('Ngày kết thúc phải sau ngày bắt đầu.'); return; }
                      runAction(() => api.post(`${endpoint}/${id}/memberships`, {
                        ...addMember,
                        head: false,
                        endDate: addMember.endDate || null,
                      }), 'Đã thêm thành viên vào hộ.');
                    }}>
                    <Heading size="xs" mb={3}>Thêm thành viên mới</Heading>
                    <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={3}>
                      <Stack spacing={1}>
                        <SearchableSelect label="Cư dân" value={addMember.residentId}
                          options={residentOptions(residents)}
                          onChange={(residentId) => setAddMember((current) => ({ ...current, residentId }))} isRequired />
                        <Button size="xs" variant="outline" alignSelf="start" type="button"
                          onClick={() => setCreatingResident(true)}>Tạo nhân khẩu mới</Button>
                      </Stack>
                      <FormControl isRequired>
                        <FormLabel>Quan hệ với chủ hộ</FormLabel>
                        <Input value={addMember.relationshipToHead} maxLength={40}
                          onChange={(e) => setAddMember({ ...addMember, relationshipToHead: e.target.value })} />
                      </FormControl>
                      <FormControl isRequired>
                        <FormLabel>Từ ngày</FormLabel>
                        <Input type="date" value={addMember.startDate}
                          onChange={(e) => setAddMember({ ...addMember, startDate: e.target.value })} />
                      </FormControl>
                      <FormControl>
                        <FormLabel>Đến trước ngày</FormLabel>
                        <Input type="date" value={addMember.endDate}
                          onChange={(e) => setAddMember({ ...addMember, endDate: e.target.value })} />
                      </FormControl>
                    </SimpleGrid>
                    <Checkbox mt={3} isChecked={addMember.primaryResidence}
                      onChange={(e) => setAddMember({ ...addMember, primaryResidence: e.target.checked })}>
                      Là nơi ở chính của cư dân
                    </Checkbox>
                    <Flex mt={3} gap={2} justify="flex-end">
                      <Button size="sm" variant="ghost" onClick={() => setPanel('none')}>Hủy</Button>
                      <Button size="sm" type="submit" colorScheme="blue" isLoading={saving}>Thêm thành viên</Button>
                    </Flex>
                  </Box>
                )}

                {panel === 'transfer' && (
                  <Box as="form" p={4} borderWidth="1px" borderRadius="md"
                    onSubmit={(e) => {
                      e.preventDefault();
                      runAction(() => api.put(`${endpoint}/${id}/transfer-head`, transfer),
                        'Đã chuyển quyền chủ hộ.');
                    }}>
                    <Heading size="xs" mb={3}>Chuyển quyền chủ hộ (trong một giao dịch)</Heading>
                    <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={3}>
                      <FormControl isRequired>
                        <FormLabel>Thành viên nhận quyền chủ hộ</FormLabel>
                        <Select value={transfer.newHeadMembershipId}
                          onChange={(e) => setTransfer({ ...transfer, newHeadMembershipId: e.target.value })}>
                          {eligibleTransferTargets.map((member) => (
                            <option key={member.id} value={member.id}>
                              {member.fullName} ({member.relationshipToHead})
                            </option>
                          ))}
                        </Select>
                      </FormControl>
                      <FormControl isRequired>
                        <FormLabel>Ngày hiệu lực chuyển</FormLabel>
                        <Input type="date" value={transfer.effectiveDate}
                          onChange={(e) => setTransfer({ ...transfer, effectiveDate: e.target.value })} />
                      </FormControl>
                      <FormControl>
                        <FormLabel>Quan hệ chủ hộ mới</FormLabel>
                        <Input value={transfer.newHeadRelationship} maxLength={40}
                          onChange={(e) => setTransfer({ ...transfer, newHeadRelationship: e.target.value })} />
                      </FormControl>
                      <FormControl>
                        <FormLabel>Quan hệ mới của chủ hộ cũ</FormLabel>
                        <Input value={transfer.previousHeadRelationship} maxLength={40}
                          isDisabled={!transfer.keepPreviousHeadAsMember}
                          onChange={(e) => setTransfer({ ...transfer, previousHeadRelationship: e.target.value })} />
                      </FormControl>
                    </SimpleGrid>
                    <Checkbox mt={3} isChecked={transfer.keepPreviousHeadAsMember}
                      onChange={(e) => setTransfer({ ...transfer, keepPreviousHeadAsMember: e.target.checked })}>
                      Giữ chủ hộ cũ ở lại hộ với vai trò thành viên
                    </Checkbox>
                    <Flex mt={3} gap={2} justify="flex-end">
                      <Button size="sm" variant="ghost" onClick={() => setPanel('none')}>Hủy</Button>
                      <Button size="sm" type="submit" colorScheme="purple" isLoading={saving}>Xác nhận chuyển</Button>
                    </Flex>
                  </Box>
                )}

                <Divider />

                <Box>
                  <Flex justify="space-between" align="center" wrap="wrap" gap={2} mb={3}>
                    <Heading size="sm">Thành viên đang cư trú {detail.memberships.filter((member) => member.status === 'ACTIVE' && !member.systemProfile).length}
                      {' · '}Tổng số bản ghi {detail.memberships.length}</Heading>
                    <Select aria-label="Lọc lịch sử thành viên" size="sm" width="auto"
                      value={memberStatus} onChange={(event) => setMemberStatus(event.target.value)}>
                      <option value="">Tất cả bản ghi</option>
                      {Object.entries(statuses).map(([key, status]) => <option key={key} value={key}>{status.label}</option>)}
                    </Select>
                  </Flex>
                  <TableContainer>
                    <Table size="sm">
                      <Thead>
                        <Tr>
                          <Th>Họ tên</Th>
                          <Th>Quan hệ</Th>
                          <Th>Vai trò</Th>
                          <Th>Nơi ở chính</Th>
                          <Th>Từ ngày</Th>
                          <Th>Đến trước ngày</Th>
                          <Th>Trạng thái</Th>
                          <Th>Thao tác</Th>
                        </Tr>
                      </Thead>
                      <Tbody>
                        {detail.memberships.filter((member) => !memberStatus || member.status === memberStatus).map((member) => (
                          <Tr key={member.id}>
                            <Td fontWeight="semibold">{member.fullName}</Td>
                            <Td>{member.relationshipToHead}</Td>
                            <Td>{member.head ? <Badge colorScheme="purple">Chủ hộ</Badge> : 'Thành viên'}</Td>
                            <Td>{member.primaryResidence ? 'Có' : 'Không'}</Td>
                            <Td>{formatDate(member.startDate)}</Td>
                            <Td>{formatDate(member.endDate)}</Td>
                            <Td>
                              {member.systemProfile ? <Badge>Hồ sơ hệ thống</Badge>
                                : <Badge colorScheme={statuses[member.status].color}>{statuses[member.status].label}</Badge>}
                            </Td>
                            <Td>
                              <Flex gap={1}>
                                <Button size="xs" variant="outline" isDisabled={member.systemProfile}
                                  onClick={() => {
                                    setError('');
                                    setEndingMember(null);
                                    setEditingMember({
                                      id: member.id,
                                      fullName: member.fullName,
                                      relationshipToHead: member.relationshipToHead,
                                      primaryResidence: member.primaryResidence,
                                      startDate: member.startDate,
                                      endDate: member.endDate ?? '',
                                    });
                                  }}>
                                  Sửa
                                </Button>
                                {!member.head && !member.systemProfile && member.status !== 'ENDED' && (
                                  <Button size="xs" colorScheme="orange" variant="outline"
                                    onClick={() => {
                                      setError('');
                                      setEditingMember(null);
                                      setEndingMember({ id: member.id, fullName: member.fullName, endDate: today });
                                    }}>
                                    Kết thúc
                                  </Button>
                                )}
                              </Flex>
                            </Td>
                          </Tr>
                        ))}
                      </Tbody>
                    </Table>
                  </TableContainer>
                </Box>

                {editingMember && (
                  <Box as="form" p={4} borderWidth="1px" borderRadius="md"
                    onSubmit={(e) => {
                      e.preventDefault();
                      runAction(() => api.put(`${endpoint}/${id}/memberships/${editingMember.id}`, {
                        relationshipToHead: editingMember.relationshipToHead,
                        primaryResidence: editingMember.primaryResidence,
                        startDate: editingMember.startDate,
                        endDate: editingMember.endDate || null,
                      }), 'Đã cập nhật thành viên.');
                    }}>
                    <Heading size="xs" mb={3}>Cập nhật thành viên: {editingMember.fullName}</Heading>
                    <SimpleGrid columns={{ base: 1, sm: 3 }} spacing={3}>
                      <FormControl isRequired>
                        <FormLabel>Quan hệ với chủ hộ</FormLabel>
                        <Input value={editingMember.relationshipToHead} maxLength={40}
                          onChange={(e) => setEditingMember({ ...editingMember, relationshipToHead: e.target.value })} />
                      </FormControl>
                      <FormControl isRequired>
                        <FormLabel>Từ ngày</FormLabel>
                        <Input type="date" value={editingMember.startDate}
                          onChange={(e) => setEditingMember({ ...editingMember, startDate: e.target.value })} />
                      </FormControl>
                      <FormControl>
                        <FormLabel>Đến trước ngày</FormLabel>
                        <Input type="date" value={editingMember.endDate}
                          onChange={(e) => setEditingMember({ ...editingMember, endDate: e.target.value })} />
                      </FormControl>
                    </SimpleGrid>
                    <Checkbox mt={3} isChecked={editingMember.primaryResidence}
                      onChange={(e) => setEditingMember({ ...editingMember, primaryResidence: e.target.checked })}>
                      Là nơi ở chính
                    </Checkbox>
                    <Flex mt={3} gap={2} justify="flex-end">
                      <Button size="xs" variant="ghost" onClick={() => setEditingMember(null)}>Hủy</Button>
                      <Button size="xs" type="submit" colorScheme="blue" isLoading={saving}>Lưu</Button>
                    </Flex>
                  </Box>
                )}

                {endingMember && (
                  <Box as="form" p={4} borderWidth="1px" borderRadius="md"
                    onSubmit={(e) => {
                      e.preventDefault();
                      runAction(() => api.put(`${endpoint}/${id}/memberships/${endingMember.id}/end`,
                        { endDate: endingMember.endDate }), 'Đã kết thúc tư cách thành viên.');
                    }}>
                    <Heading size="xs" mb={3}>Kết thúc tư cách thành viên: {endingMember.fullName}</Heading>
                    <Flex gap={3} align="flex-end" wrap="wrap">
                      <FormControl isRequired maxW="240px">
                        <FormLabel>Ngày kết thúc</FormLabel>
                        <Input type="date" value={endingMember.endDate}
                          onChange={(e) => setEndingMember({ ...endingMember, endDate: e.target.value })} />
                      </FormControl>
                      <Button size="xs" type="submit" colorScheme="orange" isLoading={saving}>Xác nhận</Button>
                      <Button size="xs" variant="ghost" onClick={() => setEndingMember(null)}>Hủy</Button>
                    </Flex>
                  </Box>
                )}
              </>
            )}
          </Stack>
        </ModalBody>
        <ModalFooter>
          <Button variant="ghost" onClick={onClose} isDisabled={saving}>Đóng</Button>
        </ModalFooter>
      </ModalContent>
      {creatingResident && <ResidentFormDialog standaloneNotice onClose={() => setCreatingResident(false)}
        onSaved={(_, resident) => {
          onResidentCreated(resident);
          setAddMember((current) => ({ ...current, residentId: String(resident.id) }));
          setCreatingResident(false);
        }} />}
    </Modal>
  );
}
