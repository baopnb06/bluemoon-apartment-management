import {
  Alert, AlertIcon, Badge, Box, Button, Flex, FormControl, FormLabel, Heading, Input,
  Select, SimpleGrid, Spinner, Stack, Table, TableContainer, Tbody, Td, Text, Textarea, Th, Thead, Tr, useToast,
} from '@/bluemoon/ui';
import { Fragment, useRef, useState } from 'react';
import Card from '@/bluemoon/components/card/Card';
import api from '@/bluemoon/api';
import { requestKey } from '@/bluemoon/utils/requestKey';
import Pager from '@/bluemoon/views/admin/residents/Pager';
import usePagedList from '@/bluemoon/views/admin/residents/usePagedList';
import { ProposedChange } from '@/bluemoon/views/admin/residents/ResidentRequestsPanel';
import {
  formatDateTime, requestStatuses, requestTypes, updateInfoFields,
} from '@/bluemoon/views/admin/residents/residentDisplay';

const endpoint = '/resident/requests';
const emptyChange = { fullName: '', phone: '', email: '', gender: '', birthDate: '' };

function residentError(error) {
  const response = error?.response;
  if (response?.data?.detail) return response.data.detail;
  if (typeof response?.data === 'string' && response.data.trim()) return response.data;
  if (response?.status === 401) return 'Phiên đăng nhập đã hết hạn. Hãy đăng nhập lại.';
  if (response?.status === 403) return 'Tài khoản hiện tại không có quyền gửi yêu cầu cư dân.';
  if (!response) return 'Không nhận được phản hồi. Hãy kiểm tra kết nối và gửi lại yêu cầu.';
  return 'Máy chủ chưa tiếp nhận được yêu cầu. Vui lòng thử lại.';
}

export default function ResidentRequestsPage() {
  const [form, setForm] = useState({ requestType: 'COMPLAINT', subject: '', content: '' });
  const [change, setChange] = useState(emptyChange);
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [page, setPage] = useState(0);
  const [revision, setRevision] = useState(0);
  const [expanded, setExpanded] = useState(null);
  const inFlight = useRef(false);
  const pending = useRef(null);
  const { listing, loading, error } = usePagedList(endpoint, { status: statusFilter, page }, revision, residentError);
  const toast = useToast();

  async function submit(event) {
    event.preventDefault();
    if (inFlight.current) return;
    setFormError('');
    const subject = form.subject.trim();
    const content = form.content.trim();
    if (!subject || !content) {
      setFormError(!subject ? 'Tiêu đề không được để trống.' : 'Nội dung không được để trống.');
      return;
    }
    const payload = { requestType: form.requestType, subject, content };
    if (form.requestType === 'UPDATE_INFO') {
      payload.proposedChange = Object.fromEntries(Object.entries(change).map(([k, v]) => [k, v.trim()]).filter(([, v]) => v));
      if (!Object.keys(payload.proposedChange).length) {
        setFormError('Vui lòng nhập ít nhất một thông tin muốn cập nhật.');
        return;
      }
    }
    inFlight.current = true;
    setSaving(true);
    try {
      const fingerprint = JSON.stringify(payload);
      if (pending.current?.fingerprint !== fingerprint) {
        pending.current = { fingerprint, key: requestKey() };
      }
      const { data } = await api.post(endpoint, payload, { headers: { 'Idempotency-Key': pending.current.key } });
      pending.current = null;
      setForm({ requestType: form.requestType, subject: '', content: '' });
      setChange(emptyChange);
      setPage(0);
      setStatusFilter((current) => current && current !== data.status ? '' : current);
      setExpanded(null);
      setRevision((c) => c + 1);
      toast({ title: 'Đã gửi yêu cầu tới ban quản lý.', status: 'success', isClosable: true });
    } catch (err) {
      setFormError(residentError(err));
    } finally {
      inFlight.current = false;
      setSaving(false);
    }
  }

  return (
    <Box pt={{ base: '130px', md: '80px' }}>
      <SimpleGrid columns={{ base: 1, xl: 2 }} spacing={5}>
        <Card p={{ base: 4, md: 6 }}>
          <Heading as="h2" size="md" mb={4}>Gửi yêu cầu / phản ánh</Heading>
          <form onSubmit={submit}>
            <Stack as="fieldset" spacing={4} disabled={saving} minW={0}>
              {formError && <Alert status="error"><AlertIcon />{formError}</Alert>}
              <FormControl isRequired><FormLabel>Loại yêu cầu</FormLabel>
                <Select value={form.requestType} onChange={(e) => setForm({ ...form, requestType: e.target.value })}>
                  {Object.entries(requestTypes).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
                </Select></FormControl>
              <FormControl isRequired><FormLabel>Tiêu đề</FormLabel>
                <Input value={form.subject} maxLength={255} onChange={(e) => setForm({ ...form, subject: e.target.value })} /></FormControl>
              <FormControl isRequired><FormLabel>Nội dung</FormLabel>
                <Textarea rows={5} value={form.content} onChange={(e) => setForm({ ...form, content: e.target.value })} /></FormControl>
              {form.requestType === 'UPDATE_INFO' && (
                <Box borderWidth="1px" borderRadius="md" p={4}>
                  <Text fontWeight="semibold" mb={3}>Thông tin muốn cập nhật</Text>
                  <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={3}>
                    {Object.entries(updateInfoFields).map(([key, label]) => (
                      <FormControl key={key}><FormLabel fontSize="sm">{label}</FormLabel>
                        <Input size="sm" type={key === 'birthDate' ? 'date' : (key === 'email' ? 'email' : 'text')}
                          value={change[key]} onChange={(e) => setChange({ ...change, [key]: e.target.value })} />
                      </FormControl>
                    ))}
                  </SimpleGrid>
                  <Text fontSize="xs" color="gray.500" mt={2}>Chỉ nhập các trường cần thay đổi; ban quản lý sẽ duyệt trước khi áp dụng.</Text>
                </Box>
              )}
              <Button type="submit" colorScheme="blue" isLoading={saving} alignSelf="flex-start">Gửi yêu cầu</Button>
            </Stack>
          </form>
        </Card>

        <Card p={{ base: 4, md: 6 }}>
          <Flex justify="space-between" align="center" mb={4} gap={3} wrap="wrap">
            <Heading as="h2" size="md">Yêu cầu của tôi</Heading>
            <Flex gap={2} wrap="wrap">
              <Select maxW="200px" size="sm" aria-label="Lọc trạng thái yêu cầu" placeholder="Tất cả trạng thái" value={statusFilter}
                onChange={(e) => { setStatusFilter(e.target.value); setPage(0); setExpanded(null); }}>
                {Object.entries(requestStatuses).map(([k, v]) => <option key={k} value={k}>{v.label}</option>)}
              </Select>
              <Button size="sm" variant="outline" isLoading={loading} onClick={() => setRevision((c) => c + 1)}>Tải lại</Button>
            </Flex>
          </Flex>
          {loading && <Flex justify="center" py={8}><Spinner /></Flex>}
          {!loading && error && <Alert status="error"><AlertIcon />{error}</Alert>}
          {!loading && !error && listing && (
            <>
              <TableContainer>
                <Table size="sm">
                  <Thead><Tr><Th>Mã</Th><Th>Loại</Th><Th>Tiêu đề</Th><Th>Trạng thái</Th></Tr></Thead>
                  <Tbody>
                    {listing.items.map((item) => (
                      <Fragment key={item.id}>
                        <Tr cursor="pointer" onClick={() => setExpanded(expanded === item.id ? null : item.id)}>
                          <Td>{item.requestKey}</Td><Td>{requestTypes[item.requestType]}</Td>
                          <Td whiteSpace="normal">{item.subject}</Td>
                          <Td><Badge colorScheme={requestStatuses[item.status]?.color}>{requestStatuses[item.status]?.label}</Badge></Td>
                        </Tr>
                        {expanded === item.id && (
                          <Tr>
                            <Td colSpan={4} whiteSpace="normal" bg="gray.50" _dark={{ bg: 'whiteAlpha.100' }}>
                              <Stack spacing={2} py={2}>
                                <Text fontSize="sm">Gửi lúc: {formatDateTime(item.createdAt)}</Text>
                                <Text fontSize="sm" whiteSpace="pre-wrap">{item.content}</Text>
                                <ProposedChange value={item.proposedChange} />
                                {item.status !== 'PENDING' && (
                                  <Text fontSize="sm"><b>Phản hồi ({formatDateTime(item.reviewedAt)}):</b> {item.response || '—'}</Text>
                                )}
                              </Stack>
                            </Td>
                          </Tr>
                        )}
                      </Fragment>
                    ))}
                    {!listing.items.length && <Tr><Td colSpan={4} textAlign="center" py={6}>{statusFilter ? 'Không có yêu cầu phù hợp với bộ lọc.' : 'Bạn chưa gửi yêu cầu nào.'}</Td></Tr>}
                  </Tbody>
                </Table>
              </TableContainer>
              <Pager listing={listing} unit="yêu cầu" onPage={setPage} />
            </>
          )}
        </Card>
      </SimpleGrid>
    </Box>
  );
}
