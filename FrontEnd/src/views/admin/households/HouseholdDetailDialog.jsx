import {
  Alert, AlertIcon, Badge, Box, Button, Checkbox, Divider, Flex, FormControl, FormLabel,
  Heading, Input, Modal, ModalBody, ModalCloseButton, ModalContent, ModalFooter, ModalHeader,
  ModalOverlay, Select, SimpleGrid, Spinner, Stack, Table, TableContainer, Tbody, Td, Text,
  Th, Thead, Tr,
} from '@chakra-ui/react';
import { useEffect, useState } from 'react';
import api from 'services/apiConfig';
import {
  businessToday, endpoint, errorMessage, formatDate, residentLabel, statuses,
} from './householdDisplay';

function Field({ label, children }) {
  return (
    <Box>
      <Text fontSize="xs" color="gray.500" textTransform="uppercase">{label}</Text>
      <Text fontWeight="medium">{children}</Text>
    </Box>
  );
}

export default function HouseholdDetailDialog({ id, residents, onClose, onSaved }) {
  const today = businessToday();
  const [detail, setDetail] = useState(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [panel, setPanel] = useState('none');

  const [editHousehold, setEditHousehold] = useState({
    apartmentId: '', householdCode: '', contactPhone: '', startDate: '', endDate: '',
  });
  const [endHouseholdDate, setEndHouseholdDate] = useState(today);
  const [addMember, setAddMember] = useState({
    residentId: '', relationshipToHead: 'Thành viên', primaryResidence: true, startDate: today, endDate: '',
  });
  const [transfer, setTransfer] = useState({
    newHeadMembershipId: '', effectiveDate: today, newHeadRelationship: 'Chủ hộ',
    keepPreviousHeadAsMember: true, previousHeadRelationship: 'Thành viên',
  });
  const [editingMember, setEditingMember] = useState(null);
  const [endingMember, setEndingMember] = useState(null);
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
    if (saving) return;
    setError('');
    setSaving(true);
    try {
      const { data } = await action();
      setDetail(data);
      setPanel('none');
      setEditingMember(null);
      setEndingMember(null);
      setRefreshKey((k) => k + 1);
      onSaved(message);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSaving(false);
    }
  }

  const eligibleTransferTargets = (detail?.memberships ?? []).filter(
    (m) => !m.head && m.status !== 'ENDED',
  );

  function openPanel(next) {
    setError('');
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
                    {detail.apartmentArea != null ? ` · ${detail.apartmentArea} m²` : ''}
                  </Field>
                  <Field label="Trạng thái">
                    <Badge colorScheme={statuses[detail.status].color}>{statuses[detail.status].label}</Badge>
                  </Field>
                  <Field label="SĐT liên hệ">{detail.contactPhone || '—'}</Field>
                  <Field label="Từ ngày">{formatDate(detail.startDate)}</Field>
                  <Field label="Đến trước ngày">{formatDate(detail.endDate)}</Field>
                </SimpleGrid>

                <Flex gap={2} wrap="wrap">
                  <Button size="sm" variant="outline" onClick={() => openPanel(panel === 'edit' ? 'none' : 'edit')}>
                    Chỉnh sửa hộ
                  </Button>
                  <Button size="sm" colorScheme="orange" variant="outline"
                    onClick={() => openPanel(panel === 'end' ? 'none' : 'end')}>
                    Kết thúc hộ
                  </Button>
                  <Button size="sm" colorScheme="blue"
                    onClick={() => openPanel(panel === 'addMember' ? 'none' : 'addMember')}>
                    Thêm thành viên
                  </Button>
                  <Button size="sm" colorScheme="purple" variant="outline"
                    isDisabled={eligibleTransferTargets.length === 0}
                    onClick={() => openPanel(panel === 'transfer' ? 'none' : 'transfer')}>
                    Chuyển chủ hộ
                  </Button>
                </Flex>

                {panel === 'edit' && (
                  <Box as="form" p={4} borderWidth="1px" borderRadius="md"
                    onSubmit={(e) => {
                      e.preventDefault();
                      runAction(() => api.put(`${endpoint}/${id}`, {
                        ...editHousehold,
                        contactPhone: editHousehold.contactPhone.trim() || null,
                        endDate: editHousehold.endDate || null,
                      }), 'Đã cập nhật thông tin hộ.');
                    }}>
                    <Heading size="xs" mb={3}>Cập nhật thông tin hộ</Heading>
                    <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={3}>
                      <FormControl isRequired>
                        <FormLabel>Mã hộ</FormLabel>
                        <Input value={editHousehold.householdCode} maxLength={32}
                          onChange={(e) => setEditHousehold({ ...editHousehold, householdCode: e.target.value })} />
                      </FormControl>
                      <FormControl>
                        <FormLabel>SĐT liên hệ</FormLabel>
                        <Input value={editHousehold.contactPhone} maxLength={32}
                          onChange={(e) => setEditHousehold({ ...editHousehold, contactPhone: e.target.value })} />
                      </FormControl>
                      <FormControl isRequired>
                        <FormLabel>Từ ngày</FormLabel>
                        <Input type="date" value={editHousehold.startDate}
                          onChange={(e) => setEditHousehold({ ...editHousehold, startDate: e.target.value })} />
                      </FormControl>
                      <FormControl>
                        <FormLabel>Đến trước ngày</FormLabel>
                        <Input type="date" value={editHousehold.endDate}
                          onChange={(e) => setEditHousehold({ ...editHousehold, endDate: e.target.value })} />
                      </FormControl>
                    </SimpleGrid>
                    <Flex mt={3} gap={2} justify="flex-end">
                      <Button size="sm" variant="ghost" onClick={() => setPanel('none')}>Đóng</Button>
                      <Button size="sm" type="submit" colorScheme="blue" isLoading={saving}>Lưu</Button>
                    </Flex>
                  </Box>
                )}

                {panel === 'end' && (
                  <Box as="form" p={4} borderWidth="1px" borderRadius="md"
                    onSubmit={(e) => {
                      e.preventDefault();
                      runAction(() => api.put(`${endpoint}/${id}/end`, { endDate: endHouseholdDate }),
                        'Đã kết thúc hộ gia đình.');
                    }}>
                    <Heading size="xs" mb={2}>Kết thúc hộ gia đình</Heading>
                    <Text fontSize="sm" color="gray.600" mb={3}>
                      Các thành viên còn hiệu lực của hộ sẽ kết thúc cùng mốc ngày này và vẫn giữ nguyên lịch sử.
                    </Text>
                    <Flex gap={3} align="flex-end" wrap="wrap">
                      <FormControl isRequired maxW="240px">
                        <FormLabel>Ngày kết thúc</FormLabel>
                        <Input type="date" value={endHouseholdDate}
                          onChange={(e) => setEndHouseholdDate(e.target.value)} />
                      </FormControl>
                      <Button size="sm" type="submit" colorScheme="orange" isLoading={saving}>Xác nhận kết thúc</Button>
                      <Button size="sm" variant="ghost" onClick={() => setPanel('none')}>Hủy</Button>
                    </Flex>
                  </Box>
                )}

                {panel === 'addMember' && (
                  <Box as="form" p={4} borderWidth="1px" borderRadius="md"
                    onSubmit={(e) => {
                      e.preventDefault();
                      runAction(() => api.post(`${endpoint}/${id}/memberships`, {
                        ...addMember,
                        head: false,
                        endDate: addMember.endDate || null,
                      }), 'Đã thêm thành viên vào hộ.');
                    }}>
                    <Heading size="xs" mb={3}>Thêm thành viên mới</Heading>
                    <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={3}>
                      <FormControl isRequired>
                        <FormLabel>Cư dân</FormLabel>
                        <Select placeholder="Chọn cư dân" value={addMember.residentId}
                          onChange={(e) => setAddMember({ ...addMember, residentId: e.target.value })}>
                          {residents.map((resident) => (
                            <option key={resident.id} value={resident.id}>{residentLabel(resident)}</option>
                          ))}
                        </Select>
                      </FormControl>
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
                  <Heading size="sm" mb={3}>Danh sách thành viên ({detail.memberships.length})</Heading>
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
                        {detail.memberships.map((member) => (
                          <Tr key={member.id}>
                            <Td fontWeight="semibold">{member.fullName}</Td>
                            <Td>{member.relationshipToHead}</Td>
                            <Td>{member.head ? <Badge colorScheme="purple">Chủ hộ</Badge> : 'Thành viên'}</Td>
                            <Td>{member.primaryResidence ? 'Có' : 'Không'}</Td>
                            <Td>{formatDate(member.startDate)}</Td>
                            <Td>{formatDate(member.endDate)}</Td>
                            <Td>
                              <Badge colorScheme={statuses[member.status].color}>{statuses[member.status].label}</Badge>
                            </Td>
                            <Td>
                              <Flex gap={1}>
                                <Button size="xs" variant="outline"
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
                                {!member.head && member.status !== 'ENDED' && (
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
    </Modal>
  );
}
