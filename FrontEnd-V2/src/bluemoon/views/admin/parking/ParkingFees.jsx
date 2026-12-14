import {
  Alert, AlertIcon, Box, Button, Flex, FormControl, FormLabel, Heading, Input,
  Select, SimpleGrid, Spinner, Stat, StatLabel, StatNumber, Table, TableContainer,
  Tbody, Td, Text, Th, Thead, Tr,
} from '@/bluemoon/ui';
import { useRef, useState } from 'react';
import { EnumBadge, formatDay } from '@/bluemoon/utils/formatters';
import Card from '@/bluemoon/components/card/Card';
import api from '@/bluemoon/api';
import { ConfirmIssuance, IssuanceFeedback } from '@/bluemoon/views/admin/components/IssuanceFeedback';
import { businessToday, errorMessage } from '@/bluemoon/views/admin/vehicles/vehicleDisplay';
import { LoadError, Pagination } from '@/bluemoon/views/admin/parking/ParkingComponents';
import { useParkingQuery, withQuery } from '@/bluemoon/views/admin/parking/parkingDisplay';

const feeEndpoint = '/admin/parking-fees';
const vnd = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' });
const months = Array.from({ length: 12 }, (_, index) => String(index + 1).padStart(2, '0'));
const pageSize = 20;
const formatMoney = (amount) => vnd.format(window.BigInt(amount));
const billTypes = [
  { label: 'Xe máy', rate: 'motorbikeRate', count: 'motorbikeCount', bill: 'motorbikeBill', amount: 'motorbikeAmount' },
  { label: 'Ô tô', rate: 'carRate', count: 'carCount', bill: 'carBill', amount: 'carAmount' },
];

function feeStates(preview) {
  if (!preview) return [];
  return billTypes.map((type) => {
    const rate = preview[type.rate];
    const eligible = preview.summary[type.count];
    const pending = preview.households.filter((row) => row[type.count] > 0 && !row[type.bill]);
    let message;
    if (!rate.campaignId) message = 'Chưa có đợt thu cho kỳ này.';
    else if (!eligible) message = 'Đã có đợt thu. Chưa có phương tiện đủ điều kiện.';
    else if (!pending.length) message = 'Các hộ đủ điều kiện đã có khoản thu.';
    else if (rate.campaignStatus !== 'OPEN') message = 'Đợt thu chưa mở để phát hành.';
    else message = `${pending.length} hộ đủ điều kiện đang chờ phát hành khoản thu.`;
    const issuable = rate.campaignStatus === 'OPEN' ? pending : [];
    return { ...type, rate, message, issuable };
  });
}

function ParkingBillAmount({ amount, bill }) {
  return (
    <Td isNumeric>
      {formatMoney(amount)}
      {bill && (
        <Text fontSize="xs">
          <EnumBadge value={bill.status} label={bill.status === 'UNPAID' ? 'Đã phát hành' : undefined} />
          {' '}{formatMoney(bill.amountDue)}
        </Text>
      )}
    </Td>
  );
}

export default function ParkingFees({ initialMonth }) {
  const linkedMonth = /^[1-9]\d{3}-(0[1-9]|1[0-2])$/.test(initialMonth || '') ? initialMonth : '';
  const [period, setPeriod] = useState(() => {
    const [year, month] = (linkedMonth || businessToday()).split('-');
    return { month, year };
  });
  const [requestedMonth, setRequestedMonth] = useState(linkedMonth);
  const [search, setSearch] = useState('');
  const [type, setType] = useState('');
  const [page, setPage] = useState(0);
  const [confirmation, setConfirmation] = useState(null);
  const [issuing, setIssuing] = useState(false);
  const [feedback, setFeedback] = useState(null);
  const issueInFlight = useRef(false);
  const result = useParkingQuery(requestedMonth && withQuery(feeEndpoint + '/preview', { month: requestedMonth }));
  const preview = result.data;
  const states = feeStates(preview);
  const pendingCount = states.reduce((count, state) => count + state.issuable.length, 0);
  const pendingTotal = states.reduce((total, state) => state.issuable.reduce((sum, row) => (
    sum + window.BigInt(row[state.amount])
  ), total), 0n);
  const query = search.trim().toLocaleLowerCase('vi-VN');
  const households = preview?.households.filter((row) => {
    const matchesQuery = [row.householdCode, row.apartmentNumber].some((value) => (
      value?.toLocaleLowerCase('vi-VN').includes(query)
    ));
    return matchesQuery && (!type || row[type] > 0);
  });
  const listing = households && {
    page,
    totalElements: households.length,
    totalPages: Math.ceil(households.length / pageSize),
  };

  function changePeriod(event) {
    const { name, value } = event.target;
    setPeriod((current) => ({ ...current, [name]: value }));
    setRequestedMonth('');
    setFeedback(null);
  }

  function calculate(event) {
    event.preventDefault();
    setPage(0);
    setFeedback(null);
    setRequestedMonth(`${period.year}-${period.month}`);
    result.reload();
  }

  async function issue() {
    if (issueInFlight.current || !confirmation) return;
    issueInFlight.current = true;
    setIssuing(true);
    try {
      const { data } = await api.post(withQuery(feeEndpoint + '/issue', { month: confirmation.month }), {
        confirmationToken: confirmation.confirmationToken,
      });
      setFeedback({ ...data, details: data.rejections.map((row) =>
        `${row.householdCode} · ${row.feeTypeCode === 'CAR_PARKING' ? 'Ô tô' : 'Xe máy'} · ${row.reason}`) });
    } catch (error) {
      setFeedback({ error: errorMessage(error) });
    } finally {
      issueInFlight.current = false;
      setIssuing(false);
      setConfirmation(null);
      result.reload();
    }
  }

  return (
    <Card p={{ base: 4, md: 6 }}>
      <Heading as="h2" size="md" mb={4}>Tính phí gửi xe theo tháng</Heading>
      <Flex as="form" onSubmit={calculate} gap={3} wrap="wrap" align="end">
        <FormControl w="8rem">
          <FormLabel htmlFor="parking-fee-month">Tháng</FormLabel>
          <Select id="parking-fee-month" name="month" value={period.month} onChange={changePeriod}>
            {months.map((month) => <option key={month} value={month}>{month}</option>)}
          </Select>
        </FormControl>
        <FormControl w="9rem" isRequired>
          <FormLabel htmlFor="parking-fee-year">Năm</FormLabel>
          <Input id="parking-fee-year" name="year" type="number" min={1000} max={9999}
            value={period.year} onChange={changePeriod} />
        </FormControl>
        <Button type="submit" colorScheme="blue" isLoading={result.loading}>Tính phí</Button>
        <Button variant="brand" isDisabled={!pendingCount || issuing}
          onClick={() => setConfirmation({ ...preview, pendingCount, pendingTotal })} aria-describedby="parking-fee-issuance-reason">
          Phát hành khoản thu
        </Button>
      </Flex>
      <Text id="parking-fee-issuance-reason" color="gray.500" fontSize="sm" mt={2}>
        {preview ? preview.issuance.reason : 'Tính phí cho kỳ muốn phát hành.'}
      </Text>
      <IssuanceFeedback result={feedback} />
      <ConfirmIssuance isOpen={Boolean(confirmation)} busy={issuing}
        onClose={() => setConfirmation(null)} onConfirm={issue}>
        {confirmation && (
          <Text>
            Phát hành {confirmation.pendingCount} khoản phí gửi xe kỳ {confirmation.month}. Tổng tiền chờ phát hành
            {' '}{formatMoney(confirmation.pendingTotal)}.
          </Text>
        )}
      </ConfirmIssuance>
      <LoadError error={result.error} retry={result.reload} />
      {result.loading && <Flex justify="center" py={8}><Spinner label="Đang tính phí gửi xe" /></Flex>}
      {preview && (
        <>
          <Alert status="info" mt={4} role="status">
            <AlertIcon />Tính theo xe đăng ký còn hiệu lực vào ngày chốt {formatDay(preview.cutoffDate)} theo giờ Việt Nam.
          </Alert>
          <SimpleGrid columns={{ base: 2, md: 4 }} spacing={4} my={5}>
            <Stat><StatLabel>Tổng số hộ</StatLabel><StatNumber>{preview.summary.householdCount}</StatNumber></Stat>
            <Stat><StatLabel>Xe máy</StatLabel><StatNumber>{preview.summary.motorbikeCount}</StatNumber></Stat>
            <Stat><StatLabel>Ô tô</StatLabel><StatNumber>{preview.summary.carCount}</StatNumber></Stat>
            <Stat><StatLabel>Tổng tính theo đơn giá hiện hành</StatLabel><StatNumber>{formatMoney(preview.summary.totalAmount)}</StatNumber></Stat>
          </SimpleGrid>
          <SimpleGrid columns={{ base: 1, md: 2 }} spacing={3} mb={4}>
            {states.map(({ label, rate, message }) => <Box key={rate.feeTypeCode} borderWidth="1px" borderRadius="md" p={3}>
              <Text fontWeight="semibold">{label} · {formatMoney(rate.unitPrice)}/xe/tháng</Text>
              {rate.campaignStatus && <EnumBadge value={rate.campaignStatus} />}
              <Text fontSize="sm">{message}</Text>
            </Box>)}
          </SimpleGrid>
          {preview.households.length > 0 && (
            <Box>
              <Flex gap={3} wrap="wrap" mb={4}>
                <FormControl maxW="18rem">
                  <FormLabel htmlFor="parking-fee-search">Tìm theo mã hộ hoặc căn hộ</FormLabel>
                  <Input id="parking-fee-search" value={search}
                    onChange={(event) => { setSearch(event.target.value); setPage(0); }} />
                </FormControl>
                <FormControl maxW="14rem">
                  <FormLabel htmlFor="parking-fee-type">Loại phương tiện</FormLabel>
                  <Select id="parking-fee-type" value={type}
                    onChange={(event) => { setType(event.target.value); setPage(0); }}>
                    <option value="">Tất cả</option>
                    <option value="motorbikeCount">Có xe máy</option>
                    <option value="carCount">Có ô tô</option>
                  </Select>
                </FormControl>
              </Flex>
              <TableContainer>
                <Table size="sm" aria-label="Chi tiết phí gửi xe theo hộ">
                  <Thead><Tr>
                    <Th>Mã hộ</Th><Th>Căn hộ</Th><Th isNumeric>Xe máy</Th><Th isNumeric>Phí xe máy</Th>
                    <Th isNumeric>Ô tô</Th><Th isNumeric>Phí ô tô</Th><Th isNumeric>Tổng tiền</Th>
                  </Tr></Thead>
                  <Tbody>
                    {households.slice(page * pageSize, (page + 1) * pageSize).map((row) => (
                      <Tr key={row.householdId}>
                        <Td>{row.householdCode}</Td><Td>{row.apartmentNumber}</Td>
                        <Td isNumeric>{row.motorbikeCount}</Td>
                        <ParkingBillAmount amount={row.motorbikeAmount} bill={row.motorbikeBill} />
                        <Td isNumeric>{row.carCount}</Td>
                        <ParkingBillAmount amount={row.carAmount} bill={row.carBill} />
                        <Td isNumeric>{formatMoney(row.totalAmount)}</Td>
                      </Tr>
                    ))}
                    {households.length === 0 && <Tr><Td colSpan={7}>Không tìm thấy hộ phù hợp.</Td></Tr>}
                  </Tbody>
                </Table>
              </TableContainer>
              <Pagination listing={listing} onPage={setPage} count />
            </Box>
          )}
        </>
      )}
    </Card>
  );
}
