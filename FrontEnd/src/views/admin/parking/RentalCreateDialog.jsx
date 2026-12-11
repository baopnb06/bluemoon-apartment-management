import {
  Button, FormControl, FormErrorMessage, FormHelperText, FormLabel, Input, Modal, ModalBody, ModalCloseButton,
  ModalContent, ModalFooter, ModalHeader, ModalOverlay, SimpleGrid, Spinner, Stack, Text,
} from '@chakra-ui/react';
import { useState } from 'react';
import api from 'services/apiConfig';
import SearchableHouseholdInput from 'components/fields/SearchableHouseholdInput';
import { businessToday, errorMessage, formatDate, types } from '../vehicles/vehicleDisplay';
import { LoadError, PageSelect, Pagination } from './ParkingComponents';
import { lotsEndpoint, rentalsEndpoint, useParkingQuery, withQuery } from './parkingDisplay';

export default function RentalCreateDialog({ households, close, onSaved }) {
  const today = businessToday();
  const [form, setForm] = useState({ householdId: '', startsOn: today, endsOn: '' });
  const [vehicle, setVehicle] = useState(null);
  const [lot, setLot] = useState(null);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const { householdId, startsOn, endsOn } = form;
  const validRange = startsOn && startsOn >= today && (!endsOn || endsOn > startsOn);
  const vehicleParams = { householdId, startsOn, endsOn };
  const lotParams = { vehicleType: vehicle?.vehicleType, from: startsOn, until: endsOn, freeOnly: true };

  function change(event) {
    const { name, value } = event.target;
    setForm((current) => ({ ...current, [name]: value }));
    setVehicle(null);
    setLot(null);
    setError('');
  }

  async function save(event) {
    event.preventDefault();
    if (!vehicle || !lot || !validRange || saving) return;
    setSaving(true);
    setError('');
    try {
      await api.post(rentalsEndpoint, {
        householdId, startsOn, endsOn: endsOn || null, vehicleId: vehicle.id, parkingLotId: lot.id,
      });
      onSaved();
    } catch (error) {
      setError(errorMessage(error));
    } finally {
      setSaving(false);
    }
  }

  return <Modal isOpen onClose={close} closeOnOverlayClick={!saving} closeOnEsc={!saving} size="xl">
    <ModalOverlay /><ModalContent>
      <ModalHeader>Đặt chỗ đỗ xe</ModalHeader><ModalCloseButton isDisabled={saving} />
      <form onSubmit={save}>
        <ModalBody>
          <Stack spacing={4}>
            <LoadError error={error} />
            <LoadError error={households.error} retry={households.reload} />
            <SearchableHouseholdInput id="rental-create-household" label="Hộ" value={householdId}
              options={households.data || []} placeholder="Chọn hộ gia đình" isDisabled={households.loading} isRequired
              onChange={(nextId) => { setForm((current) => ({ ...current, householdId: nextId })); setVehicle(null); setLot(null); setError(''); }} />
            <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={3}>
              <FormControl isRequired><FormLabel>Từ ngày</FormLabel>
                <Input type="date" name="startsOn" min={today} max="9999-12-31" value={startsOn} onChange={change} />
              </FormControl>
              <FormControl isInvalid={Boolean(endsOn && endsOn <= startsOn)}><FormLabel>Đến trước ngày</FormLabel>
                <Input type="date" name="endsOn" min={startsOn || today} max="9999-12-31" value={endsOn} onChange={change} />
                <FormErrorMessage>Ngày kết thúc phải sau ngày bắt đầu.</FormErrorMessage>
                <FormHelperText>Để trống nếu thuê không có ngày kết thúc.</FormHelperText>
              </FormControl>
            </SimpleGrid>
            {householdId && validRange && <Picker key={withQuery('vehicles', vehicleParams)}
              endpoint={rentalsEndpoint + '/eligible-vehicles'} params={vehicleParams}
              label="Phương tiện" searchLabel="Tìm biển số" searchParam="licensePlate"
              empty="Hộ không có xe đăng ký phù hợp khoảng ngày này."
              selected={vehicle} onSelect={(selected) => { setVehicle(selected); setLot(null); }}
              option={(item) => item.licensePlate + ' · ' + types[item.vehicleType] + ' · ' + formatDate(item.registeredFrom)} />}
            {vehicle && <Picker key={withQuery('lots', lotParams)} endpoint={lotsEndpoint} params={lotParams}
              label="Vị trí đỗ" searchLabel="Tìm mã hoặc khu vực" searchParam="q"
              empty="Không có vị trí phù hợp còn trống trong khoảng ngày này."
              selected={lot} onSelect={setLot} option={(item) => item.lotCode + (item.location ? ' · ' + item.location : '')} />}
          </Stack>
        </ModalBody>
        <ModalFooter gap={2}>
          <Button variant="ghost" onClick={close} isDisabled={saving}>Đóng</Button>
          <Button type="submit" variant="brand" isDisabled={!vehicle || !lot || !validRange} isLoading={saving}>Lưu đặt chỗ</Button>
        </ModalFooter>
      </form>
    </ModalContent>
  </Modal>;
}

function Picker({ endpoint, params, label, searchLabel, searchParam, empty, selected, onSelect, option }) {
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const result = useParkingQuery(withQuery(endpoint, { ...params, [searchParam]: search, page }));
  return <Stack spacing={2}>
    <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={3}>
      <FormControl><FormLabel>{searchLabel}</FormLabel>
        <Input value={search} onChange={(event) => { setSearch(event.target.value); setPage(0); }} />
      </FormControl>
      <FormControl><FormLabel>{label}</FormLabel>
        <PageSelect listing={result.data} selected={selected} onSelect={onSelect} renderOption={option}
          disabled={result.loading || Boolean(result.error)} />
      </FormControl>
    </SimpleGrid>
    <LoadError error={result.error} retry={result.reload} />
    {result.loading && <Spinner size="sm" label={'Đang tải ' + label.toLowerCase()} />}
    {result.data && !result.data.items.length && <Text fontSize="sm">{empty}</Text>}
    <Pagination listing={result.data} onPage={setPage} />
  </Stack>;
}
