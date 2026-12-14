import { useSearchParams } from '@/bluemoon/navigation';
import {
  Alert, AlertDialog, AlertDialogBody, AlertDialogContent, AlertDialogFooter, AlertDialogHeader, AlertDialogOverlay,
  AlertIcon, Badge, Box, Button, Checkbox, Divider, Flex, FormControl, FormErrorMessage, FormLabel, Heading, Input,
  Modal, ModalBody, ModalCloseButton, ModalContent, ModalFooter, ModalHeader, ModalOverlay,
  Select, SimpleGrid, Spinner, Stack, Table, TableContainer, Tbody, Td, Text, Th, Thead, Tr, useToast,
} from '@/bluemoon/ui';
import { useCallback, useEffect, useRef, useState } from 'react';
import api from '@/bluemoon/api';
import Pager from '@/bluemoon/views/admin/residents/Pager';
import usePagedList from '@/bluemoon/views/admin/residents/usePagedList';
import { apartmentStatuses, apartmentTypes, errorMessage } from '@/bluemoon/views/admin/residents/residentDisplay';
import { apartmentFloorError, codes, validArea, validCount } from '@/bluemoon/utils/businessInput';
import { BulkEntryDialog } from '@/bluemoon/components/bulk/BulkDialog';

const endpoint = '/admin/apartments';
const emptyFilters = { query: '', status: '', floor: '', type: '', minArea: '', maxArea: '' };
const emptyApartment = { apartmentNumber: '', roomNumber: '', floor: '', area: '', status: 'VACANT', type: 'STANDARD' };
const emptyRoom = { roomCode: '', kind: '', areaM2: '' };
const roomKinds = { BEDROOM: 'Phòng ngủ', LIVING_ROOM: 'Phòng khách', KITCHEN: 'Bếp', BATHROOM: 'Phòng tắm', OTHER: 'Khác' };
const relationships = { SPOUSE: 'Vợ/chồng', CHILD: 'Con', PARENT: 'Cha/mẹ', SIBLING: 'Anh/chị/em', OTHER: 'Khác' };
const areaText = (value) => value == null ? 'Chưa khai báo' : `${Number(value).toLocaleString('vi-VN')} m²`;
const apartmentFields = [
  { key: 'apartmentNumber', label: 'Mã căn hộ' },
  { key: 'floor', label: 'Tầng', inputMode: 'numeric', common: true, validate: apartmentFloorError },
  { key: 'type', label: 'Loại căn hộ', options: apartmentTypes, common: true },
  { key: 'area', label: 'Diện tích (m²)', inputMode: 'decimal' },
  { key: 'roomNumber', label: 'Số phòng', inputMode: 'numeric' },
  { key: 'status', label: 'Trạng thái', options: Object.fromEntries(Object.entries(apartmentStatuses).map(([k, v]) => [k, v.label])), common: true },
];
const bulkRoomFields = [
  { key: 'roomCode', label: 'Mã phòng' },
  { key: 'kind', label: 'Loại phòng', common: true },
  { key: 'areaM2', label: 'Diện tích (m²)', inputMode: 'decimal', common: true },
];

function ApartmentFormDialog({ initial, onClose, onSaved }) {
  const [form, setForm] = useState(initial ? {
    apartmentNumber: initial.apartmentNumber, roomNumber: initial.roomNumber || '', floor: initial.floor ?? '',
    area: initial.area ?? '', status: initial.status || '', type: initial.type || '',
  } : emptyApartment);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [fields, setFields] = useState({});

  const change = (e) => setForm({ ...form, [e.target.name]: e.target.value });

  async function submit(event) {
    event.preventDefault();
    if (saving) return;
    const validation = {};
    if (form.apartmentNumber !== initial?.apartmentNumber && !codes.apartment.test(form.apartmentNumber.trim())) {
      validation.apartmentNumber = 'Mã căn hộ chỉ gồm chữ, số và dấu gạch ngang phân cách.';
    }
    if (!validCount(form.roomNumber)) validation.roomNumber = 'Nhập số phòng nguyên không âm trong giới hạn cho phép.';
    const floorError = apartmentFloorError(form.floor);
    if (floorError) validation.floor = floorError;
    if (!validArea(form.area, 1)) validation.area = 'Nhập diện tích từ 1 đến 99.999.999,99 m², tối đa hai chữ số thập phân.';
    setFields(validation);
    if (Object.keys(validation).length) return;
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
    <Modal isOpen onClose={onClose} size="xl" closeOnOverlayClick={!saving} closeOnEsc={!saving}>
      <ModalOverlay />
      <ModalContent>
        <ModalHeader>{initial ? `Sửa căn hộ ${initial.apartmentNumber}` : 'Thêm căn hộ'}</ModalHeader>
        <ModalCloseButton isDisabled={saving} />
        <form onSubmit={submit}>
          <ModalBody>
            {error && <Alert status="error" mb={3}><AlertIcon />{error}</Alert>}
            <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={4}>
              <FormControl id="apartment-code" isRequired isInvalid={Boolean(fields.apartmentNumber)}><FormLabel>Mã căn hộ</FormLabel>
                <Input name="apartmentNumber" value={form.apartmentNumber} onChange={change} maxLength={50} /><FormErrorMessage>{fields.apartmentNumber}</FormErrorMessage></FormControl>
              <FormControl id="apartment-room-count" isRequired isInvalid={Boolean(fields.roomNumber)}><FormLabel>Số phòng khai báo</FormLabel>
                <Input inputMode="numeric" name="roomNumber" value={form.roomNumber} onChange={change} /><FormErrorMessage>{fields.roomNumber}</FormErrorMessage></FormControl>
              <FormControl id="apartment-floor" isRequired isInvalid={Boolean(fields.floor)}><FormLabel>Tầng</FormLabel>
                <Input inputMode="numeric" name="floor" value={form.floor} onChange={change} /><FormErrorMessage>{fields.floor}</FormErrorMessage></FormControl>
              <FormControl id="apartment-area" isRequired isInvalid={Boolean(fields.area)}><FormLabel>Diện tích (m²)</FormLabel>
                <Input inputMode="decimal" name="area" value={form.area} onChange={change} /><FormErrorMessage>{fields.area}</FormErrorMessage></FormControl>
              <FormControl isRequired><FormLabel>Trạng thái</FormLabel>
                <Select name="status" value={form.status} onChange={change} placeholder="Chọn trạng thái">
                  {Object.entries(apartmentStatuses).map(([k, v]) => <option key={k} value={k}>{v.label}</option>)}
                </Select></FormControl>
              <FormControl><FormLabel>Loại căn hộ</FormLabel>
                <Select name="type" value={form.type} onChange={change} placeholder="Chưa xác định">
                  {Object.entries(apartmentTypes).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
                </Select></FormControl>
            </SimpleGrid>
          </ModalBody>
          <ModalFooter gap={2}>
            <Button type="button" variant="ghost" onClick={onClose} isDisabled={saving}>Hủy</Button>
            <Button type="submit" colorScheme="blue" isLoading={saving}>Lưu</Button>
          </ModalFooter>
        </form>
      </ModalContent>
    </Modal>
  );
}

function ApartmentDetailDialog({ id, onClose, onChanged }) {
  const [bulk, setBulk] = useState(false);
  const [detail, setDetail] = useState(null);
  const [error, setError] = useState('');
  const [room, setRoom] = useState(emptyRoom);
  const [editingRoomId, setEditingRoomId] = useState(null);
  const [roomToDelete, setRoomToDelete] = useState(null);
  const [busy, setBusy] = useState(false);
  const [roomFields, setRoomFields] = useState({});
  const submitting = useRef(false);
  const toast = useToast();

  const load = useCallback(() => {
    setError('');
    api.get(`${endpoint}/${id}`).then(({ data }) => setDetail(data)).catch((err) => setError(errorMessage(err)));
  }, [id]);

  useEffect(() => { load(); }, [load]);

  async function run(action, message) {
    if (submitting.current) return false;
    submitting.current = true;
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
      submitting.current = false;
      setBusy(false);
    }
  }

  async function submitRoom(event) {
    event.preventDefault();
    const validation = {};
    if (room.roomCode !== detail.rooms.find((item) => item.id === editingRoomId)?.roomCode && !codes.room.test(room.roomCode.trim())) {
      validation.code = 'Mã phòng chỉ gồm chữ, số và dấu gạch phân cách.';
    }
    if (!room.kind.trim()) validation.kind = 'Nhập loại phòng.';
    if (room.areaM2 !== '' && !validArea(room.areaM2, 0.1)) validation.area = 'Nhập diện tích hợp lệ với tối đa hai chữ số thập phân.';
    setRoomFields(validation);
    if (Object.keys(validation).length) return;
    const body = { roomCode: room.roomCode.trim(), kind: room.kind.trim(), areaM2: room.areaM2 === '' ? null : Number(room.areaM2) };
    const ok = await run(
      () => (editingRoomId
        ? api.put(`${endpoint}/${id}/rooms/${editingRoomId}`, body)
        : api.post(`${endpoint}/${id}/rooms`, body)),
      editingRoomId ? 'Đã cập nhật phòng.' : 'Đã thêm phòng.',
    );
    if (ok) { setRoom(emptyRoom); setEditingRoomId(null); }
  }

  return (<>
    <Modal isOpen onClose={onClose} size="4xl" scrollBehavior="inside" closeOnOverlayClick={!busy} closeOnEsc={!busy}>
      <ModalOverlay />
      <ModalContent>
        <ModalHeader>Chi tiết căn hộ {detail?.apartmentNumber}</ModalHeader>
        <ModalCloseButton isDisabled={busy} />
        <ModalBody>
          {error && <Alert status="error" mb={3}><AlertIcon />{error}</Alert>}
          {!detail && !error && <Flex justify="center" py={6}><Spinner /></Flex>}
          {detail && (
            <Stack spacing={5}>
              <SimpleGrid columns={{ base: 2, md: 4 }} spacing={3}>
                <Box><Text fontSize="xs" color="gray.500">Tầng</Text><Text>{detail.floor}</Text></Box>
                <Box><Text fontSize="xs" color="gray.500">Diện tích căn hộ</Text><Text>{areaText(detail.area)}</Text></Box>
                <Box><Text fontSize="xs" color="gray.500">Loại</Text><Text>{apartmentTypes[detail.type] || '—'}</Text></Box>
                <Box><Text fontSize="xs" color="gray.500">Trạng thái</Text>
                  <Badge colorScheme={apartmentStatuses[detail.status]?.color}>{apartmentStatuses[detail.status]?.label || 'Chưa xác định'}</Badge></Box>
              </SimpleGrid>
              <Divider />
              <Box>
                <Heading size="sm" mb={2}>Phòng</Heading>
                <Text mb={2} fontSize="sm">
                  {detail.rooms.length} phòng con / {detail.roomNumber} phòng khai báo · Tổng diện tích đã biết {areaText(detail.knownRoomArea)}
                  {' · '}Còn lại theo dữ liệu đã biết {areaText(detail.remainingKnownArea)}
                  {detail.roomsWithoutArea > 0 && ` · ${detail.roomsWithoutArea} phòng chưa khai báo diện tích`}
                </Text>
                <TableContainer>
                  <Table size="sm">
                    <Thead><Tr><Th>Mã phòng</Th><Th>Loại</Th><Th>Diện tích</Th><Th>Thao tác</Th></Tr></Thead>
                    <Tbody>
                      {detail.rooms.map((r) => (
                        <Tr key={r.id}>
                          <Td>{r.roomCode}</Td><Td>{roomKinds[r.kind] || r.kind}</Td><Td>{areaText(r.areaM2)}</Td>
                          <Td>
                            <Flex gap={2}>
                              <Button size="xs" variant="outline" isDisabled={busy} onClick={() => {
                                setEditingRoomId(r.id);
                                setRoom({ roomCode: r.roomCode, kind: r.kind, areaM2: r.areaM2 ?? '' });
                              }}>Sửa</Button>
                              <Button size="xs" colorScheme="red" variant="outline" isDisabled={busy}
                                onClick={() => setRoomToDelete(r)}>Xóa</Button>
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
                    <FormControl id="apartment-room-code" isRequired isInvalid={Boolean(roomFields.code)}><FormLabel fontSize="sm">Mã phòng</FormLabel>
                      <Input size="sm" value={room.roomCode} maxLength={32} onChange={(e) => setRoom({ ...room, roomCode: e.target.value })} /><FormErrorMessage>{roomFields.code}</FormErrorMessage></FormControl>
                    <FormControl id="apartment-room-kind" isRequired isInvalid={Boolean(roomFields.kind)}><FormLabel fontSize="sm">Loại phòng</FormLabel>
                      <Input size="sm" value={room.kind} maxLength={40} placeholder="Phòng ngủ, bếp..."
                        onChange={(e) => setRoom({ ...room, kind: e.target.value })} /><FormErrorMessage>{roomFields.kind}</FormErrorMessage></FormControl>
                    <FormControl id="apartment-room-area" isInvalid={Boolean(roomFields.area)}><FormLabel fontSize="sm">Diện tích (m²)</FormLabel>
                      <Input size="sm" inputMode="decimal" value={room.areaM2}
                        onChange={(e) => setRoom({ ...room, areaM2: e.target.value })} /><FormErrorMessage>{roomFields.area}</FormErrorMessage></FormControl>
                    <Flex gap={2}>
                      <Button size="sm" type="submit" colorScheme="blue" isLoading={busy}>{editingRoomId ? 'Lưu phòng' : 'Thêm phòng'}</Button>
                      {!editingRoomId && <Button type="button" size="sm" variant="outline" onClick={() => setBulk(true)}>Thêm nhiều phòng</Button>}
                      {editingRoomId && <Button type="button" size="sm" variant="ghost" isDisabled={busy}
                        onClick={() => { setEditingRoomId(null); setRoom(emptyRoom); }}>Hủy</Button>}
                    </Flex>
                  </SimpleGrid>
                </Box>
              </Box>
              <Divider />
              <Box>
                <Heading size="sm" mb={2}>Hộ đang cư trú ({detail.activeHouseholds.length})</Heading>
                {detail.activeHouseholds.length
                  ? <Flex gap={2} wrap="wrap">{detail.activeHouseholds.map(h => <Badge key={h.id}>{h.code}</Badge>)}</Flex>
                  : <Text fontSize="sm">Chưa có hộ đang cư trú.</Text>}
              </Box>
              <Box>
                <Heading size="sm" mb={2}>Cư dân đang ở ({detail.activeResidents.length})</Heading>
                {detail.hasLegacyResidenceLinks && !detail.activeResidents.length && (
                  <Alert status="info" mb={3}><AlertIcon />
                    Căn hộ có liên kết cư dân trong dữ liệu cũ. Đối chiếu hồ sơ tại Quản lý hộ gia đình để xác nhận tình trạng cư trú.
                  </Alert>
                )}
                <TableContainer>
                  <Table size="sm">
                    <Thead><Tr><Th>Họ tên</Th><Th>Mã hộ</Th><Th>Quan hệ với chủ hộ</Th></Tr></Thead>
                    <Tbody>
                      {detail.activeResidents.map((r) => (
                        <Tr key={`${r.householdId}-${r.residentId}`}>
                          <Td>{r.fullName} {r.head && <Badge ml={1} colorScheme="green">Chủ hộ</Badge>}</Td>
                          <Td>{r.householdCode}</Td><Td>{r.head ? 'Chủ hộ' : relationships[r.relationshipToHead] || r.relationshipToHead}</Td>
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
        <ModalFooter><Button onClick={onClose} isDisabled={busy}>Đóng</Button></ModalFooter>
      </ModalContent>
      {roomToDelete && <ConfirmDelete title="Xóa phòng"
        description={`Xóa phòng ${roomToDelete.roomCode} khỏi căn hộ ${detail.apartmentNumber}?`}
        busy={busy} onClose={() => setRoomToDelete(null)}
        onConfirm={async () => {
          const target = roomToDelete.id;
          const ok = await run(() => api.delete(`${endpoint}/${id}/rooms/${target}`), 'Đã xóa phòng.');
          setRoomToDelete(null);
          if (ok && editingRoomId === target) {
            setEditingRoomId(null);
            setRoom(emptyRoom);
          }
        }} />}
    </Modal>
    {bulk && detail && <BulkEntryDialog title="Thêm nhiều phòng" endpoint={`/admin/bulk/apartments/${id}/rooms`}
      fields={bulkRoomFields} initial={emptyRoom} generator="roomCode"
      summary={<Text>Căn {detail.apartmentNumber} · {areaText(detail.area)} · Khai báo {detail.roomNumber} phòng ·
        Còn thêm {Math.max(0, Number(detail.roomNumber) - detail.rooms.length)} phòng ·
        Diện tích còn lại đã biết {areaText(detail.remainingKnownArea)}
        {detail.roomsWithoutArea > 0 && ` · ${detail.roomsWithoutArea} phòng chưa khai báo diện tích`}
      </Text>}
      onClose={() => setBulk(false)} onSaved={() => { setBulk(false); load(); onChanged(); }} />}
  </>);
}

function ConfirmDelete({ title, description, busy, onConfirm, onClose, error }) {
  const cancelRef = useRef(null);
  return <AlertDialog isOpen leastDestructiveRef={cancelRef} onClose={onClose}
    closeOnEsc={!busy} closeOnOverlayClick={!busy}>
    <AlertDialogOverlay>
      <AlertDialogContent>
        <AlertDialogHeader>{title}</AlertDialogHeader>
        <AlertDialogBody>
          <Text>{description}</Text>
          {error && <Alert status="error" mt={3}><AlertIcon />{error}</Alert>}
        </AlertDialogBody>
        <AlertDialogFooter gap={2}>
          <Button ref={cancelRef} onClick={onClose} isDisabled={busy}>Hủy</Button>
          <Button colorScheme="red" isLoading={busy} onClick={onConfirm}>Xác nhận xóa</Button>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialogOverlay>
  </AlertDialog>;
}

export default function ApartmentRoomsPanel() {
  const [bulk, setBulk] = useState(false);
  const [filters, setFilters] = useState(emptyFilters);
  const [query, setQuery] = useState({ page: 0 });
  const [revision, setRevision] = useState(0);
  const [params] = useSearchParams();
  const [editing, setEditing] = useState(() => params.get('action') === 'create' ? {} : null);
  const [detailId, setDetailId] = useState(null);
  const [selected, setSelected] = useState([]);
  const [batchStatus, setBatchStatus] = useState(null);
  const [deleteTarget, setDeleteTarget] = useState(null);
  const [mutationError, setMutationError] = useState('');
  const [busy, setBusy] = useState(false);
  const submitting = useRef(false);
  const { listing, loading, error } = usePagedList(endpoint, query, revision);
  const toast = useToast();
  const refresh = () => setRevision((c) => c + 1);

  async function mutate(action, success) {
    if (submitting.current) return;
    submitting.current = true;
    setBusy(true);
    setMutationError('');
    try {
      const response = await action();
      toast({ title: success(response), status: 'success', isClosable: true });
      setDeleteTarget(null);
      setBatchStatus(null);
      setSelected([]);
      refresh();
    } catch (err) {
      setMutationError(errorMessage(err));
    } finally {
      submitting.current = false;
      setBusy(false);
    }
  }
  function changeQuery(next) {
    setSelected([]);
    setQuery(next);
  }

  return (
    <Box>
      <Flex justify="space-between" align="center" gap={4} wrap="wrap" mb={5}>
        <Heading as="h2" size="md">Quản lý căn hộ</Heading>
        <Flex gap={2} wrap="wrap">
          <Button variant="outline" onClick={() => setBulk(true)}>Thêm nhiều căn hộ</Button>
          <Button variant="brand" onClick={() => setEditing({})}>Thêm căn hộ</Button>
        </Flex>
      </Flex>
      <Box as="form" mb={5} onSubmit={(e) => { e.preventDefault(); changeQuery({ ...filters, page: 0 }); }}>
        <SimpleGrid columns={{ base: 1, sm: 3 }} spacing={3}>
          <FormControl id="apartment-search"><FormLabel>Tìm kiếm</FormLabel>
            <Input placeholder="Mã căn hộ, số phòng" value={filters.query}
              onChange={(e) => setFilters({ ...filters, query: e.target.value })} /></FormControl>
          <FormControl id="apartment-filter-status"><FormLabel>Trạng thái</FormLabel>
            <Select placeholder="Tất cả" value={filters.status} onChange={(e) => setFilters({ ...filters, status: e.target.value })}>
              {Object.entries(apartmentStatuses).map(([k, v]) => <option key={k} value={k}>{v.label}</option>)}
            </Select></FormControl>
          <FormControl id="apartment-filter-floor"><FormLabel>Tầng</FormLabel>
            <Input type="number" min={1} value={filters.floor} onChange={(e) => setFilters({ ...filters, floor: e.target.value })} /></FormControl>
          <FormControl id="apartment-filter-type"><FormLabel>Loại căn hộ</FormLabel>
            <Select placeholder="Tất cả" value={filters.type} onChange={(e) => setFilters({ ...filters, type: e.target.value })}>
              {Object.entries(apartmentTypes).map(([k, value]) => <option key={k} value={k}>{value}</option>)}
            </Select></FormControl>
          <FormControl id="apartment-filter-min-area"><FormLabel>Diện tích từ (m²)</FormLabel>
            <Input type="number" min={0} step="any" value={filters.minArea} onChange={(e) => setFilters({ ...filters, minArea: e.target.value })} />
          </FormControl>
          <FormControl id="apartment-filter-max-area"><FormLabel>Diện tích đến (m²)</FormLabel>
            <Input type="number" min={0} step="any" value={filters.maxArea} onChange={(e) => setFilters({ ...filters, maxArea: e.target.value })} />
          </FormControl>
        </SimpleGrid>
        <Flex mt={3} gap={2}>
          <Button type="submit" colorScheme="blue">Áp dụng bộ lọc</Button>
          <Button type="button" variant="ghost" onClick={() => { setFilters(emptyFilters); changeQuery({ page: 0 }); }}>Đặt lại</Button>
        </Flex>
      </Box>

      {loading && <Flex justify="center" py={8}><Spinner /></Flex>}
      {!loading && error && <Alert status="error"><AlertIcon />{error}
        <Button size="sm" ml="auto" onClick={refresh}>Thử lại</Button></Alert>}
      {!loading && !error && listing && (
        <>
          <Flex justify="space-between" align="center" wrap="wrap" gap={2} mb={3}>
            <Text fontSize="sm" aria-live="polite">Theo bộ lọc · Trống {listing.statusTotals.vacant} · Đang ở {listing.statusTotals.occupied} · Cho thuê {listing.statusTotals.rent}</Text>
            <Flex gap={2} wrap="wrap"><Button size="sm" variant="outline" isDisabled={!selected.length} onClick={() => {
              setMutationError('');
              setBatchStatus('');
            }}>Đổi trạng thái ({selected.length})</Button>
            <Button size="sm" variant="outline" colorScheme="red" isDisabled={!selected.length} onClick={() => {
              setMutationError('');
              setDeleteTarget(listing.items.filter((item) => selected.includes(item.id)));
            }}>Xóa ({selected.length})</Button></Flex>
          </Flex>
          <TableContainer>
            <Table size="sm">
              <Thead><Tr><Th><Checkbox aria-label="Chọn tất cả căn hộ trên trang"
                isDisabled={!listing.items.length}
                isChecked={listing.items.length > 0 && selected.length === listing.items.length}
                isIndeterminate={selected.length > 0 && selected.length < listing.items.length}
                onChange={(e) => setSelected(e.target.checked ? listing.items.map(item => item.id) : [])} /></Th>
                <Th>Mã căn hộ</Th><Th>Số phòng</Th><Th>Tầng</Th><Th>Diện tích</Th><Th>Loại</Th>
                <Th>Trạng thái</Th><Th>Số phòng con</Th><Th>Cư dân</Th><Th>Thao tác</Th></Tr></Thead>
              <Tbody>
                {listing.items.map((item) => (
                  <Tr key={item.id}>
                    <Td><Checkbox aria-label={`Chọn căn hộ ${item.apartmentNumber}`} isChecked={selected.includes(item.id)}
                      onChange={(e) => setSelected(ids => e.target.checked ? [...ids, item.id] : ids.filter(id => id !== item.id))} /></Td>
                    <Td fontWeight="semibold">{item.apartmentNumber}</Td>
                    <Td>{item.roomNumber}</Td><Td>{item.floor ?? '—'}</Td><Td>{areaText(item.area)}</Td>
                    <Td>{apartmentTypes[item.type] || 'Chưa xác định'}</Td>
                    <Td><Badge colorScheme={apartmentStatuses[item.status]?.color}>{apartmentStatuses[item.status]?.label || 'Chưa xác định'}</Badge></Td>
                    <Td>{item.roomCount}</Td><Td>{item.activeResidentCount}</Td>
                    <Td>
                      <Flex gap={2}>
                        <Button size="xs" variant="outline" onClick={() => setDetailId(item.id)}>Chi tiết</Button>
                        <Button size="xs" variant="outline" onClick={() => setEditing(item)}>Sửa</Button>
                        <Button size="xs" variant="outline" colorScheme="red" onClick={() => {
                          setMutationError('');
                          setDeleteTarget(item);
                        }}>Xóa</Button>
                      </Flex>
                    </Td>
                  </Tr>
                ))}
                {!listing.items.length && <Tr><Td colSpan={10} textAlign="center" py={6}>Chưa có căn hộ phù hợp.</Td></Tr>}
              </Tbody>
            </Table>
          </TableContainer>
          <Pager listing={listing} unit="căn hộ" onPage={(page) => changeQuery({ ...query, page })} />
        </>
      )}

      {editing && (
        <ApartmentFormDialog initial={editing.id ? editing : null} onClose={() => setEditing(null)}
          onSaved={(msg) => { setEditing(null); refresh(); toast({ title: msg, status: 'success', isClosable: true }); }} />
      )}
      {detailId && <ApartmentDetailDialog id={detailId} onClose={() => setDetailId(null)} onChanged={refresh} />}
      {bulk && <BulkEntryDialog title="Thêm nhiều căn hộ" endpoint="/admin/bulk/apartments"
        fields={apartmentFields} initial={emptyApartment} generator="apartmentNumber"
        onClose={() => setBulk(false)} onSaved={() => { setBulk(false); refresh(); }} />}
      {deleteTarget && <ConfirmDelete title="Xóa căn hộ" description={Array.isArray(deleteTarget)
        ? `Xóa ${deleteTarget.length} căn hộ · ${deleteTarget.map((item) => item.apartmentNumber).join(', ')}?`
        : `Xóa căn hộ ${deleteTarget.apartmentNumber}?`}
        busy={busy} error={mutationError} onClose={() => { if (!busy) setDeleteTarget(null); }}
        onConfirm={() => Array.isArray(deleteTarget)
          ? mutate(() => api.post(`${endpoint}/batch-delete`, { ids: deleteTarget.map((item) => item.id) }),
            ({ data }) => `Đã xóa ${data.deletedCount} căn hộ.`)
          : mutate(() => api.delete(`${endpoint}/${deleteTarget.id}`), () => 'Đã xóa căn hộ.')} />}
      {batchStatus !== null && <Modal isOpen onClose={() => { if (!busy) setBatchStatus(null); }}
        closeOnEsc={!busy} closeOnOverlayClick={!busy}>
        <ModalOverlay />
        <ModalContent as="form" onSubmit={e => {
          e.preventDefault();
          if (batchStatus) mutate(() => api.post(`${endpoint}/batch-update-status`, { ids: selected, status: batchStatus }),
            ({ data }) => `Đã cập nhật trạng thái cho ${data.updatedCount} căn hộ.`);
        }}>
          <ModalHeader>Đổi trạng thái {selected.length} căn hộ</ModalHeader>
          <ModalBody>
            {mutationError && <Alert status="error" mb={3}><AlertIcon />{mutationError}</Alert>}
            <FormControl id="apartment-batch-status" isRequired>
              <FormLabel>Trạng thái mới</FormLabel>
              <Select value={batchStatus} placeholder="Chọn trạng thái" onChange={e => setBatchStatus(e.target.value)}>
                {Object.entries(apartmentStatuses).map(([key, value]) => <option key={key} value={key}>{value.label}</option>)}
              </Select>
            </FormControl>
          </ModalBody>
          <ModalFooter gap={2}>
            <Button type="button" onClick={() => setBatchStatus(null)} isDisabled={busy}>Hủy</Button>
            <Button type="submit" colorScheme="blue" isLoading={busy} isDisabled={!batchStatus}>Lưu trạng thái</Button>
          </ModalFooter>
        </ModalContent>
      </Modal>}
    </Box>
  );
}
