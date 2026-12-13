import {
  Alert, AlertIcon, Badge, Box, Button, Flex, FormControl, FormLabel, Heading, Input,
  Select, SimpleGrid, Spinner, Table, TableContainer, Tbody, Td, Text, Th, Thead, Tr,
  useToast,
} from '@/bluemoon/ui';
import { useEffect, useState } from 'react';
import Card from '@/bluemoon/components/card/Card';
import api from '@/bluemoon/api';
import HouseholdCreateDialog from '@/bluemoon/views/admin/households/HouseholdCreateDialog';
import HouseholdDetailDialog from '@/bluemoon/views/admin/households/HouseholdDetailDialog';
import { apartmentLabel, endpoint, errorMessage, formatDate, statuses } from '@/bluemoon/views/admin/households/householdDisplay';

const emptyFilters = { query: '', apartmentId: '', status: '' };

export default function AdminHouseholds() {
  const [filters, setFilters] = useState(emptyFilters);
  const [query, setQuery] = useState({ page: 0 });
  const [listing, setListing] = useState(null);
  const [apartments, setApartments] = useState([]);
  const [residents, setResidents] = useState([]);
  const [optionError, setOptionError] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);
  const [revision, setRevision] = useState(0);
  const [createOpen, setCreateOpen] = useState(false);
  const [selectedId, setSelectedId] = useState(null);
  const toast = useToast();

  useEffect(() => {
    const controller = new AbortController();
    setOptionError('');
    Promise.all([
      api.get(`${endpoint}/apartments`, { signal: controller.signal }),
      api.get(`${endpoint}/residents`, { signal: controller.signal }),
    ])
      .then(([aptResp, resResp]) => {
        setApartments(aptResp.data);
        setResidents(resResp.data);
      })
      .catch((err) => {
        if (!controller.signal.aborted) setOptionError(errorMessage(err));
      });
    return () => controller.abort();
  }, [revision]);

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    setError('');
    api.get(endpoint, { params: query, signal: controller.signal })
      .then(({ data }) => setListing(data))
      .catch((err) => {
        if (!controller.signal.aborted) setError(errorMessage(err));
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [query, revision]);

  function applyFilters(event) {
    event.preventDefault();
    const selected = Object.entries(filters).filter(([, value]) => value.trim());
    setQuery({ ...Object.fromEntries(selected), page: 0 });
  }

  function handleSaved(message, closeCreate = false) {
    if (closeCreate) setCreateOpen(false);
    setRevision((current) => current + 1);
    toast({ title: message, status: 'success', isClosable: true });
  }

  function handleResidentCreated(resident) {
    setResidents((current) => [resident, ...current.filter((item) => item.id !== resident.id)]);
    setRevision((current) => current + 1);
  }

  return (
    <Box pt={{ base: '130px', md: '80px' }}>
      <Card p={{ base: 4, md: 6 }}>
        <Flex justify="space-between" align="center" gap={4} wrap="wrap" mb={5}>
          <Heading as="h2" size="md">Quản lý hộ gia đình</Heading>
          <Button variant="brand" onClick={() => setCreateOpen(true)}>Tạo hộ gia đình</Button>
        </Flex>

        <Box as="form" onSubmit={applyFilters} mb={5}>
          <SimpleGrid columns={{ base: 1, sm: 3 }} spacing={3}>
            <FormControl>
              <FormLabel htmlFor="filter-household-query">Tìm kiếm</FormLabel>
              <Input id="filter-household-query" placeholder="Mã hộ, số căn hộ, SĐT, tên thành viên"
                value={filters.query}
                onChange={(e) => setFilters({ ...filters, query: e.target.value })} />
            </FormControl>
            <FormControl>
              <FormLabel htmlFor="filter-household-apartment">Căn hộ</FormLabel>
              <Select id="filter-household-apartment" placeholder="Tất cả" value={filters.apartmentId}
                onChange={(e) => setFilters({ ...filters, apartmentId: e.target.value })}>
                {apartments.map((apartment) => (
                  <option key={apartment.id} value={apartment.id}>{apartmentLabel(apartment)}</option>
                ))}
              </Select>
            </FormControl>
            <FormControl>
              <FormLabel htmlFor="filter-household-status">Trạng thái</FormLabel>
              <Select id="filter-household-status" placeholder="Tất cả" value={filters.status}
                onChange={(e) => setFilters({ ...filters, status: e.target.value })}>
                {Object.entries(statuses).map(([key, item]) => (
                  <option key={key} value={key}>{item.label}</option>
                ))}
              </Select>
            </FormControl>
          </SimpleGrid>
          <Flex mt={3} gap={2}>
            <Button type="submit" colorScheme="blue">Áp dụng bộ lọc</Button>
            <Button variant="ghost" onClick={() => { setFilters(emptyFilters); setQuery({ page: 0 }); }}>Đặt lại</Button>
          </Flex>
        </Box>

        {optionError && (
          <Alert status="error" mb={3}><AlertIcon />Không tải được danh mục căn hộ/cư dân. {optionError}
            <Button size="sm" ml="auto" onClick={() => setRevision((c) => c + 1)}>Thử lại</Button>
          </Alert>
        )}

        {loading && <Flex justify="center" py={8}><Spinner label="Đang tải danh sách hộ" /></Flex>}
        {!loading && error && (
          <Alert status="error"><AlertIcon />{error}
            <Button size="sm" ml="auto" onClick={() => setRevision((c) => c + 1)}>Thử lại</Button>
          </Alert>
        )}

        {!loading && !error && listing && (
          <>
            <TableContainer overflowX="auto" w="100%">
              <Table size="sm" minW="1000px">
                <Thead>
                  <Tr>
                    <Th>Mã hộ</Th>
                    <Th>Căn hộ</Th>
                    <Th>Chủ hộ</Th>
                    <Th>Thành viên</Th>
                    <Th>SĐT liên hệ</Th>
                    <Th>Từ ngày</Th>
                    <Th>Đến trước ngày</Th>
                    <Th>Trạng thái</Th>
                    <Th>Thao tác</Th>
                  </Tr>
                </Thead>
                <Tbody>
                  {listing.items.map((item) => (
                    <Tr key={item.id}>
                      <Td fontWeight="semibold">{item.householdCode}</Td>
                      <Td>{item.apartmentNumber}</Td>
                      <Td>{item.headFullName || '—'}</Td>
                      <Td>{item.activeMemberCount} / {item.totalMemberCount}</Td>
                      <Td>{item.contactPhone || '—'}</Td>
                      <Td>{formatDate(item.startDate)}</Td>
                      <Td>{formatDate(item.endDate)}</Td>
                      <Td>
                        <Badge colorScheme={statuses[item.status].color}>{statuses[item.status].label}</Badge>
                      </Td>
                      <Td>
                        <Button size="xs" variant="outline" onClick={() => setSelectedId(item.id)}>Chi tiết</Button>
                      </Td>
                    </Tr>
                  ))}
                  {!listing.items.length && (
                    <Tr><Td colSpan={9} textAlign="center" py={6}>Chưa có hộ gia đình phù hợp.</Td></Tr>
                  )}
                </Tbody>
              </Table>
            </TableContainer>

            <Flex justify="space-between" align="center" wrap="wrap" gap={2} mt={4}>
              <Text fontSize="sm">{listing.totalElements} hộ gia đình</Text>
              {listing.totalPages > 1 && (
                <Flex align="center" gap={3}>
                  <Button size="sm" isDisabled={listing.page === 0}
                    onClick={() => setQuery({ ...query, page: listing.page - 1 })}>Trước</Button>
                  <Text fontSize="sm">Trang {listing.page + 1} / {listing.totalPages}</Text>
                  <Button size="sm" isDisabled={listing.page + 1 >= listing.totalPages}
                    onClick={() => setQuery({ ...query, page: listing.page + 1 })}>Sau</Button>
                </Flex>
              )}
            </Flex>
          </>
        )}
      </Card>

      {createOpen && (
        <HouseholdCreateDialog
          apartments={apartments}
          residents={residents}
          onResidentCreated={handleResidentCreated}
          onClose={() => setCreateOpen(false)}
          onSaved={(msg) => handleSaved(msg, true)}
        />
      )}

      {selectedId && (
        <HouseholdDetailDialog
          id={selectedId}
          residents={residents}
          onResidentCreated={handleResidentCreated}
          onClose={() => setSelectedId(null)}
          onSaved={(msg) => handleSaved(msg, false)}
        />
      )}
    </Box>
  );
}
