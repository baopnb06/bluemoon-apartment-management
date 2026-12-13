import React, { useCallback, useEffect, useRef, useState } from 'react';
import {
  Alert, AlertIcon, Box, Button, Flex, FormControl, FormLabel, Input, Modal, ModalBody, ModalCloseButton, ModalContent,
  ModalFooter, ModalHeader, ModalOverlay, Select, SimpleGrid, Spinner, Table, TableContainer, Tbody, Td, Textarea,
  Text, Th, Thead, Tr, useColorModeValue, useDisclosure, useToast,
} from '@/bluemoon/ui';
import Card from '@/bluemoon/components/card/Card';
import ApartmentChargeDialog from '@/bluemoon/views/admin/bill/ApartmentChargeDialog';
import { BulkChargeDialog } from '@/bluemoon/components/bulk/BulkFinanceDialogs';
import { EnumBadge, feeTypeLabel, formatDay, formatPeriod, formatVnd } from '@/bluemoon/utils/formatters';
import SearchableSelect, { householdOptions } from '@/bluemoon/components/fields/SearchableSelect';
import api from '@/bluemoon/api';

const emptyFilters = { billingMonth: '', householdId: '', apartmentNumber: '', feeTypeCode: '', status: '' };

export default function BillTable({ active = true, onViewInvoice, onPayBill, initialCreate = false }) {
  const [rows, setRows] = useState([]);
  const [draft, setDraft] = useState(emptyFilters);
  const [filters, setFilters] = useState(emptyFilters);
  const [filterVersion, setFilterVersion] = useState(0);
  const [catalog, setCatalog] = useState({ households: [], feeTypes: [] });
  const [catalogState, setCatalogState] = useState({ loading: true, error: '' });
  const [apartmentNumbers, setApartmentNumbers] = useState([]);
  const currentRequest = useRef(null);
  const cancelRequest = useRef(false);
  const [cancelTarget, setCancelTarget] = useState(null);
  const [bulk, setBulk] = useState(false);
  const [cancelReason, setCancelReason] = useState('');
  const [cancelError, setCancelError] = useState('');
  const [cancelling, setCancelling] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const dialog = useDisclosure({ defaultIsOpen: initialCreate });
  const toast = useToast();
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const borderColor = useColorModeValue('gray.200', 'whiteAlpha.100');

  const loadBills = useCallback(async (applied) => {
    currentRequest.current?.abort();
    const request = new AbortController();
    currentRequest.current = request;
    setLoading(true);
    setError('');
    try {
      const params = Object.fromEntries(Object.entries(applied).filter(([, value]) => value !== ''));
      const { data } = await api.get('/admin/bills', { params, signal: request.signal });
      if (request.signal.aborted) return;
      setRows(data);
      if (!Object.keys(params).length) {
        setApartmentNumbers([...new Set(data.map((bill) => bill.apartmentNumber).filter(Boolean))].sort());
      }
    } catch (requestError) {
      if (request.signal.aborted) return;
      setRows([]);
      setError(requestError.response?.data?.message || 'Không tải được danh sách khoản thu.');
    } finally {
      if (!request.signal.aborted) setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (active) loadBills(filters);
    return () => currentRequest.current?.abort();
  }, [active, filters, filterVersion, loadBills]);

  useEffect(() => {
    if (!active) return;
    const request = new AbortController();
    const config = { signal: request.signal };
    setCatalogState({ loading: true, error: '' });
    Promise.all([api.get('/admin/invoices/households', config), api.get('/admin/fee-types', config)])
      .then(([households, feeTypes]) => {
        if (request.signal.aborted) return;
        setCatalog({ households: households.data, feeTypes: feeTypes.data });
        setCatalogState({ loading: false, error: '' });
      }).catch(() => {
        if (!request.signal.aborted) setCatalogState({ loading: false, error: 'Không tải được danh mục bộ lọc.' });
      });
    return () => request.abort();
  }, [active, filterVersion]);

  function resetFilters() {
    setDraft(emptyFilters);
    setFilters(emptyFilters);
    setFilterVersion((version) => version + 1);
  }

  function showIssuedBill(bill) {
    toast({ title: bill.outcome === 'CREATED' ? 'Tạo khoản thu thành công' : 'Khoản thu đã được tạo',
      description: `Khoản #${bill.billId} · Căn ${bill.apartmentNumber}`, status: 'success' });
    resetFilters();
  }

  async function cancelBill(event) {
    event.preventDefault();
    const reason = cancelReason.trim();
    if (!cancelTarget || !reason || cancelRequest.current) return;
    cancelRequest.current = true;
    setCancelling(true);
    setCancelError('');
    try {
      await api.post(`/admin/bills/${cancelTarget.id}/cancel`, { reason });
      setCancelTarget(null);
      toast({ title: 'Đã hủy khoản thu', status: 'success' });
      await loadBills(filters);
    } catch (failure) {
      setCancelError(failure.response?.data?.detail || 'Không thể hủy khoản thu. Vui lòng thử lại.');
    } finally {
      cancelRequest.current = false;
      setCancelling(false);
    }
  }

  return (
    <Card flexDirection="column" w="100%" minW={0} px="0px">
      <Flex px={{ base: 3, md: 6 }} mb="18px" justifyContent="space-between" align="center" gap="12px" wrap="wrap">
        <Text color={textColor} fontSize="22px" fontWeight="700">Khoản thu</Text>
        <Flex wrap="wrap" gap={2}>
          <Button onClick={() => loadBills(filters)} isLoading={loading} variant="outline">Làm mới</Button>
          <Button onClick={dialog.onOpen} colorScheme="blue">Tạo khoản thu riêng</Button>
          <Button onClick={() => setBulk(true)} variant="outline">Tạo khoản thu hàng loạt</Button>
        </Flex>
      </Flex>
      <ApartmentChargeDialog isOpen={dialog.isOpen} onClose={dialog.onClose} onIssued={showIssuedBill} />
      {bulk && <BulkChargeDialog onClose={() => setBulk(false)}
        onSaved={() => { setBulk(false); loadBills(filters); }} />}
      <Modal isOpen={Boolean(cancelTarget)} onClose={() => { if (!cancelling) setCancelTarget(null); }}
        closeOnOverlayClick={!cancelling} closeOnEsc={!cancelling} scrollBehavior="inside">
        <ModalOverlay />
        <ModalContent as="form" onSubmit={cancelBill}>
          <ModalHeader>Hủy khoản thu #{cancelTarget?.id}</ModalHeader>
          <ModalCloseButton isDisabled={cancelling} />
          <ModalBody>
            <Text mb={3}>Khoản thu {formatVnd(cancelTarget?.amountDue)} sẽ được loại khỏi công nợ. Lịch sử vẫn được lưu.</Text>
            {cancelError && <Alert status="error" mb={3}><AlertIcon />{cancelError}</Alert>}
            <FormControl isRequired>
              <FormLabel htmlFor="bill-cancel-reason">Lý do hủy</FormLabel>
              <Textarea id="bill-cancel-reason" value={cancelReason} maxLength={500} isDisabled={cancelling}
                onChange={(event) => setCancelReason(event.target.value)} />
            </FormControl>
          </ModalBody>
          <ModalFooter gap={2}>
            <Button type="button" onClick={() => setCancelTarget(null)} isDisabled={cancelling}>Quay lại</Button>
            <Button type="submit" colorScheme="red" isLoading={cancelling} isDisabled={!cancelReason.trim()}>Xác nhận hủy</Button>
          </ModalFooter>
        </ModalContent>
      </Modal>
      <Box as="form" px={{ base: 3, md: 6 }} pb={4} onSubmit={(event) => {
        event.preventDefault();
        setFilters({ ...draft });
      }}>
        <SimpleGrid columns={{ base: 1, sm: 2, lg: 3, xl: 5 }} spacing={3} key={filterVersion}>
          <FormControl><FormLabel htmlFor="bill-period">Kỳ thu</FormLabel><Input id="bill-period" type="month"
            value={draft.billingMonth} onChange={(e) => setDraft({ ...draft, billingMonth: e.target.value })} /></FormControl>
          <SearchableSelect label="Hộ gia đình" value={draft.householdId} options={householdOptions(catalog.households)}
            {...catalogState} onChange={(householdId) => setDraft({ ...draft, householdId })} />
          <SearchableSelect label="Căn hộ" value={draft.apartmentNumber}
            options={apartmentNumbers.map((number) => ({ id: number, label: number }))}
            onChange={(apartmentNumber) => setDraft({ ...draft, apartmentNumber })} />
          <SearchableSelect label="Loại phí" value={draft.feeTypeCode} {...catalogState}
            options={catalog.feeTypes.map((type) => ({ id: type.code, label: feeTypeLabel(type.code, type.name), search: type.code }))}
            onChange={(feeTypeCode) => setDraft({ ...draft, feeTypeCode })} />
          <FormControl><FormLabel htmlFor="bill-status">Trạng thái</FormLabel><Select id="bill-status" value={draft.status}
            onChange={(e) => setDraft({ ...draft, status: e.target.value })}>
            <option value="">Tất cả</option><option value="UNPAID">Chưa thanh toán</option><option value="PAID">Đã thanh toán</option>
            <option value="CANCELLED">Đã hủy</option>
          </Select></FormControl>
        </SimpleGrid>
        <Flex gap={2} mt={3} wrap="wrap">
          <Button type="submit">Áp dụng bộ lọc</Button>
          <Button type="button" variant="ghost" onClick={resetFilters}>Đặt lại</Button>
        </Flex>
      </Box>
      {error && <Alert status="error" mx="25px" mb="16px" width="auto"><AlertIcon />{error}</Alert>}
      {loading ? <Flex justify="center" py="12"><Spinner /><Text ml="3">Đang tải khoản thu…</Text></Flex>
        : error ? null : rows.length === 0 ? <Text px="25px" py="8">Không có khoản thu phù hợp bộ lọc.</Text> : (
          <TableContainer overflowX="auto" w="100%"><Table variant="simple" minW="1250px" mb="24px">
            <Thead><Tr>{['Mã khoản thu', 'Hộ gia đình', 'Căn hộ', 'Mô tả', 'Đợt thu', 'Loại phí', 'Kỳ thu', 'Hạn nộp', 'Số tiền phải thu', 'Trạng thái', 'Hóa đơn liên kết', 'Thao tác'].map((label, index) => <Th key={label} borderColor={borderColor}
              whiteSpace={index === 0 ? 'normal' : 'nowrap'} wordBreak={index === 0 ? 'keep-all' : undefined}
              overflowWrap={index === 0 ? 'normal' : undefined} width={index === 0 ? '90px' : undefined}
              minW={index === 0 ? '90px' : undefined} maxW={index === 0 ? '90px' : undefined}>{label}</Th>)}</Tr></Thead>
            <Tbody>{rows.map((bill) => <Tr key={bill.id}>
              <Td width="90px" minW="90px" maxW="90px" whiteSpace="nowrap">{bill.id}</Td><Td>{bill.householdCode || (bill.householdId ? `#${bill.householdId}` : 'Dữ liệu cũ')}</Td>
              <Td>{bill.apartmentNumber || '—'}</Td><Td whiteSpace="normal" width="300px" minW="300px" maxW="300px" overflowWrap="anywhere">{bill.description || '—'}</Td><Td>{bill.campaignCode || '—'}</Td><Td>{feeTypeLabel(bill.feeTypeCode, catalog.feeTypes.find((type) => type.code === bill.feeTypeCode)?.name)}</Td>
              <Td whiteSpace="nowrap">{formatPeriod(bill.billingMonth)}</Td><Td whiteSpace="nowrap">{formatDay(bill.dueDate)}</Td><Td whiteSpace="nowrap" isNumeric>{formatVnd(bill.amountDue)}</Td><Td>
                <EnumBadge value={bill.status} />
                {bill.cancellationReason && <Text fontSize="xs" whiteSpace="normal" maxW="180px" overflowWrap="anywhere">{bill.cancellationReason}</Text>}
              </Td>
              <Td>{bill.billingInvoiceId ?? '—'}</Td><Td whiteSpace="nowrap"><Flex gap={2}>
                {bill.billingInvoiceId && <Button size="xs" variant="outline" onClick={() => onViewInvoice(bill.billingInvoiceId)}>Xem hóa đơn</Button>}
                {bill.directPaymentEligible && <Button size="xs" colorScheme="blue" variant="outline" onClick={() => onPayBill(bill)}>Ghi nhận</Button>}
                {bill.cancellationEligible && <Button size="xs" colorScheme="red" variant="outline" onClick={() => {
                  setCancelReason(''); setCancelError(''); setCancelTarget(bill);
                }}>Hủy khoản thu</Button>}
                {!bill.billingInvoiceId && !bill.directPaymentEligible && !bill.cancellationEligible && bill.status === 'UNPAID'
                  && <Text fontSize="xs" color="gray.500">Chưa lập hóa đơn</Text>}
              </Flex></Td>
            </Tr>)}</Tbody>
          </Table></TableContainer>
        )}
    </Card>
  );
}
