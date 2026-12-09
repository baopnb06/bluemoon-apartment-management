import {
  Alert, AlertIcon, Badge, Box, Button, Flex, FormControl, FormLabel, Heading, Input,
  Select, SimpleGrid, Spinner, Stat, StatLabel, StatNumber, Table, TableContainer,
  Tbody, Td, Text, Th, Thead, Tr,
} from '@chakra-ui/react';
import { useState } from 'react';
import Card from 'components/card/Card';
import api from 'services/apiConfig';
import { ConfirmIssuance, IssuanceFeedback } from '../components/IssuanceFeedback';
import { businessToday, errorMessage } from '../vehicles/vehicleDisplay';
import { LoadError, Pagination } from './ParkingComponents';
import { useParkingQuery, withQuery } from './parkingDisplay';

const feeEndpoint = '/admin/parking-fees';
const vnd = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' });
const months = Array.from({ length: 12 }, (_, index) => String(index + 1).padStart(2, '0'));
const pageSize = 20;
const formatMoney = (amount) => vnd.format(window.BigInt(amount));

function ParkingBillAmount({ amount, bill }) {
  return (
    <Td isNumeric>
      {formatMoney(amount)}
      {bill && (
        <Text fontSize="xs">
          <Badge colorScheme={bill.status === 'PAID' ? 'green' : 'blue'}>
            {bill.status === 'PAID' ? 'Đã thanh toán' : 'Đã phát hành'}
          </Badge>
          {' '}{formatMoney(bill.amountDue)}
        </Text>
      )}
    </Td>
  );
}

export default function ParkingFees() {
  const [period, setPeriod] = useState(() => {
    const [year, month] = businessToday().split('-');
    return { month, year };
  });
  const [requestedMonth, setRequestedMonth] = useState('');
  const [search, setSearch] = useState('');
  const [type, setType] = useState('');
  const [page, setPage] = useState(0);
  const [confirmation, setConfirmation] = useState(null);
  const [issuing, setIssuing] = useState(false);
  const [feedback, setFeedback] = useState(null);
  const result = useParkingQuery(requestedMonth && withQuery(feeEndpoint + '/preview', { month: requestedMonth }));
  const preview = result.data;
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
        <Button variant="brand" isDisabled={!preview?.issuance.enabled || issuing}
          onClick={() => setConfirmation(preview)} aria-describedby="parking-fee-issuance-reason">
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
            Xử lý phí gửi xe kỳ {confirmation.month} cho toàn bộ {confirmation.summary.householdCount} hộ
            trong kết quả tính phí. Tổng theo preview {formatMoney(confirmation.summary.totalAmount)}.
            {' '}Các khoản chưa đủ điều kiện sẽ bị từ chối.
          </Text>
        )}
      </ConfirmIssuance>
      <LoadError error={result.error} retry={result.reload} />
      {result.loading && <Flex justify="center" py={8}><Spinner label="Đang tính phí gửi xe" /></Flex>}
      {preview && (
        <>
          <Alert status="success" mt={4} role="status">
            <AlertIcon />Tính theo xe đăng ký còn hiệu lực vào ngày chốt {preview.cutoffDate} theo giờ Việt Nam.
          </Alert>
          <SimpleGrid columns={{ base: 2, md: 4 }} spacing={4} my={5}>
            <Stat><StatLabel>Tổng số hộ</StatLabel><StatNumber>{preview.summary.householdCount}</StatNumber></Stat>
            <Stat><StatLabel>Xe máy</StatLabel><StatNumber>{preview.summary.motorbikeCount}</StatNumber></Stat>
            <Stat><StatLabel>Ô tô</StatLabel><StatNumber>{preview.summary.carCount}</StatNumber></Stat>
            <Stat><StatLabel>Tổng tiền</StatLabel><StatNumber>{formatMoney(preview.summary.totalAmount)}</StatNumber></Stat>
          </SimpleGrid>
          <Text fontSize="sm" mb={4}>
            Đơn giá xe máy {formatMoney(preview.motorbikeRate.unitPrice)}/xe/tháng ·
            {' '}Ô tô {formatMoney(preview.carRate.unitPrice)}/xe/tháng
          </Text>
          <Text fontSize="sm" mb={4}>
            Đợt thu xe máy {preview.motorbikeRate.campaignStatus || 'chưa có'} ·
            {' '}Đợt thu ô tô {preview.carRate.campaignStatus || 'chưa có'}
          </Text>
          {preview.households.length === 0 ? (
            <Text>Không có phương tiện đủ điều kiện trong kỳ này.</Text>
          ) : (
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
