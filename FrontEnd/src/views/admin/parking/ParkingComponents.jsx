import {
  Alert, AlertIcon, Badge, Box, Button, Flex, Select, Spinner, Table, TableContainer, Tbody, Td, Text, Th, Thead, Tr,
} from '@chakra-ui/react';
import Card from 'components/card/Card';

export function Options({ values }) {
  return Object.entries(values).map(([key, value]) => <option key={key} value={key}>{value.label || value}</option>);
}

export function StatusBadge({ values, value }) {
  return <Badge colorScheme={values[value].color}>{values[value].label}</Badge>;
}

export function LoadError({ error, retry }) {
  return error && <Alert status="error" my={2}><AlertIcon />{error}
    {retry && <Button size="sm" ml="auto" onClick={retry}>Thử lại</Button>}
  </Alert>;
}

export function Pagination({ listing, onPage, count = false }) {
  if (!listing) return null;
  return <Flex mt={3} justify="space-between" align="center" gap={3} wrap="wrap">
    {count && <Text fontSize="sm">{listing.totalElements} kết quả</Text>}
    {listing.totalPages > 1 && <Flex align="center" gap={2}>
      <Button size="sm" isDisabled={listing.page === 0} onClick={() => onPage(listing.page - 1)}>Trước</Button>
      <Text fontSize="sm">Trang {listing.page + 1} / {listing.totalPages}</Text>
      <Button size="sm" isDisabled={listing.page + 1 >= listing.totalPages} onClick={() => onPage(listing.page + 1)}>Sau</Button>
    </Flex>}
  </Flex>;
}

export function ParkingList({ filters, onApply, onReset, onCreate, createLabel, bulkAction, result, onPage, headers, children }) {
  return <Card p={{ base: 4, md: 6 }}>
    <Box as="form" onSubmit={onApply} mb={4}>
      {filters}
      <Flex mt={4} gap={2} wrap="wrap">
        <Button colorScheme="blue" type="submit">Áp dụng bộ lọc</Button>
        <Button variant="ghost" onClick={onReset}>Đặt lại</Button>
        <Button variant="brand" ml="auto" onClick={onCreate}>{createLabel}</Button>
        {bulkAction}
      </Flex>
    </Box>
    <LoadError error={result.error} retry={result.reload} />
    {result.loading && <Flex justify="center" py={8}><Spinner label="Đang tải danh sách" /></Flex>}
    {result.data && <>
      <TableContainer>
        <Table size="sm">
          <Thead><Tr>{headers.map((header) => <Th key={header}>{header}</Th>)}</Tr></Thead>
          <Tbody>
            {children}
            {!result.data.items.length && <Tr><Td colSpan={headers.length} textAlign="center" py={6}>Không tìm thấy kết quả.</Td></Tr>}
          </Tbody>
        </Table>
      </TableContainer>
      <Pagination listing={result.data} onPage={onPage} count />
    </>}
  </Card>;
}

export function PageSelect({ name, listing, selected, onSelect, renderOption, disabled }) {
  const options = listing?.items || [];
  const candidates = selected && !options.some((item) => item.id === selected.id) ? [selected, ...options] : options;
  return <Select name={name} placeholder="Chọn một mục" value={selected?.id || ''}
    onChange={(event) => onSelect(candidates.find(({ id }) => id === event.target.value))}
    isDisabled={disabled}>
    {candidates.map((option) => <option key={option.id} value={option.id}>{renderOption(option)}</option>)}
  </Select>;
}

export function DetailField({ label, children }) {
  return <Box><Text fontSize="sm" fontWeight="semibold">{label}</Text><Text as="div">{children}</Text></Box>;
}
