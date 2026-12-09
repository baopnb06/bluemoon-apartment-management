import React, { useCallback, useEffect, useState } from 'react';
import axios from 'axios';
import {
  Alert, AlertIcon, Box, Button, Flex, Input, Select, Spinner, Table, Tbody, Td,
  Text, Th, Thead, Tr, useColorModeValue, useDisclosure, useToast,
} from '@chakra-ui/react';
import Card from 'components/card/Card';
import ApartmentChargeDialog from './ApartmentChargeDialog';

const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;
const STATUSES = ['UNPAID', 'PAID'];
const money = (value) => value == null ? '—' : `${Number(value).toLocaleString('vi-VN')} ₫`;

export default function BillTable() {
  const [rows, setRows] = useState([]);
  const [billingMonth, setBillingMonth] = useState('');
  const [householdId, setHouseholdId] = useState('');
  const [apartmentNumber, setApartmentNumber] = useState('');
  const [feeTypeCode, setFeeTypeCode] = useState('');
  const [status, setStatus] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const dialog = useDisclosure();
  const toast = useToast();
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const borderColor = useColorModeValue('gray.200', 'whiteAlpha.100');

  const loadBills = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const token = localStorage.getItem('token');
      const params = Object.fromEntries(Object.entries({
        billingMonth, householdId, apartmentNumber, feeTypeCode, status,
      }).filter(([, value]) => value !== ''));
      const response = await axios.get(`${API_BASE_URL}/api/admin/bills`, {
        headers: { Authorization: `Bearer ${token}` }, params,
      });
      setRows(Array.isArray(response.data) ? response.data : []);
    } catch (requestError) {
      setRows([]);
      setError(requestError.response?.data?.message || 'Không tải được danh sách khoản thu.');
    } finally {
      setLoading(false);
    }
  }, [billingMonth, householdId, apartmentNumber, feeTypeCode, status]);

  useEffect(() => { loadBills(); }, [loadBills]);

  function showIssuedBill(bill) {
    toast({ title: bill.outcome === 'CREATED' ? 'Tạo khoản thu thành công' : 'Khoản thu đã được tạo',
      description: `Khoản #${bill.billId} · Căn ${bill.apartmentNumber}`, status: 'success' });
    if (billingMonth || householdId || apartmentNumber || feeTypeCode || status) {
      setBillingMonth('');
      setHouseholdId('');
      setApartmentNumber('');
      setFeeTypeCode('');
      setStatus('');
    } else {
      loadBills();
    }
  }

  return (
    <Card flexDirection="column" w="100%" px="0px" overflowX="auto">
      <Flex px="25px" mb="18px" justifyContent="space-between" align="center" gap="12px">
        <Text color={textColor} fontSize="22px" fontWeight="700">Khoản thu (Bill)</Text>
        <Flex wrap="wrap" gap={2}>
          <Button onClick={loadBills} isLoading={loading} variant="outline">Làm mới</Button>
          <Button onClick={dialog.onOpen} colorScheme="blue">Tạo khoản thu riêng</Button>
        </Flex>
      </Flex>
      <ApartmentChargeDialog isOpen={dialog.isOpen} onClose={dialog.onClose} onIssued={showIssuedBill} />
      <Flex px="25px" pb="18px" gap="12px" flexWrap="wrap">
        <Box><Text mb="1">Kỳ thu</Text><Input type="month" value={billingMonth} onChange={(e) => setBillingMonth(e.target.value)} /></Box>
        <Box><Text mb="1">ID hộ gia đình</Text><Input type="number" min="1" value={householdId} onChange={(e) => setHouseholdId(e.target.value)} placeholder="Tất cả hộ" /></Box>
        <Box><Text mb="1">Số căn hộ</Text><Input value={apartmentNumber} onChange={(e) => setApartmentNumber(e.target.value)} placeholder="Tìm căn hộ" /></Box>
        <Box><Text mb="1">Loại phí</Text><Input value={feeTypeCode} onChange={(e) => setFeeTypeCode(e.target.value)} placeholder="SERVICE..." /></Box>
        <Box><Text mb="1">Trạng thái</Text><Select value={status} onChange={(e) => setStatus(e.target.value)}><option value="">Tất cả</option>{STATUSES.map((item) => <option key={item} value={item}>{item}</option>)}</Select></Box>
      </Flex>
      {error && <Alert status="error" mx="25px" mb="16px" width="auto"><AlertIcon />{error}</Alert>}
      {loading ? <Flex justify="center" py="12"><Spinner /><Text ml="3">Đang tải khoản thu…</Text></Flex>
        : error ? null : rows.length === 0 ? <Text px="25px" py="8">Không có khoản thu phù hợp bộ lọc.</Text> : (
          <Table variant="simple" minW="1100px" mb="24px">
            <Thead><Tr>{['Mã bill', 'Hộ gia đình', 'Số căn hộ', 'Mô tả', 'Đợt thu', 'Loại phí', 'Kỳ thu', 'Hạn nộp', 'Số tiền phải thu', 'Trạng thái', 'Hóa đơn liên kết'].map((label) => <Th key={label} borderColor={borderColor}>{label}</Th>)}</Tr></Thead>
            <Tbody>{rows.map((bill) => <Tr key={bill.id}>
              <Td>{bill.id}</Td><Td>{bill.householdCode || (bill.householdId ? `#${bill.householdId}` : 'Legacy')}</Td>
              <Td>{bill.apartmentNumber || '—'}</Td><Td>{bill.description || '—'}</Td><Td>{bill.campaignCode || '—'}</Td><Td>{bill.feeTypeCode || '—'}</Td>
              <Td>{bill.billingMonth || '—'}</Td><Td>{bill.dueDate || '—'}</Td><Td>{money(bill.amountDue)}</Td><Td>{bill.status}</Td>
              <Td>{bill.billingInvoiceId ?? '—'}</Td>
            </Tr>)}</Tbody>
          </Table>
        )}
    </Card>
  );
}
