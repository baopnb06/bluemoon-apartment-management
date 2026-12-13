import {
  Alert, AlertIcon, Badge, Box, Button, Flex, FormControl, FormLabel, Heading, Input,
  Select, SimpleGrid, Spinner, Table, TableContainer, Tbody, Td, Text, Th, Thead, Tr,
  useToast,
} from '@/bluemoon/ui';
import { useEffect, useState } from 'react';
import Card from '@/bluemoon/components/card/Card';
import api from '@/bluemoon/api';
import VehicleDialog from '@/bluemoon/views/admin/vehicles/VehicleDialog';
import SearchableHouseholdInput from '@/bluemoon/components/fields/SearchableHouseholdInput';
import { endpoint, errorMessage, householdLabel, statuses, types, formatDate } from '@/bluemoon/views/admin/vehicles/vehicleDisplay';
import BulkVehicleDialog from '@/bluemoon/views/admin/vehicles/BulkVehicleDialog';

const emptyFilters = { licensePlate: '', vehicleType: '', householdId: '', status: '' };

export default function AdminVehicles() {
  const [filters, setFilters] = useState(emptyFilters);
  const [query, setQuery] = useState({ page: 0 });
  const [listing, setListing] = useState(null);
  const [households, setHouseholds] = useState([]);
  const [householdError, setHouseholdError] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);
  const [revision, setRevision] = useState(0);
  const [dialog, setDialog] = useState(null);
  const [bulk, setBulk] = useState(false);
  const toast = useToast();

  useEffect(() => {
    const controller = new AbortController();
    setHouseholdError('');
    api.get(endpoint + '/households', { signal: controller.signal })
      .then(({ data }) => setHouseholds(data))
      .catch((err) => {
        if (!controller.signal.aborted) setHouseholdError(errorMessage(err));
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

  function saved(message) {
    setDialog(null);
    setQuery((current) => ({ ...current, page: 0 }));
    setRevision((current) => current + 1);
    toast({ title: message, status: 'success', isClosable: true });
  }

  const filterChange = (event) => {
    const { name, value } = event.target;
    setFilters((current) => ({ ...current, [name]: value }));
  };
  const householdNames = new Map(households.map((household) => [household.id, householdLabel(household)]));

  return (
    <Box pt={{ base: '130px', md: '80px' }}>
      <Card p={{ base: 4, md: 6 }}>
        <Flex justify="space-between" align="center" gap={4} wrap="wrap" mb={5}>
          <Heading as="h2" size="md">Danh sách đăng ký</Heading>
          <Flex gap={2} wrap="wrap">
            <Button variant="brand" onClick={() => setDialog({})}>Đăng ký phương tiện</Button>
            <Button variant="outline" onClick={() => setBulk(true)}>Đăng ký nhiều phương tiện</Button>
          </Flex>
        </Flex>
        <Box as="form" onSubmit={applyFilters} mb={5}>
          <SimpleGrid columns={{ base: 1, sm: 2, xl: 4 }} spacing={3}>
            <FormControl>
              <FormLabel htmlFor="filter-plate">Biển số</FormLabel>
              <Input id="filter-plate" name="licensePlate" value={filters.licensePlate} onChange={filterChange} />
            </FormControl>
            <FormControl>
              <FormLabel htmlFor="filter-type">Loại xe</FormLabel>
              <Select id="filter-type" name="vehicleType" placeholder="Tất cả" value={filters.vehicleType} onChange={filterChange}>
                {Object.entries(types).map(([key, label]) => <option key={key} value={key}>{label}</option>)}
              </Select>
            </FormControl>
            <SearchableHouseholdInput id="filter-household" label="Hộ" value={filters.householdId} options={households}
              placeholder="Tất cả hộ" onChange={(householdId) => setFilters((current) => ({ ...current, householdId }))} />
            <FormControl>
              <FormLabel htmlFor="filter-status">Trạng thái</FormLabel>
              <Select id="filter-status" name="status" placeholder="Tất cả" value={filters.status} onChange={filterChange}>
                {Object.entries(statuses).map(([key, status]) => <option key={key} value={key}>{status.label}</option>)}
              </Select>
            </FormControl>
          </SimpleGrid>
          <Flex mt={3} gap={2}>
            <Button type="submit" colorScheme="blue">Áp dụng bộ lọc</Button>
            <Button variant="ghost" onClick={() => { setFilters(emptyFilters); setQuery({ page: 0 }); }}>Đặt lại</Button>
          </Flex>
        </Box>
        {householdError && <Alert status="error" mb={3}><AlertIcon />Không tải được danh sách hộ. {householdError}
          <Button size="sm" ml="auto" onClick={() => setRevision((current) => current + 1)}>Thử lại</Button>
        </Alert>}
        {loading && <Flex justify="center" py={8}><Spinner label="Đang tải danh sách" /></Flex>}
        {!loading && error && (
          <Alert status="error"><AlertIcon />{error}
            <Button size="sm" ml="auto" onClick={() => setRevision((current) => current + 1)}>Thử lại</Button>
          </Alert>
        )}
        {!loading && !error && listing && (
          <>
            <TableContainer>
              <Table size="sm">
                <Thead><Tr>
                  <Th>Biển số</Th><Th>Loại xe</Th><Th>Hộ</Th><Th>Từ ngày</Th><Th>Đến trước ngày</Th><Th>Trạng thái</Th><Th>Thao tác</Th>
                </Tr></Thead>
                <Tbody>
                  {listing.items.map((vehicle) => (
                    <Tr key={vehicle.id}>
                      <Td fontWeight="semibold">{vehicle.licensePlate}</Td>
                      <Td>{types[vehicle.vehicleType]}</Td>
                      <Td>{householdNames.get(vehicle.householdId) || vehicle.householdId}</Td>
                      <Td>{formatDate(vehicle.registeredFrom)}</Td>
                      <Td>{formatDate(vehicle.registeredUntil)}</Td>
                      <Td><Badge colorScheme={statuses[vehicle.status].color}>{statuses[vehicle.status].label}</Badge></Td>
                      <Td><Button size="sm" variant="outline" onClick={() => setDialog({ id: vehicle.id })}>Chi tiết</Button></Td>
                    </Tr>
                  ))}
                  {!listing.items.length && <Tr><Td colSpan={7} textAlign="center" py={6}>Không tìm thấy phương tiện.</Td></Tr>}
                </Tbody>
              </Table>
            </TableContainer>
            <Flex justify="space-between" align="center" wrap="wrap" gap={2} mt={4}>
              <Text fontSize="sm">{listing.totalElements} đăng ký</Text>
              {listing.totalPages > 1 && (
                <Flex align="center" gap={3}>
                  <Button size="sm" isDisabled={listing.page === 0} onClick={() => setQuery({ ...query, page: listing.page - 1 })}>Trước</Button>
                  <Text fontSize="sm">Trang {listing.page + 1} / {listing.totalPages}</Text>
                  <Button size="sm" isDisabled={listing.page + 1 >= listing.totalPages} onClick={() => setQuery({ ...query, page: listing.page + 1 })}>Sau</Button>
                </Flex>
              )}
            </Flex>
          </>
        )}
      </Card>
      {dialog && <VehicleDialog id={dialog.id} households={households} onClose={() => setDialog(null)} onSaved={saved} />}
      {bulk && <BulkVehicleDialog households={households} onClose={() => setBulk(false)}
        onSaved={() => { setBulk(false); saved('Đã đăng ký lô phương tiện.'); }} />}
    </Box>
  );
}
