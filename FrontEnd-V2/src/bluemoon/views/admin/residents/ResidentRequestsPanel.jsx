import {
  Alert, AlertIcon, Badge, Box, Button, Code, Flex, FormControl, FormLabel, Heading, Input,
  Modal, ModalBody, ModalCloseButton, ModalContent, ModalFooter, ModalHeader, ModalOverlay,
  Select, SimpleGrid, Spinner, Stack, Table, TableContainer, Tbody, Td, Text, Textarea, Th, Thead, Tr, useToast,
} from '@/bluemoon/ui';
import { useRef, useState } from 'react';
import api from '@/bluemoon/api';
import Pager from '@/bluemoon/views/admin/residents/Pager';
import usePagedList from '@/bluemoon/views/admin/residents/usePagedList';
import {
  errorMessage, formatDateTime, requestStatuses, requestTypes, updateInfoFields,
} from '@/bluemoon/views/admin/residents/residentDisplay';

const endpoint = '/admin/resident-requests';

export function ProposedChange({ value }) {
  if (!value || typeof value !== 'object' || !Object.keys(value).length) return null;
  return (
    <Box>
      <Text fontSize="sm" fontWeight="semibold" mb={1}>Thông tin đề nghị cập nhật</Text>
      <Stack spacing={1}>
        {Object.entries(value).map(([key, val]) => (
          <Text key={key} fontSize="sm">
            {updateInfoFields[key] || <Code>{key}</Code>}: <b>{String(val)}</b>
            {!updateInfoFields[key] && <Badge ml={2} colorScheme="gray">bỏ qua khi duyệt</Badge>}
          </Text>
        ))}
      </Stack>
    </Box>
  );
}

function ReviewDialog({ request, onClose, onSaved }) {
  const pending = request.status === 'PENDING';
  const allowedStatuses = [request.requestType === 'UPDATE_INFO' ? 'APPROVED' : 'RESOLVED', 'REJECTED'];
  const [status, setStatus] = useState(allowedStatuses[0]);
  const [response, setResponse] = useState(request.response || '');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const reviewing = useRef(false);

  async function submit(event) {
    event.preventDefault();
    if (!pending || reviewing.current) return;
    reviewing.current = true;
    setSaving(true);
    setError('');
    try {
      await api.put(`${endpoint}/${request.id}/review`, { status, response: response.trim() || null });
      onSaved('Đã xử lý yêu cầu.');
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      reviewing.current = false;
      setSaving(false);
    }
  }

  return (
    <Modal isOpen onClose={onClose} size="xl" scrollBehavior="inside" closeOnOverlayClick={!saving} closeOnEsc={!saving}>
      <ModalOverlay />
      <ModalContent>
        <ModalHeader>{request.requestKey} · {request.subject}</ModalHeader>
        <ModalCloseButton isDisabled={saving} />
        <form onSubmit={submit}>
          <ModalBody>
            <Stack spacing={4}>
              {error && <Alert status="error"><AlertIcon />{error}</Alert>}
              <SimpleGrid columns={2} spacing={3}>
                <Box><Text fontSize="xs" color="gray.500">Cư dân</Text><Text>{request.residentName}</Text></Box>
                <Box><Text fontSize="xs" color="gray.500">Loại</Text><Text>{requestTypes[request.requestType]}</Text></Box>
                <Box><Text fontSize="xs" color="gray.500">Gửi lúc</Text><Text>{formatDateTime(request.createdAt)}</Text></Box>
                <Box><Text fontSize="xs" color="gray.500">Trạng thái</Text>
                  <Badge colorScheme={requestStatuses[request.status]?.color}>{requestStatuses[request.status]?.label}</Badge></Box>
              </SimpleGrid>
              <Box><Text fontSize="xs" color="gray.500">Nội dung</Text><Text whiteSpace="pre-wrap">{request.content}</Text></Box>
              <ProposedChange value={request.proposedChange} />
              {pending ? (
                <>
                  <FormControl isRequired isDisabled={saving}><FormLabel>Kết quả xử lý</FormLabel>
                    <Select value={status} onChange={(e) => setStatus(e.target.value)}>
                      {allowedStatuses.map((k) => <option key={k} value={k}>{requestStatuses[k].label}</option>)}
                    </Select></FormControl>
                  <FormControl isDisabled={saving}><FormLabel>Phản hồi cho cư dân</FormLabel>
                    <Textarea value={response} onChange={(e) => setResponse(e.target.value)} /></FormControl>
                </>
              ) : (
                <Box><Text fontSize="xs" color="gray.500">Phản hồi ({formatDateTime(request.reviewedAt)})</Text>
                  <Text whiteSpace="pre-wrap">{request.response || '—'}</Text></Box>
              )}
            </Stack>
          </ModalBody>
          <ModalFooter gap={2}>
            <Button variant="ghost" onClick={onClose} isDisabled={saving}>Đóng</Button>
            {pending && <Button type="submit" colorScheme="blue" isLoading={saving}>Lưu kết quả</Button>}
          </ModalFooter>
        </form>
      </ModalContent>
    </Modal>
  );
}

export default function ResidentRequestsPanel() {
  const emptyFilters = { query: '', status: 'PENDING', requestType: '' };
  const [filters, setFilters] = useState(emptyFilters);
  const [query, setQuery] = useState({ status: 'PENDING', page: 0 });
  const [revision, setRevision] = useState(0);
  const [selected, setSelected] = useState(null);
  const { listing, loading, error } = usePagedList(endpoint, query, revision);
  const toast = useToast();
  const refresh = () => setRevision((c) => c + 1);

  return (
    <Box>
      <Heading as="h2" size="md" mb={5}>Yêu cầu &amp; phản ánh của cư dân</Heading>
      <Box as="form" mb={5} onSubmit={(e) => { e.preventDefault(); setQuery({ ...filters, page: 0 }); }}>
        <SimpleGrid columns={{ base: 1, sm: 3 }} spacing={3}>
          <FormControl><FormLabel>Tìm kiếm</FormLabel>
            <Input placeholder="Mã yêu cầu, tiêu đề, tên cư dân" value={filters.query}
              onChange={(e) => setFilters({ ...filters, query: e.target.value })} /></FormControl>
          <FormControl><FormLabel>Trạng thái</FormLabel>
            <Select placeholder="Tất cả" value={filters.status} onChange={(e) => setFilters({ ...filters, status: e.target.value })}>
              {Object.entries(requestStatuses).map(([k, v]) => <option key={k} value={k}>{v.label}</option>)}
            </Select></FormControl>
          <FormControl><FormLabel>Loại yêu cầu</FormLabel>
            <Select placeholder="Tất cả" value={filters.requestType} onChange={(e) => setFilters({ ...filters, requestType: e.target.value })}>
              {Object.entries(requestTypes).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
            </Select></FormControl>
        </SimpleGrid>
        <Flex mt={3} gap={2}>
          <Button type="submit" colorScheme="blue">Áp dụng bộ lọc</Button>
          <Button type="button" variant="outline" isLoading={loading} onClick={refresh}>Tải lại</Button>
          <Button variant="ghost" onClick={() => { setFilters({ ...emptyFilters, status: '' }); setQuery({ page: 0 }); }}>Đặt lại</Button>
        </Flex>
      </Box>
      {loading && <Flex justify="center" py={8}><Spinner /></Flex>}
      {!loading && error && <Alert status="error"><AlertIcon />{error}
        <Button size="sm" ml="auto" onClick={refresh}>Thử lại</Button></Alert>}
      {!loading && !error && listing && (
        <>
          <TableContainer>
            <Table size="sm">
              <Thead><Tr><Th>Mã</Th><Th>Cư dân</Th><Th>Loại</Th><Th>Tiêu đề</Th><Th>Gửi lúc</Th><Th>Trạng thái</Th><Th>Thao tác</Th></Tr></Thead>
              <Tbody>
                {listing.items.map((item) => (
                  <Tr key={item.id}>
                    <Td fontWeight="semibold">{item.requestKey}</Td>
                    <Td>{item.residentName}</Td>
                    <Td>{requestTypes[item.requestType]}</Td>
                    <Td whiteSpace="normal">{item.subject}</Td>
                    <Td>{formatDateTime(item.createdAt)}</Td>
                    <Td><Badge colorScheme={requestStatuses[item.status]?.color}>{requestStatuses[item.status]?.label}</Badge></Td>
                    <Td><Button size="xs" variant="outline" onClick={() => setSelected(item)}>
                      {item.status === 'PENDING' ? 'Xử lý' : 'Xem'}</Button></Td>
                  </Tr>
                ))}
                {!listing.items.length && <Tr><Td colSpan={7} textAlign="center" py={6}>Không có yêu cầu phù hợp.</Td></Tr>}
              </Tbody>
            </Table>
          </TableContainer>
          <Pager listing={listing} unit="yêu cầu" onPage={(page) => setQuery({ ...query, page })} />
        </>
      )}
      {selected && (
        <ReviewDialog request={selected} onClose={() => setSelected(null)}
          onSaved={(msg) => { setSelected(null); refresh(); toast({ title: msg, status: 'success', isClosable: true }); }} />
      )}
    </Box>
  );
}
