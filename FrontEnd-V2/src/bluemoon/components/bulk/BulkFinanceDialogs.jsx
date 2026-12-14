import { useEffect, useState } from 'react';
import {
  Alert, AlertIcon, Box, Button, Checkbox, Flex, FormControl, FormLabel, Heading, Input, Select,
  SimpleGrid, Stack, Text, Textarea,
} from '@/bluemoon/ui';
import api from '@/bluemoon/api';
import { formatVnd, feeTypeLabel } from '@/bluemoon/utils/formatters';
import { batchLimit, BulkDialog, bulkKey } from '@/bluemoon/components/bulk/BulkDialog';

const householdId = (item) => String(item.householdId ?? item.id);
const householdLabel = (item) => [item.apartmentNumber, item.householdCode].filter(Boolean).join(' — ');

function HouseholdChoices({ options, selected, onChange, loading }) {
  const [search, setSearch] = useState('');
  const [onlySelected, setOnlySelected] = useState(false);
  const needle = search.trim().toLocaleLowerCase('vi-VN');
  const matches = options.filter((item) => householdLabel(item).toLocaleLowerCase('vi-VN').includes(needle)
    && (!onlySelected || selected.includes(householdId(item))));
  const matchingIds = matches.map(householdId);
  const merged = [...new Set([...selected, ...matchingIds])];
  const all = matchingIds.length > 0 && matchingIds.every((id) => selected.includes(id));
  return <Stack spacing={2}>
    <Flex justify="space-between" wrap="wrap" gap={2}>
      <Input maxW="320px" aria-label="Tìm mã căn hoặc mã hộ" value={search}
        placeholder="Tìm mã căn hoặc mã hộ" onChange={(e) => setSearch(e.target.value)} />
      <Checkbox isChecked={onlySelected} onChange={(e) => setOnlySelected(e.target.checked)}>Chỉ hộ đã chọn</Checkbox>
    </Flex>
    <Flex gap={3} align="center" wrap="wrap">
      <Button size="sm" isDisabled={!matchingIds.length || (!all && merged.length > batchLimit)}
        onClick={() => onChange(all ? selected.filter((id) => !matchingIds.includes(id)) : merged)}>
        {all ? 'Bỏ chọn kết quả' : 'Chọn tất cả kết quả'}
      </Button>
      <Text fontSize="sm">Đã chọn {selected.length}/{batchLimit} hộ</Text>
      {merged.length > batchLimit && <Text fontSize="sm">Thu hẹp bộ lọc để chọn tối đa {batchLimit} hộ.</Text>}
    </Flex>
    <Stack maxH="180px" overflowY="auto" p={3} borderWidth={1} borderRadius="md">
      {matches.map((item) => {
        const id = householdId(item);
        return <Checkbox key={id} isChecked={selected.includes(id)} isDisabled={selected.length >= batchLimit && !selected.includes(id)}
          onChange={(e) => onChange(e.target.checked ? [...selected, id] : selected.filter((value) => value !== id))}>
          {householdLabel(item)}
        </Checkbox>;
      })}
      {!matches.length && <Text fontSize="sm">{loading ? 'Đang tải hộ gia đình…' : 'Không có hộ phù hợp.'}</Text>}
    </Stack>
  </Stack>;
}

function BatchErrors({ errors, householdIds, options }) {
  return errors.map((error, index) => <Text key={index} color="red.600" fontSize="sm">
    {householdLabel(options.find((item) => householdId(item) === householdIds[error.row - 1]) || {}) || `Dòng ${error.row}`} · {error.message}
  </Text>);
}

export function BulkChargeDialog({ onClose, onSaved }) {
  const [options, setOptions] = useState([]);
  const [types, setTypes] = useState([]);
  const [selected, setSelected] = useState([]);
  const [fields, setFields] = useState({ feeTypeCode: '', amount: '', description: '', dueDate: '' });
  const [key, setKey] = useState(bulkKey);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState(false);
  useEffect(() => {
    const request = new AbortController();
    Promise.all(['households', 'types'].map((name) => api.get(`/admin/bills/apartment-charges/${name}`, { signal: request.signal })))
      .then(([households, availableTypes]) => { setOptions(households.data); setTypes(availableTypes.data); })
      .catch(() => { if (!request.signal.aborted) setLoadError(true); })
      .finally(() => { if (!request.signal.aborted) setLoading(false); });
    return () => request.abort();
  }, []);
  const change = (event) => {
    setFields({ ...fields, [event.target.name]: event.target.value });
    setKey(bulkKey());
  };
  const payload = selected.length && Object.values(fields).every((value) => value.trim())
    ? { ...fields, householdIds: selected, batchKey: key } : null;
  return <BulkDialog title="Tạo khoản thu hàng loạt" endpoint="/admin/bulk/apartment-charges"
    {...{ payload, onClose, onSaved }}
    previewContent={(data) => <Stack borderWidth={1} borderRadius="md" p={3}>
      <Heading size="sm">Xem trước khoản thu</Heading>
      <Text>{data.count} hộ · {data.billCount} khoản · {formatVnd(fields.amount)} mỗi hộ · Tổng {formatVnd(data.total)}</Text>
      {data.items.map((item) => <Text key={item.householdId}>{householdLabel(options.find((h) => householdId(h) === String(item.householdId)) || item)}</Text>)}
    </Stack>}>
    {(errors) => <>
      {loadError && <Alert status="error"><AlertIcon />Không tải được danh sách hộ hoặc loại khoản thu.</Alert>}
      <Heading size="sm">Hộ gia đình nhận khoản thu</Heading>
      <HouseholdChoices {...{ options, selected, loading }} onChange={(ids) => { setSelected(ids); setKey(bulkKey()); }} />
      <BatchErrors errors={errors} householdIds={selected} options={options} />
      <Heading size="sm">Thông tin khoản thu dùng chung</Heading>
      <SimpleGrid columns={{ base: 1, md: 3 }} spacing={3}>
        <FormControl isRequired><FormLabel>Loại khoản thu</FormLabel>
          <Select name="feeTypeCode" placeholder="Chọn loại khoản thu" value={fields.feeTypeCode} onChange={change}>
            {types.map((item) => <option key={item.code} value={item.code}>{item.name}</option>)}
          </Select>
        </FormControl>
        <FormControl isRequired><FormLabel>Số tiền mỗi hộ (VND)</FormLabel>
          <Input name="amount" inputMode="numeric" value={fields.amount} onChange={change} />
        </FormControl>
        <FormControl isRequired><FormLabel>Hạn nộp</FormLabel>
          <Input name="dueDate" type="date" value={fields.dueDate} onChange={change} />
        </FormControl>
      </SimpleGrid>
      <FormControl isRequired><FormLabel>Nội dung</FormLabel>
        <Textarea name="description" maxLength={255} value={fields.description} onChange={change} />
      </FormControl>
    </>}
  </BulkDialog>;
}

export function BulkInvoiceDialog({ households, onClose, onSaved }) {
  const [selected, setSelected] = useState([]);
  const [month, setMonth] = useState('');
  const [available, setAvailable] = useState([]);
  const [bills, setBills] = useState([]);
  const [issue, setIssue] = useState(false);
  const [key, setKey] = useState(bulkKey);
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState(false);
  useEffect(() => {
    if (!selected.length) return;
    const request = new AbortController();
    setLoading(true);
    setLoadError(false);
    const params = new URLSearchParams();
    selected.forEach((id) => params.append('householdIds', id));
    if (month) params.set('billingMonth', month);
    api.get('/admin/bulk/invoices/available', { params, signal: request.signal })
      .then(({ data }) => { if (!request.signal.aborted) setAvailable(data); })
      .catch(() => { if (!request.signal.aborted) setLoadError(true); })
      .finally(() => { if (!request.signal.aborted) setLoading(false); });
    return () => request.abort();
  }, [selected, month]);
  function resetBills() {
    setAvailable([]);
    setBills([]);
    setKey(bulkKey());
  }
  const groups = available.flatMap((item) => {
    const house = households.find((entry) => householdId(entry) === item.householdId);
    const billIds = item.bills.map((bill) => String(bill.id)).filter((id) => bills.includes(id));
    return house && billIds.length ? [{ householdId: item.householdId, apartmentId: String(house.apartmentId), billIds }] : [];
  });
  const payload = groups.length && !loading ? { groups, issue, batchKey: key } : null;
  return <BulkDialog title="Tạo hóa đơn hàng loạt" endpoint="/admin/bulk/invoices" {...{ payload, onClose, onSaved }}
    actionLabel={issue ? 'Tạo và phát hành' : 'Tạo bản nháp'}
    previewContent={(data) => <Stack borderWidth={1} borderRadius="md" p={3}>
      <Heading size="sm">Xem trước hóa đơn</Heading>
      <Text>{data.count} hóa đơn · {data.billCount} khoản thu · Tổng {formatVnd(data.total)}</Text>
      {data.items.map((item) => <Box key={item.householdId}>
        <Text fontWeight="semibold">
          {householdLabel(households.find((house) => householdId(house) === String(item.householdId)) || {})}
          {' · '}{item.bills.length} khoản · {formatVnd(String(item.total))}
        </Text>
        {item.bills.map((bill) => <Text key={bill.id} pl={3} fontSize="sm">
          {bill.description || feeTypeLabel(bill.feeTypeCode)} · {formatVnd(bill.amountDue)}
        </Text>)}
      </Box>)}
    </Stack>}>
    {(errors) => <>
      <FormControl maxW="220px"><FormLabel>Kỳ thu</FormLabel>
        <Input type="month" value={month} onChange={(e) => { resetBills(); setMonth(e.target.value); }} />
      </FormControl>
      <HouseholdChoices options={households} selected={selected}
        onChange={(ids) => { resetBills(); setSelected(ids); }} />
      <Heading size="sm">Khoản thu chưa lập hóa đơn</Heading>
      {selected.length > 0 && loading && <Text>Đang tải khoản thu…</Text>}
      {loadError && <Alert status="error"><AlertIcon />Không tải được khoản thu hợp lệ.</Alert>}
      <Stack maxH="260px" overflowY="auto">
        {available.map((item) => <Box key={item.householdId} borderWidth={1} borderRadius="md" p={3}>
          <Text fontWeight="semibold" mb={1}>{householdLabel(households.find((house) => householdId(house) === item.householdId) || {})}</Text>
          <Stack>
            {item.bills.map((bill) => <Checkbox key={bill.id} isChecked={bills.includes(String(bill.id))}
              isDisabled={bills.length >= batchLimit && !bills.includes(String(bill.id))}
              onChange={(e) => { setKey(bulkKey()); setBills(e.target.checked ? [...bills, String(bill.id)] : bills.filter((id) => id !== String(bill.id))); }}>
              {bill.description || feeTypeLabel(bill.feeTypeCode)} · {formatVnd(bill.amountDue)}
            </Checkbox>)}
            {!item.bills.length && <Text fontSize="sm">Hộ này chưa có khoản phù hợp.</Text>}
          </Stack>
        </Box>)}
      </Stack>
      <BatchErrors errors={errors} householdIds={groups.map((group) => group.householdId)} options={households} />
      <Text fontSize="sm">Đã chọn {bills.length}/{batchLimit} khoản.</Text>
      <Checkbox isChecked={issue} onChange={(e) => { setIssue(e.target.checked); setKey(bulkKey()); }}>Phát hành ngay và thông báo cho hộ</Checkbox>
    </>}
  </BulkDialog>;
}
