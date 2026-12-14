import {
  Badge, Box, Button, Checkbox, Flex, FormControl, FormLabel, Heading, Input, Select, SimpleGrid, Spinner,
  Stat, StatLabel, StatNumber, Table, TableContainer, Tbody, Td, Text, Th, Thead, Tr, useToast,
} from '@/bluemoon/ui';
import { useEffect, useRef, useState } from 'react';
import Card from '@/bluemoon/components/card/Card';
import SearchableHouseholdInput from '@/bluemoon/components/fields/SearchableHouseholdInput';
import api from '@/bluemoon/api';
import { ConfirmIssuance, IssuanceFeedback } from '@/bluemoon/views/admin/components/IssuanceFeedback';
import { LoadError, Pagination } from '@/bluemoon/views/admin/parking/ParkingComponents';
import { useParkingQuery as useQuery, withQuery } from '@/bluemoon/views/admin/parking/parkingDisplay';
import { errorMessage } from '@/bluemoon/views/admin/vehicles/vehicleDisplay';
import UtilityChargeDialog from '@/bluemoon/views/admin/utilities/UtilityChargeDialog';
import { businessNow, endpoint, feeTypes, formatAmount, householdLabel } from '@/bluemoon/views/admin/utilities/utilityDisplay';

function HouseholdTotals({ households }) {
  const [page, setPage] = useState(0);
  const pageSize = 20;
  return (
    <Box as="details" mt={3}>
      <Box as="summary" cursor="pointer">Tổng chi theo hộ ({households.length})</Box>
      {households.length > 0 && (
        <>
          <TableContainer>
            <Table size="sm" aria-label="Tổng chi theo hộ">
              <Thead><Tr><Th>Hộ / căn hộ</Th><Th isNumeric>Số khoản</Th><Th isNumeric>Tổng tiền</Th></Tr></Thead>
              <Tbody>
                {households.slice(page * pageSize, (page + 1) * pageSize).map((household) => (
                  <Tr key={household.householdId}>
                    <Td>{householdLabel(household)}</Td><Td isNumeric>{household.chargeCount}</Td>
                    <Td isNumeric>{formatAmount(household.amount)}</Td>
                  </Tr>
                ))}
              </Tbody>
            </Table>
          </TableContainer>
          <Pagination listing={{ page, totalPages: Math.ceil(households.length / pageSize) }} onPage={setPage} />
        </>
      )}
    </Box>
  );
}

export default function AdminUtilities() {
  const [filters, setFilters] = useState(() => ({
    month: businessNow().slice(0, 7), householdId: '', feeTypeCode: '', issued: '', q: '',
  }));
  const [applied, setApplied] = useState(filters);
  const [page, setPage] = useState(0);
  const [editor, setEditor] = useState(null);
  const [selectedIds, setSelectedIds] = useState([]);
  const [confirmation, setConfirmation] = useState(null);
  const [issuing, setIssuing] = useState(false);
  const [feedback, setFeedback] = useState(null);
  const toast = useToast();
  const households = useQuery(endpoint + '/households');
  const listing = useQuery(withQuery(endpoint, { ...applied, page }));
  const summary = useQuery(withQuery(endpoint + '/summary', applied));
  const issueInFlight = useRef(false);
  const eligible = listing.data?.items.filter((charge) => !charge.issued && charge.issuanceCampaignId) || [];
  const selected = eligible.filter((charge) => selectedIds.includes(charge.id));
  const selectedTotal = selected.reduce((total, charge) => total + window.BigInt(charge.reportedAmount), 0n);

  useEffect(() => { setSelectedIds([]); }, [listing.data]);

  function changeFilter({ target: { name, value } }) {
    setFilters((current) => ({ ...current, [name]: value }));
  }

  function applyFilters(event) {
    event.preventDefault();
    setApplied(filters);
    changePage(0);
    setFeedback(null);
  }

  function changePage(nextPage) {
    setPage(nextPage);
    setSelectedIds([]);
  }

  function saved(message) {
    setEditor(null);
    changePage(0);
    listing.reload();
    summary.reload();
    toast({ title: message, status: 'success', isClosable: true });
  }

  async function issue() {
    if (!confirmation?.length || issueInFlight.current) return;
    issueInFlight.current = true;
    setIssuing(true);
    const result = { created: 0, existing: 0, rejected: 0, unknown: 0, details: [] };
    try {
      const { data } = await api.post(`${endpoint}/issue-batch`, { items: confirmation.map((charge) => ({
        id: charge.id, campaignId: charge.issuanceCampaignId, expectedAmount: charge.reportedAmount,
      })) });
      const byId = new Map(data.map((item) => [item.id, item]));
      for (const charge of confirmation) {
        const item = byId.get(charge.id);
        if (item?.outcome === 'CREATED') result.created++;
        else if (item?.outcome === 'EXISTING') result.existing++;
        else if (item?.outcome === 'REJECTED') result.rejected++;
        else result.unknown++;
        if (item?.billId) {
          result.details.push(`${householdLabel(charge)} · ${feeTypes[charge.feeTypeCode]} · Khoản thu #${item.billId}`);
        } else {
          result.details.push(`${householdLabel(charge)} · ${feeTypes[charge.feeTypeCode]} · ${item?.message || 'Chưa xác minh được kết quả.'}`);
        }
      }
      setFeedback(result);
    } catch (error) {
      const status = error.response?.status;
      result[status >= 400 && status < 500 ? 'rejected' : 'unknown'] = confirmation.length;
      result.details.push(errorMessage(error));
      setFeedback(result);
    } finally {
      issueInFlight.current = false;
      setIssuing(false);
      setConfirmation(null);
      setSelectedIds([]);
      listing.reload();
      summary.reload();
    }
  }

  return (
    <Box pt={{ base: '130px', md: '80px' }}>
      <Card p={{ base: 4, md: 6 }}>
        <Flex justify="space-between" align="center" gap={3} wrap="wrap" mb={4}>
          <Heading as="h2" size="md">Quản lý chi phí điện, nước và Internet</Heading>
          <Flex gap={2} wrap="wrap">
            <Button colorScheme="blue" isDisabled={!households.data} onClick={() => setEditor({})}>Thêm khoản chi</Button>
            <Button variant="brand" bg="brand.500" _hover={{ bg: 'brand.500' }} _disabled={{ opacity: 1, bg: 'brand.500', cursor: 'not-allowed' }}
              isDisabled={!selected.length || listing.loading || issuing}
              onClick={() => setConfirmation(selected)} aria-describedby="utility-issuance-reason">
              Phát hành khoản thu đã chọn
            </Button>
          </Flex>
        </Flex>
        <Text id="utility-issuance-reason" fontSize="sm" color="gray.500" mb={4}>
          Chọn trong trang hiện tại theo bộ lọc đang áp dụng. Đã chọn {selected.length} khoản · {formatAmount(selectedTotal)}.
          {summary.data?.issuance.reason && <><br />{summary.data.issuance.reason}</>}
        </Text>
        <IssuanceFeedback result={feedback} />
        <LoadError error={households.error} retry={households.reload} />
        <Box as="form" onSubmit={applyFilters}>
          <SimpleGrid columns={{ base: 1, md: 2, xl: 5 }} spacing={3}>
            <FormControl>
              <FormLabel htmlFor="utility-filter-month">Tháng</FormLabel>
              <Input id="utility-filter-month" name="month" type="month" min="1000-01" max="9999-12"
                value={filters.month} onChange={changeFilter} />
            </FormControl>
            <SearchableHouseholdInput id="utility-filter-household" label="Hộ gia đình" value={filters.householdId}
              options={households.data || []} placeholder="Tất cả hộ gia đình" isDisabled={!households.data}
              onChange={(householdId) => setFilters((current) => ({ ...current, householdId }))} />
            <FormControl>
              <FormLabel htmlFor="utility-filter-type">Loại phí</FormLabel>
              <Select id="utility-filter-type" name="feeTypeCode" placeholder="Tất cả"
                value={filters.feeTypeCode} onChange={changeFilter}>
                {Object.entries(feeTypes).map(([code, label]) => <option key={code} value={code}>{label}</option>)}
              </Select>
            </FormControl>
            <FormControl>
              <FormLabel htmlFor="utility-filter-issued">Phát hành</FormLabel>
              <Select id="utility-filter-issued" name="issued" placeholder="Tất cả"
                value={filters.issued} onChange={changeFilter}>
                <option value="false">Chưa phát hành</option>
                <option value="true">Đã phát hành</option>
              </Select>
            </FormControl>
            <FormControl>
              <FormLabel htmlFor="utility-filter-query">Tìm kiếm</FormLabel>
              <Input id="utility-filter-query" name="q" maxLength={120} placeholder="Hộ, căn, nhà cung cấp, mã thông báo"
                value={filters.q} onChange={changeFilter} />
            </FormControl>
          </SimpleGrid>
          <Button mt={3} size="sm" type="submit" colorScheme="blue">Áp dụng bộ lọc</Button>
        </Box>
        <LoadError error={summary.error} retry={summary.reload} />
        {summary.loading && <Spinner mt={4} label="Đang tải thống kê" />}
        {summary.data && (
          <Box my={5}>
            <SimpleGrid columns={{ base: 2, md: 4 }} spacing={3}>
              <Stat><StatLabel>Tổng chi phí</StatLabel><StatNumber>{formatAmount(summary.data.totalAmount)}</StatNumber>
                <Text fontSize="sm">{summary.data.householdCount} hộ · {summary.data.chargeCount} khoản</Text>
              </Stat>
              {summary.data.byType.map((type) => (
                <Stat key={type.feeTypeCode}>
                  <StatLabel>{feeTypes[type.feeTypeCode]}</StatLabel><StatNumber>{formatAmount(type.amount)}</StatNumber>
                </Stat>
              ))}
            </SimpleGrid>
            <HouseholdTotals households={summary.data.byHousehold} />
          </Box>
        )}
        <LoadError error={listing.error} retry={listing.reload} />
        {listing.loading && <Flex justify="center" py={8}><Spinner label="Đang tải khoản chi" /></Flex>}
        {listing.data && (
          <>
            <TableContainer>
              <Table size="sm" aria-label="Danh sách chi phí tiện ích">
                <Thead><Tr><Th><Checkbox aria-label="Chọn tất cả khoản đủ điều kiện trên trang này" colorScheme="blue"
                  isDisabled={!eligible.length || listing.loading || issuing}
                  isChecked={eligible.length > 0 && selected.length === eligible.length}
                  isIndeterminate={selected.length > 0 && selected.length < eligible.length}
                  onChange={(event) => setSelectedIds(event.target.checked ? eligible.map((charge) => charge.id) : [])} /></Th><Th>Tháng</Th><Th>Hộ / căn hộ</Th><Th>Loại</Th><Th>Thông báo</Th><Th isNumeric>Số tiền</Th>
                  <Th>Phát hành</Th><Th>Thao tác</Th></Tr></Thead>
                <Tbody>
                  {listing.data.items.map((charge) => (
                    <Tr key={charge.id}>
                      <Td>
                        <Checkbox colorScheme="blue" aria-label={`Chọn ${feeTypes[charge.feeTypeCode]} · ${householdLabel(charge)}`}
                          isDisabled={charge.issued || !charge.issuanceCampaignId || listing.loading || issuing}
                          isChecked={selectedIds.includes(charge.id) && Boolean(charge.issuanceCampaignId)}
                          onChange={({ target }) => setSelectedIds((ids) => target.checked
                            ? [...ids, charge.id] : ids.filter((id) => id !== charge.id))} />
                      </Td>
                      <Td>{charge.billingMonth}</Td><Td>{householdLabel(charge)}</Td><Td>{feeTypes[charge.feeTypeCode]}</Td>
                      <Td><Text>{charge.providerNoticeRef || '—'}</Text>
                        <Text fontSize="xs" color="gray.500">{charge.providerName || '—'}</Text></Td>
                      <Td isNumeric>{formatAmount(charge.reportedAmount)}</Td>
                      <Td>
                        <Badge colorScheme={charge.issued ? 'green' : 'gray'}>
                          {charge.issued ? 'Đã phát hành' : 'Chưa phát hành'}
                        </Badge>
                        {charge.billId && <Text fontSize="xs">Khoản thu #{charge.billId}</Text>}
                        {!charge.issued && !charge.issuanceCampaignId && <Text fontSize="xs">Hãy tạo đợt thu đang mở cùng loại và kỳ.</Text>}
                      </Td>
                      <Td><Button size="sm" variant="outline" onClick={() => setEditor({ charge })}>
                        {charge.issued ? 'Chi tiết' : 'Xem và sửa'}</Button></Td>
                    </Tr>
                  ))}
                  {listing.data.items.length === 0 && <Tr><Td colSpan={8} textAlign="center" py={6}>Không tìm thấy khoản chi.</Td></Tr>}
                </Tbody>
              </Table>
            </TableContainer>
            <Pagination listing={listing.data} onPage={changePage} count />
          </>
        )}
      </Card>
      <ConfirmIssuance isOpen={Boolean(confirmation)} busy={issuing}
        onClose={() => setConfirmation(null)} onConfirm={issue}>
        {confirmation && (
          <Text>
            Phát hành {confirmation.length} khoản chi đã chọn với tổng số tiền
            {' '}{formatAmount(confirmation.reduce((total, charge) => total + window.BigInt(charge.reportedAmount), 0n))}.
          </Text>
        )}
      </ConfirmIssuance>
      {editor && <UtilityChargeDialog charge={editor.charge} month={applied.month || businessNow().slice(0, 7)}
        households={households.data || []} onClose={() => setEditor(null)} onSaved={saved} />}
    </Box>
  );
}
