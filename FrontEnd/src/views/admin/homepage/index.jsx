/* global BigInt */
import { Alert, AlertIcon, Badge, Box, Button, Heading, HStack, Progress, SimpleGrid, Spinner, Stat, StatLabel, StatNumber, Text } from '@chakra-ui/react';
import { useEffect, useState } from 'react';
import { Link as RouterLink } from 'react-router-dom';
import Card from 'components/card/Card';
import api from 'services/apiConfig';
import { formatDay, formatPeriod, formatVnd } from 'utils/formatters';
import { businessToday } from 'views/admin/households/householdDisplay';

const sections = {
  apartments: ['/admin/apartments', { size: 1 }],
  residents: ['/admin/resident-statistics', {}],
  fees: ['/admin/fee-statistics', {}],
  feeTypes: ['/admin/fee-types', { obligation: 'VOLUNTARY' }],
  unpaid: ['/admin/bills', { status: 'UNPAID' }],
  requests: ['/admin/resident-requests', { status: 'PENDING', size: 1 }],
  notices: ['/notifications/check', {}],
};

function Metric({ label, value, format = (number) => number.toLocaleString('vi-VN') }) {
  return <Card p={4}><Stat><StatLabel>{label}</StatLabel>
    <StatNumber>{value == null ? '—' : format(value)}</StatNumber>
  </Stat></Card>;
}

export default function AdminHomePage() {
  const [data, setData] = useState({});
  const [failed, setFailed] = useState([]);
  const [loading, setLoading] = useState(true);
  const [revision, setRevision] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    const entries = Object.entries(sections);
    Promise.allSettled(entries.map(([, [path, params]]) => api.get(path, { params, signal: controller.signal })))
      .then((results) => {
        if (controller.signal.aborted) return;
        setData(Object.fromEntries(results.flatMap((result, index) =>
          result.status === 'fulfilled' ? [[entries[index][0], result.value.data]] : [])));
        setFailed(results.flatMap((result, index) => result.status === 'rejected' ? [entries[index][0]] : []));
        setLoading(false);
      });
    return () => controller.abort();
  }, [revision]);

  const { apartments, residents, fees, feeTypes, requests, unpaid, notices } = data;
  const totals = apartments?.statusTotals;
  const voluntaryCodes = new Set(feeTypes?.map((type) => type.code));
  const voluntary = fees && feeTypes ? fees.rows.reduce((sum, row) =>
    voluntaryCodes.has(row.feeTypeCode) ? sum + BigInt(row.collected) : sum, 0n) : null;

  const byPeriod = new Map();
  for (const row of fees?.rows || []) {
    byPeriod.set(row.billingMonth, (byPeriod.get(row.billingMonth) || 0n) + BigInt(row.collected));
  }
  const chart = Array.from(byPeriod).sort(([left], [right]) => left.localeCompare(right)).slice(-6);
  const chartMax = chart.reduce((max, [, amount]) => amount > max ? amount : max, 0n);
  const today = businessToday();
  const nextWeek = new Date(Date.parse(today + 'T00:00:00Z') + 7 * 86400000).toISOString().slice(0, 10);
  const due = unpaid && feeTypes ? unpaid.filter((bill) => bill.campaignId && !voluntaryCodes.has(bill.feeTypeCode)
    && bill.dueDate && bill.dueDate <= nextWeek && Number(bill.amountDue) > 0)
    .sort((left, right) => left.dueDate.localeCompare(right.dueDate)) : null;

  return <Box pt={{ base: '130px', md: '80px' }}>
    <Heading size="md" mb={3}>Tổng quan vận hành</Heading>
    {loading && <Spinner aria-label="Đang tải tổng quan" mb={3} />}
    {failed.length > 0 && !loading && <Alert status="warning" mb={4}><AlertIcon />
      Một số chỉ số chưa tải được.
      <Button size="sm" ml="auto" onClick={() => setRevision((value) => value + 1)}>Thử lại</Button>
    </Alert>}
    <Text fontSize="sm" mb={3}>Cư trú tính đến {formatDay(residents?.asOfDate)}</Text>
    <SimpleGrid columns={{ base: 2, md: 3, xl: 4 }} spacing={3} mb={5}>
      <Metric label="Tổng căn hộ" value={apartments?.totalElements} />
      <Metric label="Căn hộ trống" value={totals?.vacant} />
      <Metric label="Căn hộ đang ở" value={totals?.occupied} />
      <Metric label="Căn hộ cho thuê" value={totals?.rent} />
      <Metric label="Hộ đang hoạt động" value={residents?.activeHouseholds} />
      <Metric label="Cư dân đang cư trú" value={residents?.distinctActiveResidents} />
      <Metric label="Đang tạm trú" value={residents?.temporaryStayCount} />
      <Metric label="Đang tạm vắng" value={residents?.temporaryAbsenceCount} />
    </SimpleGrid>
    <Heading size="sm" mb={3}>Thu phí</Heading>
    <SimpleGrid columns={{ base: 1, sm: 2, xl: 4 }} spacing={3} mb={5}>
      <Metric label="Tổng phải thu bắt buộc" value={fees?.totalReceivable} format={formatVnd} />
      <Metric label="Công nợ bắt buộc" value={fees?.mandatoryDebt} format={formatVnd} />
      <Metric label="Đóng góp tự nguyện đã thu" value={voluntary} format={formatVnd} />
      <Metric label="Tổng thực thu đã đối soát" value={fees?.verifiedCollected} format={formatVnd} />
    </SimpleGrid>
    <SimpleGrid columns={{ base: 1, lg: 2 }} spacing={4}>
      <Card p={4}>
        <Heading size="sm" mb={3}>Thực thu theo kỳ lập khoản thu</Heading>
        {chart.map(([period, amount]) => <Box key={period} mb={2}>
          <HStack justify="space-between" mb={1}><Text fontSize="sm">{formatPeriod(period)}</Text><Text fontSize="sm">{formatVnd(amount)}</Text></HStack>
          <Progress aria-label={`Thực thu kỳ ${formatPeriod(period)}`} value={chartMax > 0n ? Number(amount * 100n / chartMax) : 0} />
        </Box>)}
        {!chart.length && <Text fontSize="sm">{loading ? 'Đang tải…' : fees ? 'Chưa có dữ liệu thu phí.' : 'Chưa tải được dữ liệu.'}</Text>}
      </Card>
      <Card p={4}>
        <Heading size="sm" mb={3}>Yêu cầu và thông báo</Heading>
        <Text mb={1}>Yêu cầu cư dân chờ xử lý · {requests?.totalElements ?? '—'}</Text>
        <Text mb={3}>Thông báo chưa đọc · {notices?.unreadCount ?? '—'}</Text>
        <Button as={RouterLink} to="/admin/residents" size="sm" alignSelf="start" variant="outline">Mở Nhân khẩu và cư trú</Button>
      </Card>
      <Card p={4} gridColumn={{ lg: 'span 2' }}>
        <Heading size="sm" mb={3}>Khoản thu bắt buộc quá hạn hoặc đến hạn trong 7 ngày</Heading>
        {due?.slice(0, 6).map((bill) => <HStack key={bill.id} flexWrap="wrap" justify="space-between" gap={2} mb={2}>
          <Text fontWeight="semibold">{[bill.apartmentNumber, bill.householdCode].filter(Boolean).join(' — ')}</Text>
          <Text>{bill.description || 'Khoản thu bắt buộc'}</Text>
          <Text>{formatDay(bill.dueDate)} · {formatVnd(bill.amountDue)}</Text>
          <Badge colorScheme={bill.dueDate < today ? 'red' : 'orange'}>{bill.dueDate < today ? 'Quá hạn' : 'Sắp đến hạn'}</Badge>
        </HStack>)}
        {!due?.length && <Text fontSize="sm">{loading ? 'Đang tải…' : due ? 'Chưa có khoản thu phù hợp.' : 'Chưa tải được dữ liệu.'}</Text>}
        {due?.length > 0 && <Button as={RouterLink} to="/admin/bill" size="sm" mt={2} alignSelf="start" variant="outline">Xem khoản thu</Button>}
      </Card>
    </SimpleGrid>
  </Box>;
}
