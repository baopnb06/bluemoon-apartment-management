import {
  Alert, AlertIcon, Badge, Box, Button, Flex, FormControl, FormHelperText, FormLabel, Heading, Input,
  Modal, ModalBody, ModalCloseButton, ModalContent, ModalFooter, ModalHeader, ModalOverlay,
  Select, SimpleGrid, Spinner, Table, TableContainer, Tbody, Td, Textarea, Th, Thead, Tr, useToast,
} from '@/bluemoon/ui';
import { useEffect, useState } from 'react';
import api from '@/bluemoon/api';
import SearchableSelect, { residentOptions } from '@/bluemoon/components/fields/SearchableSelect';
import { validInterval } from '@/bluemoon/utils/businessInput';
import Pager from '@/bluemoon/views/admin/residents/Pager';
import usePagedList from '@/bluemoon/views/admin/residents/usePagedList';
import { businessToday, errorMessage, eventTypes, formatDate, formatDateTime } from '@/bluemoon/views/admin/residents/residentDisplay';

const endpoint = '/admin/residence-events';
const periodTypes = ['TEMPORARY_STAY', 'TEMPORARY_ABSENCE'];

function RecordEventDialog({ onClose, onSaved }) {
  const [search, setSearch] = useState('');
  const [residents, setResidents] = useState([]);
  const [selectedResident, setSelectedResident] = useState(null);
  const [loadingResidents, setLoadingResidents] = useState(true);
  const [searchError, setSearchError] = useState('');
  const [loadingMemberships, setLoadingMemberships] = useState(false);
  const [residentId, setResidentId] = useState('');
  const [memberships, setMemberships] = useState([]);
  const [form, setForm] = useState({
    membershipId: '', eventType: 'TEMPORARY_ABSENCE', effectiveFrom: businessToday(), effectiveTo: '',
    reason: '', destination: '', note: '', newRelationshipToHead: '',
  });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    const controller = new AbortController();
    setLoadingResidents(true);
    setSearchError('');
    const timer = setTimeout(() => {
      api.get('/admin/residents', { params: { query: search.trim() || undefined, size: 50 }, signal: controller.signal })
        .then(({ data }) => setResidents(data.items))
        .catch((err) => { if (!controller.signal.aborted) setSearchError(errorMessage(err)); })
        .finally(() => { if (!controller.signal.aborted) setLoadingResidents(false); });
    }, 300);
    return () => { clearTimeout(timer); controller.abort(); };
  }, [search]);

  useEffect(() => {
    if (!residentId) return;
    const controller = new AbortController();
    api.get(`/admin/residents/${residentId}`, { signal: controller.signal })
      .then(({ data }) => {
        if (controller.signal.aborted) return;
        setMemberships(data.activeMemberships);
        if (data.activeMemberships.length === 1) {
          setForm((f) => ({ ...f, membershipId: String(data.activeMemberships[0].membershipId) }));
        }
      })
      .catch((err) => { if (!controller.signal.aborted) setError(errorMessage(err)); })
      .finally(() => { if (!controller.signal.aborted) setLoadingMemberships(false); });
    return () => controller.abort();
  }, [residentId]);

  const change = (e) => setForm({ ...form, [e.target.name]: e.target.value });

  async function submit(event) {
    event.preventDefault();
    if (saving || loadingMemberships || !form.membershipId) return;
    if (!validInterval(form.effectiveFrom, form.effectiveTo)) {
      setError('Ngày kết thúc phải sau ngày bắt đầu.');
      return;
    }
    setSaving(true);
    setError('');
    try {
      await api.post(endpoint, {
        membershipId: form.membershipId,
        eventType: form.eventType,
        effectiveFrom: form.effectiveFrom,
        effectiveTo: form.effectiveTo || null,
        reason: form.reason.trim() || null,
        destination: form.destination.trim() || null,
        note: form.note.trim() || null,
        newRelationshipToHead: form.newRelationshipToHead.trim() || null,
      });
      onSaved('Đã ghi nhận biến động cư trú.');
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSaving(false);
    }
  }

  const needsEnd = periodTypes.includes(form.eventType);

  return (
    <Modal isOpen onClose={onClose} size="2xl" scrollBehavior="inside" closeOnOverlayClick={!saving}>
      <ModalOverlay />
      <ModalContent>
        <ModalHeader>Ghi nhận biến động cư trú</ModalHeader>
        <ModalCloseButton isDisabled={saving} />
        <form onSubmit={submit}>
          <ModalBody>
            {error && <Alert status="error" mb={3}><AlertIcon />{error}</Alert>}
            <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={4}>
              <SearchableSelect label="Cư dân" value={residentId} isRequired onSearch={setSearch}
                loading={loadingResidents} error={searchError} placeholder="Nhập tên, email, SĐT"
                options={residentOptions(selectedResident
                  ? [selectedResident, ...residents.filter((item) => item.id !== selectedResident.id)] : residents)}
                onChange={(id) => {
                  setSelectedResident(residents.find((item) => String(item.id) === id) ?? null);
                  setResidentId(id);
                  setMemberships([]);
                  setLoadingMemberships(Boolean(id));
                  setForm((current) => ({ ...current, membershipId: '' }));
                  setError('');
                }} />
              <FormControl isRequired><FormLabel>Tư cách thành viên (hộ)</FormLabel>
                <Select name="membershipId" placeholder={loadingMemberships ? 'Đang tải…' : 'Chọn hộ'}
                  isDisabled={loadingMemberships} value={form.membershipId} onChange={change}>
                  {memberships.map((m) => (
                    <option key={m.membershipId} value={m.membershipId}>
                      {m.apartmentNumber} — {m.householdCode} · {m.relationshipToHead}
                    </option>
                  ))}
                </Select>
                {residentId && !loadingMemberships && !memberships.length && !error &&
                  <FormHelperText color="orange.500">Cư dân chưa thuộc hộ nào đang hiệu lực.</FormHelperText>}
              </FormControl>
              <FormControl isRequired><FormLabel>Loại biến động</FormLabel>
                <Select name="eventType" value={form.eventType} onChange={change}>
                  {Object.entries(eventTypes).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
                </Select></FormControl>
              <FormControl isRequired><FormLabel>Hiệu lực từ</FormLabel>
                <Input type="date" name="effectiveFrom" value={form.effectiveFrom} onChange={change} /></FormControl>
              <FormControl isRequired={needsEnd}><FormLabel>Đến trước ngày</FormLabel>
                <Input type="date" name="effectiveTo" value={form.effectiveTo} onChange={change} />
                {needsEnd && <FormHelperText>Bắt buộc với tạm trú / tạm vắng.</FormHelperText>}</FormControl>
              {form.eventType === 'RELATIONSHIP_CHANGE' && (
                <FormControl isRequired><FormLabel>Quan hệ mới với chủ hộ</FormLabel>
                  <Input name="newRelationshipToHead" value={form.newRelationshipToHead} onChange={change} maxLength={80} /></FormControl>
              )}
              <FormControl><FormLabel>Lý do</FormLabel>
                <Input name="reason" value={form.reason} onChange={change} /></FormControl>
              <FormControl><FormLabel>Nơi đến / nơi đi</FormLabel>
                <Input name="destination" value={form.destination} onChange={change} maxLength={255} /></FormControl>
            </SimpleGrid>
            <FormControl mt={4}><FormLabel>Ghi chú</FormLabel>
              <Textarea name="note" value={form.note} onChange={change} maxLength={500} /></FormControl>
          </ModalBody>
          <ModalFooter gap={2}>
            <Button variant="ghost" onClick={onClose} isDisabled={saving}>Hủy</Button>
            <Button type="submit" colorScheme="blue" isLoading={saving} isDisabled={!form.membershipId}>Ghi nhận</Button>
          </ModalFooter>
        </form>
      </ModalContent>
    </Modal>
  );
}

export default function ResidenceEventsPanel() {
  const emptyFilters = { query: '', eventType: '', fromDate: '', toDate: '' };
  const [filters, setFilters] = useState(emptyFilters);
  const [query, setQuery] = useState({ page: 0 });
  const [revision, setRevision] = useState(0);
  const [creating, setCreating] = useState(false);
  const { listing, loading, error } = usePagedList(endpoint, query, revision);
  const toast = useToast();
  const refresh = () => setRevision((c) => c + 1);

  return (
    <Box>
      <Flex justify="space-between" align="center" gap={4} wrap="wrap" mb={5}>
        <Heading as="h2" size="md">Biến động cư trú &amp; tạm trú / tạm vắng</Heading>
        <Button variant="brand" onClick={() => setCreating(true)}>Ghi nhận biến động</Button>
      </Flex>
      <Box as="form" mb={5} onSubmit={(e) => { e.preventDefault(); setQuery({ ...filters, page: 0 }); }}>
        <SimpleGrid columns={{ base: 1, sm: 2, lg: 4 }} spacing={3}>
          <FormControl><FormLabel>Tìm kiếm</FormLabel>
            <Input placeholder="Tên cư dân, mã hộ" value={filters.query}
              onChange={(e) => setFilters({ ...filters, query: e.target.value })} /></FormControl>
          <FormControl><FormLabel>Loại biến động</FormLabel>
            <Select placeholder="Tất cả" value={filters.eventType} onChange={(e) => setFilters({ ...filters, eventType: e.target.value })}>
              {Object.entries(eventTypes).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
            </Select></FormControl>
          <FormControl><FormLabel>Từ ngày</FormLabel>
            <Input type="date" value={filters.fromDate} onChange={(e) => setFilters({ ...filters, fromDate: e.target.value })} /></FormControl>
          <FormControl><FormLabel>Đến ngày</FormLabel>
            <Input type="date" value={filters.toDate} onChange={(e) => setFilters({ ...filters, toDate: e.target.value })} /></FormControl>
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
              <Thead><Tr><Th>Cư dân</Th><Th>Mã hộ</Th><Th>Loại</Th><Th>Từ ngày</Th><Th>Đến trước</Th>
                <Th>Lý do / Nơi đến</Th><Th>Ghi chú</Th><Th>Ghi nhận lúc</Th></Tr></Thead>
              <Tbody>
                {listing.items.map((item) => (
                  <Tr key={item.id}>
                    <Td fontWeight="semibold">{item.residentName}</Td>
                    <Td>{item.householdCode}</Td>
                    <Td><Badge>{eventTypes[item.eventType] || item.eventType}</Badge></Td>
                    <Td>{formatDate(item.effectiveFrom)}</Td><Td>{formatDate(item.effectiveTo)}</Td>
                    <Td whiteSpace="normal">{[item.reason, item.destination].filter(Boolean).join(' · ') || '—'}</Td>
                    <Td whiteSpace="normal">{item.note || '—'}</Td>
                    <Td>{formatDateTime(item.recordedAt)}</Td>
                  </Tr>
                ))}
                {!listing.items.length && <Tr><Td colSpan={8} textAlign="center" py={6}>Chưa có biến động phù hợp.</Td></Tr>}
              </Tbody>
            </Table>
          </TableContainer>
          <Pager listing={listing} unit="biến động" onPage={(page) => setQuery({ ...query, page })} />
        </>
      )}
      {creating && (
        <RecordEventDialog onClose={() => setCreating(false)}
          onSaved={(msg) => { setCreating(false); refresh(); toast({ title: msg, status: 'success', isClosable: true }); }} />
      )}
    </Box>
  );
}
