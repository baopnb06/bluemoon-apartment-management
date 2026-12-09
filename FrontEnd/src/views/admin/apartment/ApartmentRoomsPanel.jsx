import {
  Alert, AlertIcon, Badge, Box, Button, Divider, Flex, FormControl, FormLabel, Heading, Input,
  Modal, ModalBody, ModalCloseButton, ModalContent, ModalFooter, ModalHeader, ModalOverlay,
  Select, SimpleGrid, Spinner, Stack, Table, TableContainer, Tbody, Td, Text, Th, Thead, Tr, useToast,
} from '@chakra-ui/react';
import { useCallback, useEffect, useState } from 'react';
import api from 'services/apiConfig';
import Pager from 'views/admin/residents/Pager';
import usePagedList from 'views/admin/residents/usePagedList';
import { apartmentStatuses, apartmentTypes, errorMessage } from 'views/admin/residents/residentDisplay';

const endpoint = '/admin/apartments';
const emptyFilters = { query: '', status: '', floor: '' };
const emptyApartment = { apartmentNumber: '', roomNumber: '', floor: '', area: '', status: 'VACANT', type: 'STANDARD' };
const emptyRoom = { roomCode: '', kind: '', areaM2: '' };

function ApartmentFormDialog({ initial, onClose, onSaved }) {
  const [form, setForm] = useState(initial ? {
    apartmentNumber: initial.apartmentNumber, roomNumber: initial.roomNumber || '', floor: initial.floor ?? '',
    area: initial.area ?? '', status: initial.status, type: initial.type || 'STANDARD',
  } : emptyApartment);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  const change = (e) => setForm({ ...form, [e.target.name]: e.target.value });

  async function submit(event) {
    event.preventDefault();
    setSaving(true);
    setError('');
    const body = {
      ...form,
      apartmentNumber: form.apartmentNumber.trim(),
      roomNumber: form.roomNumber.trim(),
      floor: form.floor === '' ? null : Number(form.floor),
      area: form.area === '' ? null : Number(form.area),
      type: form.type || null,
    };
    try {
      if (initial) await api.put(`${endpoint}/${initial.id}`, body);
      else await api.post(endpoint, body);
      onSaved(initial ? 'Đã cập nhật căn hộ.' : 'Đã tạo căn hộ.');
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSaving(false);
    }
  }

  return (
    <Modal isOpen onClose={onClose} size="xl" closeOnOverlayClick={!saving}>
      <ModalOverlay />
      <ModalContent>
        <ModalHeader>{initial ? `Sửa căn hộ ${initial.apartmentNumber}` : 'Thêm căn hộ'}</ModalHeader>
        <ModalCloseButton isDisabled={saving} />
        <form onSubmit={submit}>
          <ModalBody>
            {error && <Alert status="error" mb={3}><AlertIcon />{error}</Alert>}
            <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={4}>
              <FormControl isRequired><FormLabel>Mã căn hộ</FormLabel>
                <Input name="apartmentNumber" value={form.apartmentNumber} onChange={change} maxLength={50} /></FormControl>
              <FormControl isRequired><FormLabel>Số phòng hiển thị</FormLabel>
                <Input name="roomNumber" value={form.roomNumber} onChange={change} maxLength={50} /></FormControl>
              <FormControl isRequired><FormLabel>Tầng</FormLabel>
                <Input type="number" min={1} name="floor" value={form.floor} onChange={change} /></FormControl>
              <FormControl isRequired><FormLabel>Diện tích (m²)</FormLabel>
                <Input type="number" min={1} step="0.1" name="area" value={form.area} onChange={change} /></FormControl>
              <FormControl isRequired><FormLabel>Trạng thái</FormLabel>
                <Select name="status" value={form.status} onChange={change}>
                  {Object.entries(apartmentStatuses).map(([k, v]) => <option key={k} value={k}>{v.label}</option>)}
                </Select></FormControl>
              <FormControl><FormLabel>Loại căn hộ</FormLabel>
                <Select name="type" value={form.type} onChange={change}>
                  {Object.entries(apartmentTypes).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
                </Select></FormControl>
            </SimpleGrid>
          </ModalBody>
          <ModalFooter gap={2}>
            <Button variant="ghost" onClick={onClose} isDisabled={saving}>Hủy</Button>
            <Button type="submit" colorScheme="blue" isLoading={saving}>Lưu</Button>
          </ModalFooter>
        </form>
      </ModalContent>
    </Modal>
  );
}

function ApartmentDetailDialog({ id, onClose, onChanged }) {
  const [detail, setDetail] = useState(null);
  const [error, setError] = useState('');
  const [room, setRoom] = useState(emptyRoom);
  const [editingRoomId, setEditingRoomId] = useState(null);
  const [busy, setBusy] = useState(false);
  const toast = useToast();

  const load = useCallback(() => {
    setError('');
    api.get(`${endpoint}/${id}`).then(({ data }) => setDetail(data)).catch((err) => setError(errorMessage(err)));
  }, [id]);

  useEffect(() => { load(); }, [load]);

  async function run(action, message) {
    setBusy(true);
    setError('');
    try {
      const { data } = await action();
      if (data) setDetail(data);
      toast({ title: message, status: 'success', isClosable: true });
      onChanged();
      return true;
    } catch (err) {
      setError(errorMessage(err));
      return false;
    } finally {
      setBusy(false);
    }
  }

  async function submitRoom(event) {
    event.preventDefault();
    const body = { roomCode: room.roomCode.trim(), kind: room.kind.trim(), areaM2: room.areaM2 === '' ? null : Number(room.areaM2) };
    const ok = await run(
      () => (editingRoomId
        ? api.put(`${endpoint}/${id}/rooms/${editingRoomId}`, body)
        : api.post(`${endpoint}/${id}/rooms`, body)),
      editingRoomId ? 'Đã cập nhật phòng.' : 'Đã thêm phòng.',
    );
    if (ok) { setRoom(emptyRoom); setEditingRoomId(null); }
  }

  return (
    <Modal isOpen onClose={onClose} size="4xl" scrollBehavior="inside">
      <ModalOverlay />
      <ModalContent>
        <ModalHeader>Chi tiết căn hộ {detail?.apartmentNumber}</ModalHeader>
        <ModalCloseButton />
        <ModalBody>
          {error && <Alert status="error" mb={3}><AlertIcon />{error}</Alert>}
          {!detail && !error && <Flex justify="center" py={6}><Spinner /></Flex>}
          {detail && (
            <Stack spacing={5}>
              <SimpleGrid columns={{ base: 2, md: 4 }} spacing={3}>
                <Box><Text fontSize="xs" color="gray.500">Tầng</Text><Text>{detail.floor}</Text></Box>
                <Box><Text fontSize="xs" color="gray.500">Diện tích</Text><Text>{detail.area} m²</Text></Box>
                <Box><Text fontSize="xs" color="gray.500">Loại</Text><Text>{apartmentTypes[detail.type] || '—'}</Text></Box>
                <Box><Text fontSize="xs" color="gray.500">Trạng thái</Text>
                  <Badge colorScheme={apartmentStatuses[detail.status]?.color}>{apartmentStatuses[detail.status]?.label}</Badge></Box>
              </SimpleGrid>
              <Divider />
              <Box>
                <Heading size="sm" mb={2}>Phòng ({detail.rooms.length})</Heading>
                <TableContainer>
                  <Table size="sm">
                    <Thead><Tr><Th>Mã phòng</Th><Th>Loại</Th><Th>Diện tích</Th><Th>Thao tác</Th></Tr></Thead>
                    <Tbody>
                      {detail.rooms.map((r) => (
                        <Tr key={r.id}>
                          <Td>{r.roomCode}</Td><Td>{r.kind}</Td><Td>{r.areaM2 ? `${r.areaM2} m²` : '—'}</Td>
                          <Td>
                            <Flex gap={2}>
                              <Button size="xs" variant="outline" onClick={() => {
                                setEditingRoomId(r.id);
                                setRoom({ roomCode: r.roomCode, kind: r.kind, areaM2: r.areaM2 ?? '' });
                              }}>Sửa</Button>
                              <Button size="xs" colorScheme="red" variant="outline" isDisabled={busy}
                                onClick={() => run(() => api.delete(`${endpoint}/${id}/rooms/${r.id}`), 'Đã xóa phòng.')}>Xóa</Button>
                            </Flex>
                          </Td>
                        </Tr>
                      ))}
                      {!detail.rooms.length && <Tr><Td colSpan={4} textAlign="center">Chưa có phòng.</Td></Tr>}
                    </Tbody>
                  </Table>
                </TableContainer>
                <Box as="form" onSubmit={submitRoom} mt={3}>
                  <SimpleGrid columns={{ base: 1, md: 4 }} spacing={2} alignItems="end">
                    <FormControl isRequired><FormLabel fontSize="sm">Mã phòng</FormLabel>
                      <Input size="sm" value={room.roomCode} maxLength={32} onChange={(e) => setRoom({ ...room, roomCode: e.target.value })} /></FormControl>
                    <FormControl isRequired><FormLabel fontSize="sm">Loại phòng</FormLabel>
                      <Input size="sm" value={room.kind} maxLength={40} placeholder="Phòng ngủ, bếp..."
                        onChange={(e) => setRoom({ ...room, kind: e.target.value })} /></FormControl>
                    <FormControl><FormLabel fontSize="sm">Diện tích (m²)</FormLabel>
                      <Input size="sm" type="number" step="0.1" min={0.1} value={room.areaM2}
                        onChange={(e) => setRoom({ ...room, areaM2: e.target.value })} /></FormControl>
                    <Flex gap={2}>
                      <Button size="sm" type="submit" colorScheme="blue" isLoading={busy}>{editingRoomId ? 'Lưu phòng' : 'Thêm phòng'}</Button>
                      {editingRoomId && <Button size="sm" variant="ghost" onClick={() => { setEditingRoomId(null); setRoom(emptyRoom); }}>Hủy</Button>}
                    </Flex>
                  </SimpleGrid>
                </Box>
              </Box>
              <Divider />
              <Box>
                <Heading size="sm" mb={2}>Cư dân đang ở ({detail.activeResidents.length})</Heading>
                <TableContainer>
                  <Table size="sm">
                    <Thead><Tr><Th>Họ tên</Th><Th>Mã hộ</Th><Th>Quan hệ với chủ hộ</Th></Tr></Thead>
                    <Tbody>
                      {detail.activeResidents.map((r) => (
                        <Tr key={`${r.householdId}-${r.residentId}`}>
                          <Td>{r.fullName} {r.head && <Badge ml={1} colorScheme="green">Chủ hộ</Badge>}</Td>
                          <Td>{r.householdCode}</Td><Td>{r.relationshipToHead}</Td>
                        </Tr>
                      ))}
                      {!detail.activeResidents.length && <Tr><Td colSpan={3} textAlign="center">Chưa có cư dân.</Td></Tr>}
                    </Tbody>
                  </Table>
                </TableContainer>
              </Box>
            </Stack>
          )}
        </ModalBody>
        <ModalFooter><Button onClick={onClose}>Đóng</Button></ModalFooter>
      </ModalContent>
    </Modal>
  );
}

export default function ApartmentRoomsPanel() {
  const [filters, setFilters] = useState(emptyFilters);
  const [query, setQuery] = useState({ page: 0 });
  const [revision, setRevision] = useState(0);
  const [editing, setEditing] = useState(null);
  const [detailId, setDetailId] = useState(null);
  const { listing, loading, error } = usePagedList(endpoint, query, revision);
  const toast = useToast();
  const refresh = () => setRevision((c) => c + 1);

  async function remove(item) {
    if (!window.confirm(`Xóa căn hộ ${item.apartmentNumber}?`)) return;
    try {
      await api.delete(`${endpoint}/${item.id}`);
      toast({ title: 'Đã xóa căn hộ.', status: 'success', isClosable: true });
      refresh();
    } catch (err) {
      toast({ title: errorMessage(err), status: 'error', isClosable: true });
    }
  }

  return (
    <Box>
      <Flex justify="space-between" align="center" gap={4} wrap="wrap" mb={5}>
        <Heading as="h2" size="md">Căn hộ &amp; phòng</Heading>
        <Button variant="brand" onClick={() => setEditing({})}>Thêm căn hộ</Button>
      </Flex>
      <Box as="form" mb={5} onSubmit={(e) => { e.preventDefault(); setQuery({ ...filters, page: 0 }); }}>
        <SimpleGrid columns={{ base: 1, sm: 3 }} spacing={3}>
          <FormControl><FormLabel>Tìm kiếm</FormLabel>
            <Input placeholder="Mã căn hộ, số phòng" value={filters.query}
              onChange={(e) => setFilters({ ...filters, query: e.target.value })} /></FormControl>
          <FormControl><FormLabel>Trạng thái</FormLabel>
            <Select placeholder="Tất cả" value={filters.status} onChange={(e) => setFilters({ ...filters, status: e.target.value })}>
              {Object.entries(apartmentStatuses).map(([k, v]) => <option key={k} value={k}>{v.label}</option>)}
            </Select></FormControl>
          <FormControl><FormLabel>Tầng</FormLabel>
            <Input type="number" min={1} value={filters.floor} onChange={(e) => setFilters({ ...filters, floor: e.target.value })} /></FormControl>
        </SimpleGrid>
        <Flex mt={3} gap={2}>
          <Button type="submit" colorScheme="blue">Áp dụng bộ lọc</Button>
          <Button variant="ghost" onClick={() => { setFilters(emptyFilters); setQuery({ page: 0 }); }}>Đặt lại</Button>
        </Flex>
      </Box>

      {loading && <Flex justify="center" py={8}><Spinner /></Flex>}
      {!loading && error && <Alert status="error"><AlertIcon />{error}
        <Button size="sm" ml="auto" onClick={refresh}>Thử lại</Button></Alert>}
      {!loading && !error && listing && (
        <>
          <TableContainer>
            <Table size="sm">
              <Thead><Tr><Th>Mã căn hộ</Th><Th>Số phòng</Th><Th>Tầng</Th><Th>Diện tích</Th><Th>Loại</Th>
                <Th>Trạng thái</Th><Th>Số phòng con</Th><Th>Cư dân</Th><Th>Thao tác</Th></Tr></Thead>
              <Tbody>
                {listing.items.map((item) => (
                  <Tr key={item.id}>
                    <Td fontWeight="semibold">{item.apartmentNumber}</Td>
                    <Td>{item.roomNumber}</Td><Td>{item.floor}</Td><Td>{item.area} m²</Td>
                    <Td>{apartmentTypes[item.type] || '—'}</Td>
                    <Td><Badge colorScheme={apartmentStatuses[item.status]?.color}>{apartmentStatuses[item.status]?.label}</Badge></Td>
                    <Td>{item.roomCount}</Td><Td>{item.activeResidentCount}</Td>
                    <Td>
                      <Flex gap={2}>
                        <Button size="xs" variant="outline" onClick={() => setDetailId(item.id)}>Chi tiết</Button>
                        <Button size="xs" variant="outline" onClick={() => setEditing(item)}>Sửa</Button>
                        <Button size="xs" variant="outline" colorScheme="red" onClick={() => remove(item)}>Xóa</Button>
                      </Flex>
                    </Td>
                  </Tr>
                ))}
                {!listing.items.length && <Tr><Td colSpan={9} textAlign="center" py={6}>Chưa có căn hộ phù hợp.</Td></Tr>}
              </Tbody>
            </Table>
          </TableContainer>
          <Pager listing={listing} unit="căn hộ" onPage={(page) => setQuery({ ...query, page })} />
        </>
      )}

      {editing && (
        <ApartmentFormDialog initial={editing.id ? editing : null} onClose={() => setEditing(null)}
          onSaved={(msg) => { setEditing(null); refresh(); toast({ title: msg, status: 'success', isClosable: true }); }} />
      )}
      {detailId && <ApartmentDetailDialog id={detailId} onClose={() => setDetailId(null)} onChanged={refresh} />}
    </Box>
  );
}
