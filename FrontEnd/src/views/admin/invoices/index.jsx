import React, { useEffect, useMemo, useState } from 'react';
import {
  Badge, Box, Button, Checkbox, Flex, FormControl, FormLabel, Heading, Input, Modal,
  ModalBody, ModalCloseButton, ModalContent, ModalFooter, ModalHeader, ModalOverlay,
  Select, Spinner, Table, Tbody, Td, Text, Th, Thead, Tr, useDisclosure, useToast,
} from '@chakra-ui/react';
import api from 'services/apiConfig';

const normalizeAmount = (amount) => String(amount || '0').replace(/[^0-9-]/g, '') || '0';
const addAmounts = (left, right) => {
  const a = normalizeAmount(left);
  const b = normalizeAmount(right);
  const negative = a.startsWith('-') !== b.startsWith('-');
  const absA = a.replace('-', '').replace(/^0+(?=\d)/, '');
  const absB = b.replace('-', '').replace(/^0+(?=\d)/, '');
  if (negative) {
    const larger = absA.length > absB.length || (absA.length === absB.length && absA >= absB) ? absA : absB;
    const smaller = larger === absA ? absB : absA;
    let borrow = 0;
    let result = '';
    for (let i = 0; i < larger.length; i += 1) {
      const digit = Number(larger[larger.length - 1 - i]) - borrow
        - Number(smaller[smaller.length - 1 - i] || 0);
      borrow = digit < 0 ? 1 : 0;
      result = `${digit < 0 ? digit + 10 : digit}${result}`;
    }
    const difference = result.replace(/^0+(?=\d)/, '');
    return difference === '0' ? '0' : `${a.startsWith('-') ? '-' : ''}${difference}`;
  }
  let carry = 0;
  let result = '';
  const width = Math.max(absA.length, absB.length);
  for (let i = 0; i < width; i += 1) {
    const digit = Number(absA[absA.length - 1 - i] || 0)
      + Number(absB[absB.length - 1 - i] || 0) + carry;
    result = `${digit % 10}${result}`;
    carry = Math.floor(digit / 10);
  }
  return `${carry || ''}${result}`.replace(/^0+(?=\d)/, '');
};
const money = (amount) => `${normalizeAmount(amount).replace(/\B(?=(\d{3})+(?!\d))/g, '.')} ₫`;
const monthNow = new Date().toISOString().slice(0, 7);

export default function AdminInvoices({ embedded = false }) {
  const toast = useToast();
  const createDialog = useDisclosure();
  const [rows, setRows] = useState([]);
  const [households, setHouseholds] = useState([]);
  const [detail, setDetail] = useState(null);
  const [filters, setFilters] = useState({ billingMonth: '', householdId: '', apartmentId: '', status: '', q: '' });
  const [loading, setLoading] = useState(false);
  const [householdId, setHouseholdId] = useState('');
  const [billingMonth, setBillingMonth] = useState(monthNow);
  const [available, setAvailable] = useState([]);
  const [selected, setSelected] = useState([]);
  const [submitting, setSubmitting] = useState(false);
  const total = useMemo(() => available.filter((bill) => selected.includes(bill.id))
    .reduce((sum, bill) => addAmounts(sum, bill.amountDue), '0'), [available, selected]);

  async function load() {
    setLoading(true);
    try {
      const params = Object.fromEntries(Object.entries(filters).filter(([, value]) => value));
      const [invoiceResponse, householdResponse] = await Promise.all([
        api.get('/admin/invoices', { params }), api.get('/admin/invoices/households'),
      ]);
      setRows(invoiceResponse.data);
      setHouseholds(householdResponse.data);
    } catch (error) {
      toast({ title: 'Không tải được danh sách hóa đơn', description: error.response?.data?.detail || error.message,
        status: 'error', duration: 5000, isClosable: true });
    } finally { setLoading(false); }
  }

  useEffect(() => { load(); // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  async function loadAvailable(id = householdId, month = billingMonth) {
    setHouseholdId(id);
    setSelected([]);
    if (!id) { setAvailable([]); return; }
    try {
      const response = await api.get('/admin/invoices/available-bills', { params: { householdId: id, billingMonth: month || undefined } });
      setAvailable(response.data);
    } catch (error) {
      toast({ title: 'Không tải được khoản thu', description: error.response?.data?.detail || error.message,
        status: 'error', duration: 5000, isClosable: true });
    }
  }

  async function createInvoice() {
    const household = households.find((item) => String(item.id) === householdId);
    if (!household || !selected.length) return;
    setSubmitting(true);
    try {
      await api.post('/admin/invoices', {
        householdId: household.id, apartmentId: household.apartmentId, billIds: selected,
        idempotencyKey: `admin-invoice:${crypto.randomUUID()}`,
      });
      toast({ title: 'Đã tạo hóa đơn nháp', status: 'success', duration: 3000 });
      createDialog.onClose(); setAvailable([]); setSelected([]); await load();
    } catch (error) {
      toast({ title: 'Không tạo được hóa đơn', description: error.response?.data?.detail || error.message,
        status: 'error', duration: 6000, isClosable: true });
    } finally { setSubmitting(false); }
  }

  async function transition(invoice, action) {
    try {
      const response = await api.post(`/admin/invoices/${invoice.id}/${action}`);
      setDetail(response.data); await load();
    } catch (error) {
      toast({ title: 'Không cập nhật được hóa đơn', description: error.response?.data?.detail || error.message,
        status: 'error', duration: 6000, isClosable: true });
    }
  }

  async function openDetail(id) {
    try { setDetail((await api.get(`/admin/invoices/${id}`)).data); }
    catch (error) { toast({ title: 'Không tải được chi tiết', description: error.message, status: 'error' }); }
  }

  return <Box pt={embedded ? 4 : { base: '120px', md: '80px', xl: '80px' }}>
    <Flex justify="space-between" align="center" mb={5} wrap="wrap" gap={3}>
      <Heading size="lg">Quản lý hóa đơn</Heading>
      <Button colorScheme="blue" onClick={() => createDialog.onOpen()}>Tạo hóa đơn</Button>
    </Flex>
    <Flex gap={3} mb={4} wrap="wrap">
      <Input type="month" maxW="180px" value={filters.billingMonth} onChange={(e) => setFilters({ ...filters, billingMonth: e.target.value })} />
      <Select maxW="200px" placeholder="Mọi hộ" value={filters.householdId} onChange={(e) => setFilters({ ...filters, householdId: e.target.value })}>
        {households.map((h) => <option key={h.id} value={h.id}>{h.householdCode}</option>)}
      </Select>
      <Select maxW="180px" placeholder="Mọi căn hộ" value={filters.apartmentId} onChange={(e) => setFilters({ ...filters, apartmentId: e.target.value })}>
        {[...new Map(households.map((h) => [h.apartmentId, h.apartmentNumber])).entries()].map(([id, number]) => <option key={id} value={id}>{number}</option>)}
      </Select>
      <Select maxW="180px" placeholder="Mọi trạng thái" value={filters.status} onChange={(e) => setFilters({ ...filters, status: e.target.value })}>
        {['DRAFT', 'ISSUED', 'PAID', 'CANCELLED'].map((value) => <option key={value}>{value}</option>)}
      </Select>
      <Input maxW="260px" placeholder="Tìm mã hóa đơn, hộ, căn hộ" value={filters.q} onChange={(e) => setFilters({ ...filters, q: e.target.value })} />
      <Button onClick={load}>Lọc</Button>
    </Flex>
    {loading ? <Flex justify="center" py={10}><Spinner /></Flex> : <Box overflowX="auto" bg="white" borderRadius="lg">
      <Table size="sm"><Thead><Tr><Th>Mã hóa đơn</Th><Th>Hộ</Th><Th>Căn hộ</Th><Th>Trạng thái</Th><Th isNumeric>Tổng tiền</Th><Th>Ngày tạo</Th></Tr></Thead>
        <Tbody>{rows.map((invoice) => <Tr key={invoice.id} cursor="pointer" onClick={() => openDetail(invoice.id)}>
          <Td color="blue.600">{invoice.invoiceNumber}</Td><Td>{invoice.householdCode || invoice.householdId}</Td>
          <Td>{invoice.apartmentNumber || invoice.apartmentId}</Td><Td><Badge>{invoice.status}</Badge></Td>
          <Td isNumeric>{money(invoice.totalAmount)}</Td><Td>{invoice.createdAt ? new Date(invoice.createdAt).toLocaleDateString('vi-VN') : '—'}</Td>
        </Tr>)}</Tbody>
      </Table>{!rows.length && <Text p={6} textAlign="center">Chưa có hóa đơn phù hợp.</Text>}
    </Box>}

    <Modal isOpen={createDialog.isOpen} onClose={createDialog.onClose} size="5xl">
      <ModalOverlay /><ModalContent><ModalHeader>Tạo hóa đơn nháp</ModalHeader><ModalCloseButton />
        <ModalBody>
          <Flex gap={4} wrap="wrap" mb={4}>
            <FormControl maxW="420px"><FormLabel>Hộ / căn hộ</FormLabel><Select placeholder="Chọn hộ" value={householdId}
              onChange={(e) => loadAvailable(e.target.value)}>{households.map((h) => <option key={h.id} value={h.id}>{h.householdCode} — căn {h.apartmentNumber}</option>)}</Select></FormControl>
            <FormControl maxW="190px"><FormLabel>Kỳ thu</FormLabel><Input type="month" value={billingMonth} onChange={(e) => { setBillingMonth(e.target.value); if (householdId) loadAvailable(householdId, e.target.value); }} /></FormControl>
          </Flex>
          <Box overflowX="auto" maxH="45vh"><Table size="sm"><Thead><Tr><Th></Th><Th>Khoản thu</Th><Th>Kỳ</Th><Th>Hạn thu</Th><Th isNumeric>Số tiền</Th></Tr></Thead>
            <Tbody>{available.map((bill) => <Tr key={bill.id}><Td><Checkbox isChecked={selected.includes(bill.id)} onChange={(e) => setSelected(e.target.checked ? [...selected, bill.id] : selected.filter((id) => id !== bill.id))} /></Td>
              <Td>{bill.description || bill.billType} <Text fontSize="xs" color="gray.500">{bill.feeTypeCode || ''}</Text></Td><Td>{bill.billingMonth || '—'}</Td><Td>{bill.dueDate || '—'}</Td><Td isNumeric>{money(bill.amountDue)}</Td></Tr>)}</Tbody>
          </Table>{householdId && !available.length && <Text p={5} textAlign="center">Hộ này không có khoản bắt buộc chưa lập hóa đơn trong kỳ.</Text>}</Box>
          <Text textAlign="right" fontWeight="bold" mt={4}>Tổng xem trước: {money(total)}</Text>
        </ModalBody><ModalFooter><Button mr={3} onClick={createDialog.onClose}>Đóng</Button>
          <Button colorScheme="blue" isLoading={submitting} isDisabled={!selected.length} onClick={createInvoice}>Xác nhận tạo</Button></ModalFooter>
      </ModalContent>
    </Modal>

    <Modal isOpen={Boolean(detail)} onClose={() => setDetail(null)} size="5xl">
      <ModalOverlay /><ModalContent><ModalHeader>Chi tiết hóa đơn {detail?.invoiceNumber}</ModalHeader><ModalCloseButton />
        <ModalBody>{detail && <>
          <Flex gap={6} wrap="wrap" mb={4}><Text>Hộ: <b>{detail.householdCode || detail.householdId}</b></Text><Text>Căn hộ: <b>{detail.apartmentNumber || detail.apartmentId}</b></Text>
            <Text>Kỳ: <b>{detail.bills.map((b) => b.billingMonth).filter(Boolean).join(', ') || '—'}</b></Text><Text>Trạng thái: <Badge>{detail.status}</Badge></Text><Text>Tổng: <b>{money(detail.totalAmount)}</b></Text></Flex>
          <Table size="sm"><Thead><Tr><Th>Khoản thu</Th><Th>Loại phí</Th><Th>Kỳ</Th><Th>Trạng thái khoản</Th><Th isNumeric>Số tiền</Th></Tr></Thead><Tbody>
            {detail.bills.map((bill) => <Tr key={bill.id}><Td>{bill.description || bill.billType}</Td><Td>{bill.feeTypeCode || '—'}</Td><Td>{bill.billingMonth || '—'}</Td><Td>{bill.status}</Td><Td isNumeric>{money(bill.amountDue)}</Td></Tr>)}
          </Tbody></Table>
        </>}</ModalBody><ModalFooter gap={2}>
          {detail?.status === 'DRAFT' && <Button colorScheme="blue" onClick={() => transition(detail, 'issue')}>Phát hành</Button>}
          {['DRAFT', 'ISSUED'].includes(detail?.status) && <Button colorScheme="red" variant="outline" onClick={() => transition(detail, 'cancel')}>Hủy hóa đơn</Button>}
          <Button onClick={() => setDetail(null)}>Đóng</Button>
        </ModalFooter></ModalContent>
    </Modal>
  </Box>;
}
