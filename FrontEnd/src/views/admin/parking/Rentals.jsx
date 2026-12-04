import {
  Button, FormControl, FormLabel, Input, Select, SimpleGrid, Td, Tr,
} from '@chakra-ui/react';
import { useState } from 'react';
import { businessToday, formatDate, householdLabel } from '../vehicles/vehicleDisplay';
import { LoadError, Options, ParkingList, StatusBadge } from './ParkingComponents';
import RentalCreateDialog from './RentalCreateDialog';
import RentalDetailDialog from './RentalDetailDialog';
import { householdsEndpoint, rentalPeriod, rentalsEndpoint, rentalStatuses, useParkingQuery, withQuery } from './parkingDisplay';

const emptyFilters = { q: '', householdId: '', status: '' };

export default function Rentals() {
  const [filters, setFilters] = useState(emptyFilters);
  const [query, setQuery] = useState({ page: 0 });
  const [dialog, setDialog] = useState(null);
  const result = useParkingQuery(withQuery(rentalsEndpoint, query));
  const households = useParkingQuery(householdsEndpoint);
  const today = businessToday();
  const change = (event) => {
    const { name, value } = event.target;
    setFilters((current) => ({ ...current, [name]: value }));
  };
  const saved = () => {
    setDialog(null);
    setQuery((current) => ({ ...current, page: 0 }));
    result.reload();
  };

  return <>
    <ParkingList filters={<>
      <SimpleGrid columns={{ base: 1, sm: 2, xl: 3 }} spacing={3}>
        <FormControl><FormLabel>Tìm theo biển số, vị trí hoặc mã hộ</FormLabel>
          <Input name="q" value={filters.q} onChange={change} />
        </FormControl>
        <FormControl><FormLabel>Hộ</FormLabel>
          <Select name="householdId" placeholder="Tất cả" value={filters.householdId} onChange={change}>
            {households.data?.map((household) => <option key={household.id} value={household.id}>{householdLabel(household)}</option>)}
          </Select>
        </FormControl>
        <FormControl><FormLabel>Trạng thái hợp đồng</FormLabel>
          <Select name="status" placeholder="Tất cả" value={filters.status} onChange={change}>
            <Options values={rentalStatuses} />
          </Select>
        </FormControl>
      </SimpleGrid>
      <LoadError error={households.error} retry={households.reload} />
    </>}
    onApply={(event) => { event.preventDefault(); setQuery({ ...filters, page: 0 }); }}
    onReset={() => { setFilters(emptyFilters); setQuery({ page: 0 }); }}
    createLabel="Đặt chỗ" onCreate={() => setDialog({})} result={result}
    onPage={(page) => setQuery({ ...query, page })}
    headers={['Vị trí', 'Biển số', 'Hộ', 'Từ ngày', 'Đến trước ngày', 'Trạng thái', 'Hiệu lực', 'Thao tác']}>
      {result.data?.items.map((rental) => <Tr key={rental.id}>
        <Td>{rental.lotCode}</Td><Td fontWeight="semibold">{rental.licensePlate}</Td><Td>{rental.householdCode}</Td>
        <Td>{formatDate(rental.startsOn)}</Td><Td>{formatDate(rental.endsOn)}</Td>
        <Td><StatusBadge values={rentalStatuses} value={rental.status} /></Td><Td>{rentalPeriod(rental, today)}</Td>
        <Td><Button size="sm" variant="outline" onClick={() => setDialog({ id: rental.id })}>Chi tiết</Button></Td>
      </Tr>)}
    </ParkingList>
    {dialog?.id && <RentalDetailDialog id={dialog.id} close={() => setDialog(null)} onSaved={saved} />}
    {dialog && !dialog.id && <RentalCreateDialog households={households} close={() => setDialog(null)} onSaved={saved} />}
  </>;
}
