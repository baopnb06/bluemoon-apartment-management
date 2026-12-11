import {
  Alert, AlertIcon, Badge, Box, Button, Flex, FormControl, FormLabel, Heading, Input,
  Modal, ModalBody, ModalCloseButton, ModalContent, ModalFooter, ModalHeader, ModalOverlay,
  Select, SimpleGrid, Spinner, Table, TableContainer, Tbody, Td, Text, Th, Thead, Tr, useToast,
} from '@chakra-ui/react';
import { useEffect, useState } from 'react';
import api from 'services/apiConfig';
import Pager from './Pager';
import usePagedList from './usePagedList';
import { errorMessage, formatDate, residentStatuses } from './residentDisplay';

const endpoint = '/admin/residents';
const emptyForm = { fullName: '', email: '', phone: '', birthDate: '', birthYear: '', gender: '', status: 'THUONGTRU' };

function ResidentFormDialog({ residentId, onClose, onSaved }) {
  const [form, setForm] = useState(emptyForm);
  const [detail, setDetail] = useState(null);
  const [loading, setLoading] = useState(Boolean(residentId));
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!residentId) return;
    api.get(`${endpoint}/${residentId}`)
      .then(({ data }) => {
        setDetail(data);
        setForm({
          fullName: data.fullName || '', email: data.email || '', phone: data.phone || '',
          birthDate: data.birthDate || '', birthYear: data.birthYear ?? '', gender: data.gender || '',
          status: data.status || 'THUONGTRU',
        });
      })
      .catch((err) => setError(errorMessage(err)))
      .finally(() => setLoading(false));
  }, [residentId]);

  const change = (e) => setForm({ ...form, [e.target.name]: e.target.value });

  async function submit(event) {
    event.preventDefault();
    setSaving(true);
    setError('');
    const body = {
      fullName: form.fullName.trim(),
      email: form.email.trim() || null,
      phone: form.phone.trim() || null,
      birthDate: form.birthDate || null,
      birthYear: form.birthDate ? Number(form.birthDate.slice(0, 4)) : (form.birthYear === '' ? null : Number(form.birthYear)),
      gender: form.gender || null,
      status: form.status || null,
    };
    try {
      if (residentId) await api.put(`${endpoint}/${residentId}`, body);
      else await api.post(endpoint, body);
      onSaved(residentId ? 'Đã cập nhật hồ sơ nhân khẩu.' : 'Đã thêm hồ sơ nhân khẩu.');
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSaving(false);
    }
  }

  return (
    <Modal isOpen onClose={onClose} size="2xl" scrollBehavior="inside" closeOnOverlayClick={!saving}>
      <ModalOverlay />
      <ModalContent>
        <ModalHeader>{residentId ? 'Hồ sơ nhân khẩu' : 'Thêm nhân khẩu'}</ModalHeader>
        <ModalCloseButton isDisabled={saving} />
        <form onSubmit={submit}>
          <ModalBody>
            {error && <Alert status="error" mb={3}><AlertIcon />{error}</Alert>}
            {loading ? <Flex justify="center" py={6}><Spinner /></Flex> : (
              <>
                <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={4}>
                  <FormControl isRequired><FormLabel>Họ tên</FormLabel>
                    <Input name="fullName" value={form.fullName} onChange={change} maxLength={120} /></FormControl>
                  <FormControl><FormLabel>Email</FormLabel>
                    <Input type="email" name="email" value={form.email} onChange={change} maxLength={120} /></FormControl>
                  <FormControl><FormLabel>Số điện thoại</FormLabel>
                    <Input name="phone" value={form.phone} onChange={change} maxLength={30} /></FormControl>
                  <FormControl><FormLabel>Giới tính</FormLabel>
                    <Select name="gender" placeholder="—" value={form.gender} onChange={change}>
                      <option value="Nam">Nam</option><option value="Nữ">Nữ</option><option value="Khác">Khác</option>
                    </Select></FormControl>
                  <FormControl><FormLabel>Ngày sinh</FormLabel>
                    <Input type="date" name="birthDate" value={form.birthDate} onChange={change} /></FormControl>
                  <FormControl><FormLabel>Năm sinh (nếu không rõ ngày)</FormLabel>
                    <Input type="number" min={1900} max={2100} name="birthYear" value={form.birthYear}
                      onChange={change} isDisabled={Boolean(form.birthDate)} /></FormControl>
                  <FormControl><FormLabel>Tình trạng cư trú</FormLabel>
                    <Select name="status" value={form.status} onChange={change}>
                      {Object.entries(residentStatuses).map(([k, v]) => <option key={k} value={k}>{v.label}</option>)}
                    </Select></FormControl>
                </SimpleGrid>
                {detail && (
                  <Box mt={5}>
                    <Heading size="sm" mb={2}>Hộ / căn hộ đang cư trú</Heading>
                    <TableContainer>
                      <Table size="sm">
                        <Thead><Tr><Th>Mã hộ</Th><Th>Căn hộ</Th><Th>Quan hệ</Th><Th>Từ ngày</Th></Tr></Thead>
                        <Tbody>
                          {detail.activeMemberships.map((m) => (
                            <Tr key={m.membershipId}>
                              <Td>{m.householdCode} {m.head && <Badge colorScheme="green" ml={1}>Chủ hộ</Badge>}</Td>
                              <Td>{m.apartmentNumber}</Td><Td>{m.relationshipToHead}</Td><Td>{formatDate(m.startDate)}</Td>
                            </Tr>
                          ))}
                          {!detail.activeMemberships.length && <Tr><Td colSpan={4} textAlign="center">Chưa thuộc hộ nào.</Td></Tr>}
                        </Tbody>
                      </Table>
                    </TableContainer>
                  </Box>
                )}
              </>
            )}
          </ModalBody>
          <ModalFooter gap={2}>
            <Button variant="ghost" onClick={onClose} isDisabled={saving}>Hủy</Button>
            <Button type="submit" colorScheme="blue" isLoading={saving} isDisabled={loading}>Lưu</Button>
          </ModalFooter>
        </form>
      </ModalContent>
    </Modal>
  );
}

export default function ResidentProfilesPanel() {
  const emptyFilters = { query: '', status: '' };
  const [filters, setFilters] = useState(emptyFilters);
  const [query, setQuery] = useState({ page: 0 });
  const [revision, setRevision] = useState(0);
  const [editing, setEditing] = useState(null);
  const { listing, loading, error } = usePagedList(endpoint, query, revision);
  const toast = useToast();
  const refresh = () => setRevision((c) => c + 1);

  async function remove(item) {
    if (!window.confirm(`Xóa hồ sơ ${item.fullName}?`)) return;
    try {
      await api.delete(`${endpoint}/${item.id}`);
      toast({ title: 'Đã xóa hồ sơ nhân khẩu.', status: 'success', isClosable: true });
      refresh();
    } catch (err) {
      toast({ title: errorMessage(err), status: 'error', isClosable: true });
    }
  }

  return (
    <Box>
      <Flex justify="space-between" align="center" gap={4} wrap="wrap" mb={5}>
        <Heading as="h2" size="md">Hồ sơ nhân khẩu</Heading>
        <Button variant="brand" onClick={() => setEditing({})}>Thêm nhân khẩu</Button>
      </Flex>
      <Box as="form" mb={5} onSubmit={(e) => { e.preventDefault(); setQuery({ ...filters, page: 0 }); }}>
        <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={3}>
          <FormControl><FormLabel>Tìm kiếm</FormLabel>
            <Input placeholder="Họ tên, email, số điện thoại" value={filters.query}
              onChange={(e) => setFilters({ ...filters, query: e.target.value })} /></FormControl>
          <FormControl><FormLabel>Tình trạng cư trú</FormLabel>
            <Select placeholder="Tất cả" value={filters.status} onChange={(e) => setFilters({ ...filters, status: e.target.value })}>
              {Object.entries(residentStatuses).map(([k, v]) => <option key={k} value={k}>{v.label}</option>)}
            </Select></FormControl>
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
          <TableContainer overflowX="auto" w="100%">
            <Table size="sm" minW="1100px">
              <Thead><Tr><Th>Họ tên</Th><Th>Email</Th><Th>SĐT</Th><Th>Ngày/năm sinh</Th><Th>Giới tính</Th>
                <Th>Tình trạng</Th><Th>Căn hộ / Hộ</Th><Th>Thao tác</Th></Tr></Thead>
              <Tbody>
                {listing.items.map((item) => (
                  <Tr key={item.id}>
                    <Td fontWeight="semibold">{item.fullName}</Td>
                    <Td>{item.email || '—'}</Td><Td>{item.phone || '—'}</Td>
                    <Td>{item.birthDate ? formatDate(item.birthDate) : (item.birthYear || '—')}</Td>
                    <Td>{item.gender || '—'}</Td>
                    <Td>{item.status ? <Badge colorScheme={residentStatuses[item.status]?.color}>{residentStatuses[item.status]?.label}</Badge> : '—'}</Td>
                    <Td><Text fontSize="sm">{item.currentApartmentNumber ? `${item.currentApartmentNumber} · ${item.currentHouseholdCode}` : '—'}</Text></Td>
                    <Td>
                      <Flex gap={2}>
                        <Button size="xs" variant="outline" onClick={() => setEditing(item)}>Chi tiết / Sửa</Button>
                        <Button size="xs" variant="outline" colorScheme="red" onClick={() => remove(item)}>Xóa</Button>
                      </Flex>
                    </Td>
                  </Tr>
                ))}
                {!listing.items.length && <Tr><Td colSpan={8} textAlign="center" py={6}>Chưa có hồ sơ phù hợp.</Td></Tr>}
              </Tbody>
            </Table>
          </TableContainer>
          <Pager listing={listing} unit="nhân khẩu" onPage={(page) => setQuery({ ...query, page })} />
        </>
      )}
      {editing && (
        <ResidentFormDialog residentId={editing.id || null} onClose={() => setEditing(null)}
          onSaved={(msg) => { setEditing(null); refresh(); toast({ title: msg, status: 'success', isClosable: true }); }} />
      )}
    </Box>
  );
}
