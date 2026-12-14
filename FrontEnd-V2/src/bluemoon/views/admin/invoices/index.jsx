/* global BigInt */
import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  Alert, Box, Button, Checkbox, Flex, FormControl, FormLabel, Heading, Input, Modal,
  ModalBody, ModalCloseButton, ModalContent, ModalFooter, ModalHeader, ModalOverlay,
  Select, SimpleGrid, Spinner, Table, TableContainer, Tbody, Td, Text, Th, Thead, Tr, useDisclosure, useToast,
} from '@/bluemoon/ui';
import { useQuery } from '@tanstack/react-query';
import { BlueMoonLogo } from '@/bluemoon/brand';
import { transport } from '@/bluemoon/api-core';
import api from '@/bluemoon/api';
import { requestKey } from '@/bluemoon/utils/requestKey';
import { CompactId, EnumBadge, feeTypeLabel, formatDay, formatDateTime, formatPeriod, formatVnd } from '@/bluemoon/utils/formatters';
import SearchableSelect, { householdOptions } from '@/bluemoon/components/fields/SearchableSelect';
import { BulkInvoiceDialog } from '@/bluemoon/components/bulk/BulkFinanceDialogs';
import { businessToday } from '@/bluemoon/views/admin/households/householdDisplay';
import '@/bluemoon/views/admin/invoices/invoicePrint.css';

const money = formatVnd;
const noFilters = { billingMonth: '', householdId: '', apartmentId: '', status: '', q: '' };
const statuses = { DRAFT: 'Bản nháp', ISSUED: 'Đã phát hành', PAID: 'Đã thanh toán', CANCELLED: 'Đã hủy' };

export default function AdminInvoices({ embedded = false, active = true, initialCreate = false, focusInvoiceId, onFocused = () => {} }) {
  const monthNow = businessToday().slice(0, 7);
  const [bulk, setBulk] = useState(false);
  const toast = useToast();
  const createDialog = useDisclosure({ defaultIsOpen: initialCreate });
  const [rows, setRows] = useState([]);
  const [households, setHouseholds] = useState([]);
  const [detail, setDetail] = useState(null);
  const ledger = useQuery({
    queryKey: ['business', '/admin/payments', 'recent'],
    enabled: Boolean(detail?.id),
    queryFn: async ({ signal }) => (await transport.get('/admin/payments', { signal })).data,
  });
  const invoicePayments = (ledger.data ?? []).filter((item) =>
    item.targetType === 'INVOICE' && String(item.targetId) === String(detail?.id));
  const [filters, setFilters] = useState(noFilters);
  const [filterVersion, setFilterVersion] = useState(0);
  const appliedFilters = useRef(noFilters);
  const listRequest = useRef(null);
  const [loadError, setLoadError] = useState('');
  const [loading, setLoading] = useState(false);
  const [householdId, setHouseholdId] = useState('');
  const [billingMonth, setBillingMonth] = useState(monthNow);
  const [available, setAvailable] = useState([]);
  const [selected, setSelected] = useState([]);
  const [submitting, setSubmitting] = useState(false);
  const [loadingAvailable, setLoadingAvailable] = useState(false);
  const selectionRequest = useRef(0);
  const pendingCreate = useRef(null);
  const mutation = useRef(false);
  const total = useMemo(() => available.filter((bill) => selected.includes(bill.id))
    .reduce((sum, bill) => sum + BigInt(bill.amountDue ?? 0), 0n), [available, selected]);

  async function load(activeFilters = appliedFilters.current) {
    listRequest.current?.abort();
    const request = new AbortController();
    listRequest.current = request;
    appliedFilters.current = activeFilters;
    setLoading(true);
    setLoadError('');
    try {
      const params = Object.fromEntries(Object.entries(activeFilters).filter(([, value]) => value));
      const [invoiceResponse, householdResponse] = await Promise.all([
        api.get('/admin/invoices', { params, signal: request.signal }),
        api.get('/admin/invoices/households', { signal: request.signal }),
      ]);
      if (request.signal.aborted) return;
      setRows(invoiceResponse.data);
      setHouseholds(householdResponse.data);
    } catch (error) {
      if (!request.signal.aborted) setLoadError('Không tải được danh sách hóa đơn.');
    } finally { if (!request.signal.aborted) setLoading(false); }
  }

  useEffect(() => {
    if (active) load();
    return () => listRequest.current?.abort();
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [active]);

  useEffect(() => {
    if (focusInvoiceId) {
      openDetail(focusInvoiceId);
      onFocused();
    }
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [focusInvoiceId]);

  async function loadAvailable(id = householdId, month = billingMonth, previousBills = []) {
    const request = ++selectionRequest.current;
    setHouseholdId(id);
    setSelected([]);
    setAvailable([]);
    setLoadingAvailable(Boolean(id));
    if (!id) return;
    try {
      const response = await api.get('/admin/invoices/available-bills', { params: { householdId: id, billingMonth: month || undefined } });
      if (request === selectionRequest.current) {
        setAvailable(response.data);
        const previousIds = new Set(previousBills.map((bill) => String(bill.id)));
        setSelected(response.data.filter((bill) => previousIds.has(String(bill.id))).map((bill) => bill.id));
      }
    } catch (error) {
      if (request !== selectionRequest.current) return;
      toast({ title: 'Không tải được khoản thu', description: error.response?.data?.detail || error.message,
        status: 'error', duration: 5000, isClosable: true });
    } finally { if (request === selectionRequest.current) setLoadingAvailable(false); }
  }

  async function createInvoice() {
    const household = households.find((item) => String(item.id) === householdId);
    if (!household || !selected.length || mutation.current) return;
    const payload = { householdId: household.id, apartmentId: household.apartmentId, billIds: [...selected].sort() };
    const identity = JSON.stringify(payload);
    if (pendingCreate.current?.identity !== identity) {
      pendingCreate.current = { identity, key: `admin-invoice:${requestKey()}` };
    }
    mutation.current = true;
    setSubmitting(true);
    try {
      await api.post('/admin/invoices', {
        ...payload, idempotencyKey: pendingCreate.current.key,
      });
      pendingCreate.current = null;
      toast({ title: 'Đã tạo hóa đơn nháp', status: 'success', duration: 3000 });
      createDialog.onClose(); setAvailable([]); setSelected([]); await load();
    } catch (error) {
      toast({ title: 'Không tạo được hóa đơn', description: error.response?.data?.detail || error.message,
        status: 'error', duration: 6000, isClosable: true });
    } finally { mutation.current = false; setSubmitting(false); }
  }

  async function transition(invoice, action) {
    if (mutation.current) return;
    if (action === 'cancel' && !window.confirm('Hủy hóa đơn này? Các khoản thu còn hiệu lực vẫn thuộc công nợ của hộ.')) return;
    mutation.current = true;
    setSubmitting(true);
    try {
      const response = await api.post(`/admin/invoices/${invoice.id}/${action}`);
      setDetail(response.data); await load();
    } catch (error) {
      toast({ title: 'Không cập nhật được hóa đơn', description: error.response?.data?.detail || error.message,
        status: 'error', duration: 6000, isClosable: true });
    } finally { mutation.current = false; setSubmitting(false); }
  }

  async function openDetail(id) {
    try { setDetail((await api.get(`/admin/invoices/${id}`)).data); }
    catch (error) { toast({ title: 'Không tải được chi tiết', description: error.message, status: 'error' }); }
  }

  return <Box pt={embedded ? 4 : { base: '120px', md: '80px', xl: '80px' }}>
    <Flex justify="space-between" align="center" mb={5} wrap="wrap" gap={3}>
      <Heading size="lg">Quản lý hóa đơn</Heading>
      <Flex gap={2} wrap="wrap">
        <Button colorScheme="blue" onClick={() => { loadAvailable(''); setBillingMonth(monthNow); createDialog.onOpen(); }}>Tạo hóa đơn</Button>
        <Button variant="outline" onClick={() => setBulk(true)}>Tạo hóa đơn hàng loạt</Button>
      </Flex>
    </Flex>
    {bulk && <BulkInvoiceDialog households={households} onClose={() => setBulk(false)}
      onSaved={() => { setBulk(false); load(); }} />}
    <Box as="form" mb={4} onSubmit={(event) => { event.preventDefault(); load(filters); }}>
      <SimpleGrid columns={{ base: 1, sm: 2, lg: 3, xl: 5 }} spacing={3} key={filterVersion}>
        <FormControl><FormLabel htmlFor="invoice-period">Kỳ thu</FormLabel><Input id="invoice-period" type="month"
          value={filters.billingMonth} onChange={(e) => setFilters({ ...filters, billingMonth: e.target.value })} /></FormControl>
        <SearchableSelect id="invoice-household-filter" label="Hộ gia đình" value={filters.householdId}
          options={householdOptions(households)} loading={loading} error={loadError}
          placeholder="Tất cả hộ" onChange={(householdId) => setFilters({ ...filters, householdId })} />
        <SearchableSelect label="Căn hộ" value={filters.apartmentId} loading={loading} error={loadError}
          options={[...new Map(households.map((h) => [h.apartmentId, h.apartmentNumber]))]
            .filter(([id, number]) => id && number).map(([id, label]) => ({ id, label }))}
          placeholder="Mọi căn hộ" onChange={(apartmentId) => setFilters({ ...filters, apartmentId })} />
        <FormControl><FormLabel htmlFor="invoice-status">Trạng thái</FormLabel><Select id="invoice-status" placeholder="Mọi trạng thái"
          value={filters.status} onChange={(e) => setFilters({ ...filters, status: e.target.value })}>
          {Object.entries(statuses).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
        </Select></FormControl>
        <FormControl><FormLabel htmlFor="invoice-query">Tìm hóa đơn</FormLabel><Input id="invoice-query"
          placeholder="Tìm mã hóa đơn, hộ, căn hộ" value={filters.q} onChange={(e) => setFilters({ ...filters, q: e.target.value })} /></FormControl>
      </SimpleGrid>
      <Flex mt={3} gap={2} wrap="wrap">
        <Button type="submit">Áp dụng bộ lọc</Button>
        <Button type="button" variant="ghost" onClick={() => {
          setFilters(noFilters); setFilterVersion((version) => version + 1); load(noFilters);
        }}>Đặt lại</Button>
      </Flex>
    </Box>
    {loadError && <Text role="alert" mb={3}>{loadError}</Text>}
    {loading ? <Flex justify="center" py={10}><Spinner /></Flex> : !loadError && <TableContainer overflowX="auto" w="100%" bg="white" borderRadius="lg">
      <Table size="sm" minW="900px"><Thead><Tr><Th>Mã hóa đơn</Th><Th>Hộ</Th><Th>Căn hộ</Th><Th>Trạng thái</Th><Th isNumeric>Tổng tiền</Th><Th>Ngày tạo</Th><Th>Thao tác</Th></Tr></Thead>
        <Tbody>{rows.map((invoice) => <Tr key={invoice.id}>
          <Td color="blue.600" whiteSpace="nowrap"><CompactId value={invoice.invoiceNumber} /></Td><Td whiteSpace="nowrap">{invoice.householdCode || '—'}</Td>
          <Td whiteSpace="nowrap">{invoice.apartmentNumber || invoice.apartmentId}</Td><Td><EnumBadge value={invoice.status} /></Td>
          <Td isNumeric whiteSpace="nowrap">{money(invoice.totalAmount)}</Td><Td whiteSpace="nowrap">{formatDay(invoice.createdAt)}</Td>
          <Td><Button size="xs" variant="outline" onClick={() => openDetail(invoice.id)}>Chi tiết / in</Button></Td>
        </Tr>)}</Tbody>
      </Table>{!rows.length && <Text p={6} textAlign="center">Chưa có hóa đơn phù hợp.</Text>}
    </TableContainer>}

    <Modal isOpen={createDialog.isOpen} onClose={submitting ? () => {} : createDialog.onClose} size="5xl" scrollBehavior="inside">
      <ModalOverlay /><ModalContent><ModalHeader>Tạo hóa đơn nháp</ModalHeader><ModalCloseButton />
        <ModalBody>
          <Flex gap={4} wrap="wrap" mb={4}>
            <SearchableSelect id="invoice-create-household" label="Hộ / căn hộ" value={householdId}
              options={householdOptions(households)} loading={loading} error={loadError} isRequired
              placeholder="Chọn hộ gia đình" onChange={(id) => loadAvailable(id)} />
            <FormControl maxW="190px"><FormLabel>Kỳ thu</FormLabel><Input type="month" value={billingMonth} onChange={(e) => { setBillingMonth(e.target.value); if (householdId) loadAvailable(householdId, e.target.value); }} /></FormControl>
          </Flex>
          <Box overflowX="auto" maxH="45vh"><Table size="sm"><Thead><Tr><Th></Th><Th>Khoản thu</Th><Th>Kỳ</Th><Th>Hạn thu</Th><Th isNumeric>Số tiền</Th></Tr></Thead>
            <Tbody>{available.map((bill) => <Tr key={bill.id}><Td><Checkbox isChecked={selected.includes(bill.id)} onChange={(e) => setSelected(e.target.checked ? [...selected, bill.id] : selected.filter((id) => id !== bill.id))} /></Td>
              <Td>{bill.description || feeTypeLabel(bill.feeTypeCode)}</Td><Td>{formatPeriod(bill.billingMonth)}</Td><Td>{formatDay(bill.dueDate)}</Td><Td isNumeric>{money(bill.amountDue)}</Td></Tr>)}</Tbody>
          </Table>{loadingAvailable ? <Spinner label="Đang tải khoản thu" m={4} /> : householdId && !available.length &&
            <Text p={5} textAlign="center">Hộ này không có khoản bắt buộc chưa lập hóa đơn trong kỳ.</Text>}</Box>
          <Text textAlign="right" fontWeight="bold" mt={4}>Tổng xem trước: {money(total)}</Text>
        </ModalBody><ModalFooter><Button mr={3} onClick={createDialog.onClose}>Đóng</Button>
          <Button colorScheme="blue" isLoading={submitting} isDisabled={!selected.length} onClick={createInvoice}>Xác nhận tạo</Button></ModalFooter>
      </ModalContent>
    </Modal>

    <Modal isOpen={Boolean(detail)} onClose={() => { if (!submitting) setDetail(null); }} size="5xl" scrollBehavior="inside">
      <ModalOverlay /><ModalContent data-invoice-print="true">
        <ModalHeader>
          <span className="invoice-screen-only">Chi tiết hóa đơn {detail && <CompactId value={detail.invoiceNumber} />}</span>
          <span className="invoice-print-only">Hóa đơn BlueMoon · {detail?.invoiceNumber}</span>
        </ModalHeader>
        <ModalCloseButton className="invoice-screen-only" isDisabled={submitting} />
        <ModalBody>{detail && <>
          {detail.status === 'CANCELLED' && <Text mb={3} fontSize="sm">
            Chi tiết hóa đơn được lưu tại thời điểm hủy. Có thể lập hóa đơn mới cho các khoản vẫn đủ điều kiện.
          </Text>}
          <div className="bm-invoice-summary">
            <div><BlueMoonLogo /><p className="mt-3 text-sm font-semibold break-all">{detail.invoiceNumber}</p></div>
            <div className="text-right"><EnumBadge value={detail.status} />
              <p className="mt-2 text-xl font-semibold tabular-nums">{money(detail.totalAmount)}</p>
            </div>
          </div>
          <dl className="bm-invoice-fields">
            <div><dt>Hộ gia đình</dt><dd>{detail.householdCode || detail.householdId}</dd></div>
            <div><dt>Căn hộ</dt><dd>{detail.apartmentNumber || detail.apartmentId}</dd></div>
            <div><dt>Hạn thanh toán</dt><dd>{formatDay(detail.dueDate)}</dd></div>
            <div><dt>Kỳ khoản thu</dt><dd>{[...new Set(detail.bills.map((bill) => bill.billingMonth).filter(Boolean))].map(formatPeriod).join(', ') || '—'}</dd></div>
          </dl>
          <Box className="invoice-lines" overflowX="auto"><Table size="sm"><Thead><Tr><Th>Khoản thu</Th><Th>Loại phí</Th><Th>Kỳ</Th><Th>Trạng thái khoản</Th><Th isNumeric>Số tiền</Th></Tr></Thead><Tbody>
            {detail.bills.map((bill) => <Tr key={bill.id}><Td>{bill.description || '—'}</Td><Td>{feeTypeLabel(bill.feeTypeCode)}</Td><Td whiteSpace="nowrap">{formatPeriod(bill.billingMonth)}</Td><Td><EnumBadge value={bill.status} /></Td><Td isNumeric whiteSpace="nowrap">{money(bill.amountDue)}</Td></Tr>)}
          </Tbody></Table></Box>
          <div className="invoice-screen-only mt-5">
            <Heading size="sm" mb={2}>Giao dịch gần đây của hóa đơn</Heading>
            {ledger.isPending && <Text fontSize="sm">Đang tải sổ thanh toán…</Text>}
            {ledger.isError && <Alert status="error">Không tải được sổ thanh toán.
              <Button size="sm" variant="outline" onClick={() => ledger.refetch()}>Thử lại</Button>
            </Alert>}
            {ledger.isSuccess && (invoicePayments.length > 0 ? <TableContainer><Table>
              <Thead><Tr><Th>Biên nhận</Th><Th>Ngày thu</Th><Th>Phương thức</Th><Th isNumeric>Số tiền</Th></Tr></Thead>
              <Tbody>{invoicePayments.map((item) => <Tr key={item.receiptNumber}>
                <Td><CompactId value={item.receiptNumber} /></Td><Td>{formatDateTime(item.paidAt)}</Td>
                <Td>{item.providerCode === 'BLUEMOON_DEMO' ? 'QR mô phỏng' : <EnumBadge value={item.method} />}</Td>
                <Td isNumeric>{money(item.amount)}</Td>
              </Tr>)}</Tbody>
            </Table></TableContainer> : <Text fontSize="sm">Chưa có bản ghi trong sổ thanh toán gần đây.</Text>)}
          </div>
        </>}</ModalBody><ModalFooter gap={2} className="invoice-screen-only">
          <Button variant="outline" onClick={() => window.print()}>In / lưu PDF</Button>
          {detail?.status === 'DRAFT' && <Button isDisabled={submitting} colorScheme="blue" onClick={() => transition(detail, 'issue')}>Phát hành</Button>}
          {['DRAFT', 'ISSUED'].includes(detail?.status) && <Button isDisabled={submitting} colorScheme="red" variant="outline" onClick={() => transition(detail, 'cancel')}>Hủy hóa đơn</Button>}
          {detail?.status === 'CANCELLED' && <Button colorScheme="blue" onClick={() => {
            setBillingMonth('');
            loadAvailable(String(detail.householdId), '', detail.bills);
            setDetail(null);
            createDialog.onOpen();
          }}>Lập hóa đơn mới</Button>}
          <Button onClick={() => setDetail(null)}>Đóng</Button>
        </ModalFooter></ModalContent>
    </Modal>
  </Box>;
}
