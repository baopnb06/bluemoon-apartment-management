import {
  Badge, Button, Checkbox, FormControl, FormLabel, Input, Modal, ModalBody, ModalCloseButton,
  ModalContent, ModalFooter, ModalHeader, ModalOverlay, Select, SimpleGrid, Spinner, Td, Tr,
} from '@/bluemoon/ui';
import { useState } from 'react';
import api from '@/bluemoon/api';
import { errorMessage, types } from '@/bluemoon/views/admin/vehicles/vehicleDisplay';
import { DetailField, LoadError, Options, ParkingList, StatusBadge } from '@/bluemoon/views/admin/parking/ParkingComponents';
import { lotsEndpoint, lotStatuses, useParkingQuery, withQuery } from '@/bluemoon/views/admin/parking/parkingDisplay';
import { BulkEntryDialog } from '@/bluemoon/components/bulk/BulkDialog';

const emptyFilters = { q: '', vehicleType: '', status: '', from: '', until: '', freeOnly: false };
const emptyLot = { lotCode: '', vehicleType: 'CAR', status: 'AVAILABLE', location: '' };
const bulkFields = [
  { key: 'lotCode', label: 'Mã vị trí' },
  { key: 'location', label: 'Khu vực', common: true },
  { key: 'vehicleType', label: 'Loại xe', options: types, common: true },
  { key: 'status', label: 'Trạng thái', options: Object.fromEntries(Object.entries(lotStatuses).map(([key, value]) => [key, value.label])), common: true },
];

export default function Lots() {
  const [filters, setFilters] = useState(emptyFilters);
  const [query, setQuery] = useState({ page: 0 });
  const [dialog, setDialog] = useState(null);
  const [bulk, setBulk] = useState(false);
  const result = useParkingQuery(withQuery(lotsEndpoint, query));
  const change = (event) => {
    const { name, value, type, checked } = event.target;
    setFilters((current) => ({ ...current, [name]: type === 'checkbox' ? checked : value }));
  };

  return <>
    <ParkingList filters={<SimpleGrid columns={{ base: 1, sm: 2, xl: 3 }} spacing={3}>
      <FormControl><FormLabel>Tìm theo mã hoặc khu vực</FormLabel><Input name="q" value={filters.q} onChange={change} /></FormControl>
      <FormControl><FormLabel>Loại xe</FormLabel>
        <Select name="vehicleType" placeholder="Tất cả" value={filters.vehicleType} onChange={change}><Options values={types} /></Select>
      </FormControl>
      <FormControl><FormLabel>Trạng thái vận hành</FormLabel>
        <Select name="status" placeholder="Tất cả" value={filters.status} onChange={change}><Options values={lotStatuses} /></Select>
      </FormControl>
      <FormControl isRequired={Boolean(filters.until || filters.freeOnly)}><FormLabel>Kiểm tra trống từ ngày</FormLabel>
        <Input type="date" name="from" value={filters.from} onChange={change} />
      </FormControl>
      <FormControl><FormLabel>Đến trước ngày</FormLabel>
        <Input type="date" name="until" min={filters.from || undefined} value={filters.until} onChange={change} />
      </FormControl>
      <Checkbox name="freeOnly" isChecked={filters.freeOnly} onChange={change} alignSelf="end" py={2}>
        Chỉ hiển thị chỗ trống
      </Checkbox>
    </SimpleGrid>}
    onApply={(event) => { event.preventDefault(); setQuery({ ...filters, page: 0 }); }}
    onReset={() => { setFilters(emptyFilters); setQuery({ page: 0 }); }}
    createLabel="Thêm vị trí" onCreate={() => setDialog({})} result={result}
    bulkAction={<Button variant="outline" onClick={() => setBulk(true)}>Tạo nhiều vị trí</Button>}
    onPage={(page) => setQuery({ ...query, page })}
    headers={['Mã vị trí', 'Khu vực', 'Loại xe', 'Vận hành', 'Trống trong kỳ', 'Thao tác']}>
      {result.data?.items.map((lot) => <Tr key={lot.id}>
        <Td fontWeight="semibold">{lot.lotCode}</Td><Td>{lot.location || '—'}</Td><Td>{types[lot.vehicleType]}</Td>
        <Td><StatusBadge values={lotStatuses} value={lot.status} /></Td>
        <Td>{lot.freeForPeriod == null ? '—' : <Badge colorScheme={lot.freeForPeriod ? 'green' : 'gray'}>
          {lot.freeForPeriod ? 'Trống' : 'Không trống'}</Badge>}</Td>
        <Td><Button size="sm" variant="outline" onClick={() => setDialog({ id: lot.id })}>Chi tiết</Button></Td>
      </Tr>)}
    </ParkingList>
    {dialog && <LotDialog id={dialog.id} close={() => setDialog(null)}
      onSaved={() => { setDialog(null); setQuery((current) => ({ ...current, page: 0 })); result.reload(); }} />}
    {bulk && <BulkEntryDialog title="Tạo nhiều vị trí" endpoint="/admin/bulk/parking-lots" fields={bulkFields}
      initial={emptyLot} generator="lotCode" onClose={() => setBulk(false)}
      onSaved={() => { setBulk(false); setQuery((current) => ({ ...current, page: 0 })); result.reload(); }} />}
  </>;
}

function LotDialog({ id, close, onSaved }) {
  const url = id ? lotsEndpoint + '/' + id : lotsEndpoint;
  const result = useParkingQuery(id ? url : null);
  const [form, setForm] = useState(id ? null : emptyLot);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const lot = result.data;
  const change = (event) => {
    const { name, value } = event.target;
    setForm((current) => ({ ...current, [name]: value }));
  };

  async function save(event) {
    event.preventDefault();
    if (!form || saving) return;
    setSaving(true);
    setError('');
    try {
      if (id) await api.put(url, form);
      else await api.post(url, form);
      onSaved();
    } catch (error) {
      setError(errorMessage(error));
    } finally {
      setSaving(false);
    }
  }

  return <Modal isOpen onClose={close} closeOnOverlayClick={!saving} closeOnEsc={!saving}>
    <ModalOverlay /><ModalContent>
      <ModalHeader>{!id ? 'Thêm vị trí' : form ? 'Chỉnh sửa vị trí' : 'Chi tiết vị trí'}</ModalHeader>
      <ModalCloseButton isDisabled={saving} />
      <form onSubmit={save}>
        <ModalBody>
          <LoadError error={result.error || error} retry={result.error ? result.reload : undefined} />
          {result.loading && <Spinner label="Đang tải vị trí" />}
          {!form && lot && <SimpleGrid columns={2} spacing={4}>
            <DetailField label="Mã vị trí">{lot.lotCode}</DetailField>
            <DetailField label="Khu vực">{lot.location || '—'}</DetailField>
            <DetailField label="Loại xe">{types[lot.vehicleType]}</DetailField>
            <DetailField label="Vận hành"><StatusBadge value={lot.status} values={lotStatuses} /></DetailField>
          </SimpleGrid>}
          {form && <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={3}>
            <FormControl isRequired><FormLabel>Mã vị trí</FormLabel>
              <Input name="lotCode" value={form.lotCode} onChange={change}
                pattern={String.raw`[A-Za-z0-9][A-Za-z0-9._\/\-]{0,49}`}
                title="Chỉ gồm chữ, số, dấu chấm, gạch dưới, gạch chéo hoặc gạch ngang" />
            </FormControl>
            <FormControl><FormLabel>Khu vực</FormLabel>
              <Input name="location" value={form.location} onChange={change} />
            </FormControl>
            <FormControl isRequired><FormLabel>Loại xe</FormLabel>
              <Select name="vehicleType" value={form.vehicleType} onChange={change}><Options values={types} /></Select>
            </FormControl>
            <FormControl isRequired><FormLabel>Trạng thái vận hành</FormLabel>
              <Select name="status" value={form.status} onChange={change}><Options values={lotStatuses} /></Select>
            </FormControl>
          </SimpleGrid>}
        </ModalBody>
        <ModalFooter gap={2}>
          <Button variant="ghost" onClick={close} isDisabled={saving}>Đóng</Button>
          {!form && lot && <Button variant="outline" onClick={() => setForm({
            lotCode: lot.lotCode, location: lot.location || '', vehicleType: lot.vehicleType, status: lot.status,
          })}>Chỉnh sửa</Button>}
          {form && <Button type="submit" variant="brand" isLoading={saving}>Lưu vị trí</Button>}
        </ModalFooter>
      </form>
    </ModalContent>
  </Modal>;
}
