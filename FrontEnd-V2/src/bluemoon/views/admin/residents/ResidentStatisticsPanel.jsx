import {
  Alert, AlertIcon, Box, Button, Flex, FormControl, FormLabel, Heading, Input, SimpleGrid, Spinner,
  Stat, StatHelpText, StatLabel, StatNumber,
} from '@/bluemoon/ui';
import { useEffect, useState } from 'react';
import Card from '@/bluemoon/components/card/Card';
import api from '@/bluemoon/api';
import { businessToday, compactParams, errorMessage, formatDate } from '@/bluemoon/views/admin/residents/residentDisplay';

function firstDayOfMonth(date) {
  return `${date.slice(0, 8)}01`;
}

export default function ResidentStatisticsPanel() {
  const today = businessToday();
  const initial = { asOfDate: today, fromDate: firstDayOfMonth(today), toDate: today };
  const [filters, setFilters] = useState(initial);
  const [params, setParams] = useState(initial);
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    setError('');
    api.get('/admin/resident-statistics', { params: compactParams(params), signal: controller.signal })
      .then(({ data: body }) => setData(body))
      .catch((err) => { if (!controller.signal.aborted) setError(errorMessage(err)); })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [params]);

  const cards = data ? [
    ['Tổng số căn hộ', data.totalApartments],
    ['Hộ gia đình đang hoạt động', data.activeHouseholds],
    ['Cư dân đang cư trú', data.distinctActiveResidents],
    ['Đang tạm trú', data.temporaryStayCount],
    ['Đang tạm vắng', data.temporaryAbsenceCount],
    ['Biến động trong kỳ', data.eventsInPeriod, `${formatDate(data.periodFrom)} – ${formatDate(data.periodTo)}`],
  ] : [];

  return (
    <Box>
      <Heading as="h2" size="md" mb={5}>Thống kê cư dân</Heading>
      <Box as="form" mb={5} onSubmit={(e) => { e.preventDefault(); setParams(filters); }}>
        <SimpleGrid columns={{ base: 1, sm: 3 }} spacing={3}>
          <FormControl><FormLabel>Ngày chốt số liệu</FormLabel>
            <Input type="date" value={filters.asOfDate} onChange={(e) => setFilters({ ...filters, asOfDate: e.target.value })} /></FormControl>
          <FormControl><FormLabel>Kỳ biến động từ</FormLabel>
            <Input type="date" value={filters.fromDate} onChange={(e) => setFilters({ ...filters, fromDate: e.target.value })} /></FormControl>
          <FormControl><FormLabel>Đến</FormLabel>
            <Input type="date" value={filters.toDate} onChange={(e) => setFilters({ ...filters, toDate: e.target.value })} /></FormControl>
        </SimpleGrid>
        <Flex mt={3} gap={2}>
          <Button type="submit" colorScheme="blue">Xem thống kê</Button>
          <Button variant="ghost" onClick={() => { setFilters(initial); setParams(initial); }}>Đặt lại</Button>
        </Flex>
      </Box>
      {loading && <Flex justify="center" py={8}><Spinner /></Flex>}
      {!loading && error && <Alert status="error"><AlertIcon />{error}</Alert>}
      {!loading && !error && data && (
        <SimpleGrid columns={{ base: 1, sm: 2, lg: 3 }} spacing={4}>
          {cards.map(([label, value, help]) => (
            <Card key={label} p={5} borderWidth="1px">
              <Stat>
                <StatLabel>{label}</StatLabel>
                <StatNumber>{value}</StatNumber>
                <StatHelpText>{help || `Tại ngày ${formatDate(data.asOfDate)}`}</StatHelpText>
              </Stat>
            </Card>
          ))}
        </SimpleGrid>
      )}
    </Box>
  );
}
