import React, { useCallback, useEffect, useState } from 'react';
import {
  Alert, AlertIcon, Box, Button, FormControl, FormLabel, Heading, Input, Select, SimpleGrid,
  Spinner, Stat, StatLabel, StatNumber, Table, Tbody, Td, Text, Th, Thead, Tr,
} from '@chakra-ui/react';
import Card from 'components/card/Card';
import api from 'services/apiConfig';

const money = (value) => `${Number(value || 0).toLocaleString('vi-VN')} ₫`;

export default function FeeStatistics() {
  const [filters, setFilters] = useState({ billingMonth: '', paymentMonth: '', paymentDate: '', campaignId: '', feeTypeCode: '', householdId: '' });
  const [report, setReport] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [options, setOptions] = useState({ campaigns: [], feeTypes: [], households: [] });
  const [optionsError, setOptionsError] = useState('');
  const [optionsLoading, setOptionsLoading] = useState(true);
  const load = useCallback(async () => {
    setLoading(true); setError('');
    try {
      const params = Object.fromEntries(Object.entries(filters).filter(([, value]) => value));
      const { data } = await api.get('/admin/fee-statistics', { params });
      setReport(data);
    } catch (e) {
      setError(e.response?.data?.detail || 'Không tải được báo cáo tài chính.');
    } finally { setLoading(false); }
  }, [filters]);
  useEffect(() => { load(); }, [load]);
  useEffect(() => {
    let active = true;
    Promise.all([
      api.get('/admin/fee-campaigns', { params: { page: 0, size: 100 } }),
      api.get('/admin/fee-types'),
      api.get('/admin/invoices/households'),
    ]).then(([campaignResponse, feeTypeResponse, householdResponse]) => {
      if (!active) return;
      setOptions({
        campaigns: campaignResponse.data.items || [],
        feeTypes: feeTypeResponse.data || [],
        households: householdResponse.data || [],
      });
    }).catch(() => {
      if (active) setOptionsError('Không tải được danh sách đợt thu, loại phí hoặc hộ gia đình.');
    }).finally(() => {
      if (active) setOptionsLoading(false);
    });
    return () => { active = false; };
  }, []);
  const update = (field) => (event) => setFilters((old) => ({ ...old, [field]: event.target.value }));

  return <Box pt={{ base: '120px', md: '80px' }}>
    <Heading size="lg" mb={2}>Báo cáo tài chính</Heading>
    <Text color="gray.600" mb={5}>Ngày thu tiền và kỳ nghĩa vụ là hai bộ lọc độc lập.</Text>
    <Card mb={5} p={5}>
      <SimpleGrid columns={{ base: 1, md: 3, xl: 6 }} spacing={4}>
        <FormControl><FormLabel>Kỳ nghĩa vụ</FormLabel><Input type="month" value={filters.billingMonth} onChange={update('billingMonth')} /></FormControl>
        <FormControl><FormLabel>Tháng thu tiền</FormLabel><Input type="month" value={filters.paymentMonth} onChange={update('paymentMonth')} /></FormControl>
        <FormControl><FormLabel htmlFor="stats-payment-date">Ngày thu tiền</FormLabel><Input id="stats-payment-date" type="date" value={filters.paymentDate} onChange={update('paymentDate')} /></FormControl>
        <FormControl><FormLabel>Đợt thu</FormLabel><Select value={filters.campaignId} onChange={update('campaignId')} isDisabled={optionsLoading}>
          <option value="">{optionsLoading ? 'Đang tải danh sách...' : 'Tất cả đợt thu'}</option>
          {options.campaigns.map((campaign) => <option key={campaign.id} value={campaign.id}>
            {campaign.campaignCode} — {campaign.name} ({campaign.billingMonth})
          </option>)}
        </Select></FormControl>
        <FormControl><FormLabel>Loại phí</FormLabel><Select value={filters.feeTypeCode} onChange={update('feeTypeCode')} isDisabled={optionsLoading}>
          <option value="">{optionsLoading ? 'Đang tải danh sách...' : 'Tất cả loại phí'}</option>
          {options.feeTypes.map((feeType) => <option key={feeType.code} value={feeType.code}>
            {feeType.code} — {feeType.name}
          </option>)}
        </Select></FormControl>
        <FormControl><FormLabel>Hộ gia đình</FormLabel><Select value={filters.householdId} onChange={update('householdId')} isDisabled={optionsLoading}>
          <option value="">{optionsLoading ? 'Đang tải danh sách...' : 'Tất cả hộ gia đình'}</option>
          {options.households.map((household) => <option key={household.id} value={household.id}>
            {household.householdCode} — Căn {household.apartmentNumber}
          </option>)}
        </Select></FormControl>
      </SimpleGrid>
      <Button mt={4} colorScheme="blue" onClick={load} isLoading={loading}>Cập nhật báo cáo</Button>
    </Card>
    {optionsError && <Alert status="warning" mb={4}><AlertIcon />{optionsError}</Alert>}
    {error && <Alert status="error" mb={4}><AlertIcon />{error}</Alert>}
    {loading && !report ? <Spinner /> : report && <>
      <SimpleGrid columns={{ base: 1, md: 3 }} spacing={4} mb={5}>
        <Card p={5}><Stat><StatLabel>Tổng phải thu bắt buộc</StatLabel><StatNumber>{money(report.totalReceivable)}</StatNumber></Stat></Card>
        <Card p={5}><Stat><StatLabel>Đã thu xác thực</StatLabel><StatNumber>{money(report.verifiedCollected)}</StatNumber></Stat></Card>
        <Card p={5}><Stat><StatLabel>Công nợ bắt buộc</StatLabel><StatNumber>{money(report.mandatoryDebt)}</StatNumber></Stat></Card>
        <Card p={5}><Stat><StatLabel>Hộ đã đóng / chịu phí</StatLabel><StatNumber>{report.householdsPaid} / {report.householdsLiable}</StatNumber></Stat></Card>
        <Card p={5}><Stat><StatLabel>PAID chưa đối soát</StatLabel><StatNumber>{money(report.legacyUnreconciled)}</StatNumber></Stat></Card>
      </SimpleGrid>
      <Alert status="info" mb={4}><AlertIcon />{report.refundPolicy}</Alert>
      <Card p={4} overflowX="auto">
        <Table size="sm"><Thead><Tr><Th>Đợt thu</Th><Th>Kỳ nghĩa vụ</Th><Th>Loại phí</Th><Th>Hộ ID</Th><Th isNumeric>Phải thu</Th><Th isNumeric>Đã thu phân bổ</Th><Th isNumeric>Công nợ</Th></Tr></Thead>
          <Tbody>{report.rows.map((row) => <Tr key={`${row.campaignId}-${row.householdId}`}><Td>{row.campaign}</Td><Td>{row.billingMonth}</Td><Td>{row.feeTypeCode}</Td><Td>{row.householdId ?? '—'}</Td><Td isNumeric>{money(row.receivable)}</Td><Td isNumeric>{money(row.collected)}</Td><Td isNumeric>{money(row.debt)}</Td></Tr>)}
            {!report.rows.length && <Tr><Td colSpan={7} textAlign="center">Không có dữ liệu phù hợp.</Td></Tr>}
          </Tbody>
        </Table>
      </Card>
    </>}
  </Box>;
}
