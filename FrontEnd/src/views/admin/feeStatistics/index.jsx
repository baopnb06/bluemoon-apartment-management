import React, { useCallback, useEffect, useRef, useState } from 'react';
import {
  Alert, AlertIcon, Box, Button, FormControl, FormLabel, Heading, Input, SimpleGrid,
  Spinner, Stat, StatLabel, StatNumber, Table, TableContainer, Tbody, Td, Text, Th, Thead, Tr, Flex,
} from '@chakra-ui/react';
import Card from 'components/card/Card';
import api from 'services/apiConfig';
import { feeTypeLabel, formatPeriod, formatVnd } from 'utils/formatters';
import SearchableSelect from 'components/fields/SearchableSelect';
import SearchableHouseholdInput from 'components/fields/SearchableHouseholdInput';

const money = formatVnd;
const PAGE_SIZE = 20;
const defaultFilters = { billingMonth: '', paymentMonth: '', paymentDate: '', campaignId: '', feeTypeCode: '', householdId: '' };

export default function FeeStatistics() {
  const [filters, setFilters] = useState(defaultFilters);
  const [report, setReport] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [options, setOptions] = useState({ campaigns: [], feeTypes: [], households: [] });
  const [optionsError, setOptionsError] = useState('');
  const [optionsLoading, setOptionsLoading] = useState(true);
  const [page, setPage] = useState(0);
  const [filterVersion, setFilterVersion] = useState(0);
  const requestNumber = useRef(0);
  const load = useCallback(async (selectedFilters) => {
    const request = ++requestNumber.current;
    setLoading(true); setError(''); setPage(0);
    try {
      const params = Object.fromEntries(Object.entries(selectedFilters).filter(([, value]) => value));
      const { data } = await api.get('/admin/fee-statistics', { params });
      if (request === requestNumber.current) setReport(data);
    } catch (e) {
      if (request === requestNumber.current) setError(e.response?.data?.detail || 'Không tải được báo cáo tài chính.');
    } finally { if (request === requestNumber.current) setLoading(false); }
  }, []);
  useEffect(() => { load(defaultFilters); }, [load]);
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
  const householdCodes = new Map(options.households.map((household) => [String(household.id), household.householdCode]));
  const feeTypeNames = new Map(options.feeTypes.map((feeType) => [feeType.code, feeType.name]));
  const displayFeeType = (code) => feeTypeNames.get(code) || feeTypeLabel(code);
  const pageRows = (report?.rows || []).slice(page * PAGE_SIZE, (page + 1) * PAGE_SIZE);
  const exportCsv = () => {
    const rows = report?.rows || [];
    const csv = [['Đợt thu', 'Kỳ nghĩa vụ', 'Loại phí', 'Mã hộ', 'Phải thu', 'Đã thu', 'Công nợ'],
      ...rows.map((row) => [row.campaign, formatPeriod(row.billingMonth), displayFeeType(row.feeTypeCode), householdCodes.get(String(row.householdId)),
        row.receivable, row.collected, row.debt])]
      .map((line) => line.map((value) => `"${String(value ?? '').replace(/"/g, '""')}"`).join(',')).join('\r\n');
    const url = URL.createObjectURL(new Blob(['\ufeff', csv], { type: 'text/csv;charset=utf-8' }));
    const link = document.createElement('a'); link.href = url; link.download = 'bao-cao-tai-chinh.csv'; link.click(); URL.revokeObjectURL(url);
  };

  return <Box pt={{ base: '120px', md: '80px' }}>
    <Heading size="lg" mb={2}>Báo cáo tài chính</Heading>
    <Text color="gray.600" mb={5}>Ngày thu tiền và kỳ nghĩa vụ là hai bộ lọc độc lập.</Text>
    <Card mb={5} p={5}>
      <SimpleGrid key={filterVersion} columns={{ base: 1, md: 3, xl: 6 }} spacing={4}>
        <FormControl><FormLabel>Kỳ nghĩa vụ</FormLabel><Input type="month" value={filters.billingMonth} onChange={update('billingMonth')} /></FormControl>
        <FormControl><FormLabel>Tháng thu tiền</FormLabel><Input type="month" value={filters.paymentMonth} onChange={update('paymentMonth')} /></FormControl>
        <FormControl><FormLabel htmlFor="stats-payment-date">Ngày thu tiền</FormLabel><Input id="stats-payment-date" type="date" value={filters.paymentDate} onChange={update('paymentDate')} /></FormControl>
        <SearchableSelect label="Đợt thu" value={filters.campaignId} loading={optionsLoading} error={optionsError}
          options={options.campaigns.map((campaign) => ({ id: campaign.id, label: campaign.name,
            detail: `${campaign.campaignCode} · ${formatPeriod(campaign.billingMonth)}` }))}
          placeholder="Tất cả đợt thu" onChange={(campaignId) => setFilters((old) => ({ ...old, campaignId }))} />
        <SearchableSelect label="Loại phí" value={filters.feeTypeCode} loading={optionsLoading} error={optionsError}
          options={options.feeTypes.map((type) => ({ id: type.code, label: type.name }))}
          placeholder="Tất cả loại phí" onChange={(feeTypeCode) => setFilters((old) => ({ ...old, feeTypeCode }))} />
        <SearchableHouseholdInput id="stats-household" label="Hộ gia đình" value={filters.householdId}
          options={options.households} isDisabled={optionsLoading} placeholder="Tất cả hộ gia đình"
          onChange={(householdId) => setFilters((old) => ({ ...old, householdId }))} />
      </SimpleGrid>
      <Flex mt={4} gap={2} wrap="wrap">
        <Button colorScheme="blue" onClick={() => load(filters)} isLoading={loading}>Áp dụng bộ lọc</Button>
        <Button variant="outline" isDisabled={loading} onClick={() => {
          setFilters(defaultFilters);
          setFilterVersion((version) => version + 1);
          load(defaultFilters);
        }}>Đặt lại</Button>
      </Flex>
    </Card>
    {optionsError && <Alert status="warning" mb={4}><AlertIcon />{optionsError}</Alert>}
    {error && <Alert status="error" mb={4}><AlertIcon />{error}</Alert>}
    {loading && !report ? <Spinner /> : report && <>
      <SimpleGrid columns={{ base: 1, md: 3 }} spacing={4} mb={5}>
        <Card p={5}><Stat><StatLabel>Tổng phải thu bắt buộc</StatLabel><StatNumber>{money(report.totalReceivable)}</StatNumber></Stat></Card>
        <Card p={5}><Stat><StatLabel>Đã thu xác thực</StatLabel><StatNumber>{money(report.verifiedCollected)}</StatNumber></Stat></Card>
        <Card p={5}><Stat><StatLabel>Công nợ bắt buộc</StatLabel><StatNumber>{money(report.mandatoryDebt)}</StatNumber></Stat></Card>
        <Card p={5}><Stat><StatLabel>Hộ đã đóng / chịu phí</StatLabel><StatNumber>{report.householdsPaid} / {report.householdsLiable}</StatNumber></Stat></Card>
        <Card p={5}><Stat><StatLabel>Khoản cũ đã thanh toán, chưa đối soát</StatLabel><StatNumber>{money(report.legacyUnreconciled)}</StatNumber></Stat></Card>
      </SimpleGrid>
      <Alert status="info" mb={4}><AlertIcon />Tổng đã thu xác thực chỉ gồm giao dịch đã tất toán. Khoản cũ đã thanh toán chưa có giao dịch đối soát được thống kê riêng.</Alert>
      <Flex justify="flex-end" gap={2} mb={3}>
        <Button size="sm" onClick={exportCsv} isDisabled={loading || Boolean(error)}>Tải CSV</Button>
        <Button size="sm" variant="outline" isDisabled={loading || Boolean(error)} onClick={() => window.print()}>In / lưu PDF</Button>
      </Flex>
      <Card p={4} overflowX="auto">
        <TableContainer overflowX="auto" w="100%"><Table size="sm" minW="900px"><Thead><Tr><Th>Đợt thu</Th><Th>Kỳ nghĩa vụ</Th><Th>Loại phí</Th><Th>Mã hộ / căn hộ</Th><Th isNumeric>Phải thu</Th><Th isNumeric>Đã thu phân bổ</Th><Th isNumeric>Công nợ</Th></Tr></Thead>
          <Tbody>{pageRows.map((row) => <Tr key={`${row.campaignId}-${row.householdId}`}><Td>{row.campaign}</Td><Td whiteSpace="nowrap">{formatPeriod(row.billingMonth)}</Td><Td>{displayFeeType(row.feeTypeCode)}</Td><Td whiteSpace="nowrap">{householdCodes.get(String(row.householdId)) || '—'}</Td><Td isNumeric whiteSpace="nowrap">{money(row.receivable)}</Td><Td isNumeric whiteSpace="nowrap">{money(row.collected)}</Td><Td isNumeric whiteSpace="nowrap">{money(row.debt)}</Td></Tr>)}
            {!report.rows.length && <Tr><Td colSpan={7} textAlign="center">Không có dữ liệu phù hợp.</Td></Tr>}
          </Tbody>
        </Table></TableContainer>
        {report.rows.length > PAGE_SIZE && <Flex justify="flex-end" align="center" gap={3} mt={3}>
          <Button size="sm" isDisabled={page === 0} onClick={() => setPage((current) => Math.max(0, current - 1))}>Trước</Button>
          <Text fontSize="sm">Trang {page + 1} / {Math.ceil(report.rows.length / PAGE_SIZE)}</Text>
          <Button size="sm" isDisabled={(page + 1) * PAGE_SIZE >= report.rows.length} onClick={() => setPage((current) => current + 1)}>Sau</Button>
        </Flex>}
      </Card>
    </>}
  </Box>;
}
