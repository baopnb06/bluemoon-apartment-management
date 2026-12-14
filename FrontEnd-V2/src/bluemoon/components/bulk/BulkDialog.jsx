import { useRef, useState } from 'react';
import {
  Alert, AlertIcon, Box, Button, Checkbox, Flex, FormControl, FormErrorMessage, FormLabel, Input,
  Modal, ModalBody, ModalCloseButton, ModalContent, ModalFooter, ModalHeader, ModalOverlay,
  Select, Stack, Table, TableContainer, Tbody, Td, Text, Th, Thead, Tr, useToast,
} from '@/bluemoon/ui';
import api from '@/bluemoon/api';

export const batchLimit = 100;

export { requestKey as bulkKey } from '@/bluemoon/utils/requestKey';

export function BulkDialog({ title, endpoint, payload, onClose, onSaved, children, previewContent, validate, actionLabel = 'Lưu tất cả' }) {
  const toast = useToast();
  const inFlight = useRef(false);
  const [busy, setBusy] = useState(false);
  const [checked, setChecked] = useState(null);
  const [confirming, setConfirming] = useState(false);
  const [error, setError] = useState('');
  const [errors, setErrors] = useState([]);
  const signature = JSON.stringify(payload);
  const latest = useRef(signature);
  latest.current = signature;
  const approved = checked?.signature === signature;

  async function send(preview) {
    if (inFlight.current) return;
    const fieldErrors = validate?.() ?? [];
    if (fieldErrors.length) {
      setError('Vui lòng kiểm tra các dòng có lỗi.');
      setErrors(fieldErrors);
      return;
    }
    inFlight.current = true;
    setBusy(true);
    setError('');
    setErrors([]);
    try {
      const { data } = await api.post(endpoint, payload, { params: { preview } });
      if (preview) {
        if (latest.current === signature) setChecked({ signature, data });
      } else {
        toast({ title: `Đã xử lý ${data.count} bản ghi.`, status: 'success' });
        onSaved(data);
      }
    } catch (failure) {
      const data = failure.response?.data;
      setError(data?.detail || 'Không thể xử lý lô. Dữ liệu nhập vẫn được giữ.');
      setErrors(data?.errors || []);
      setConfirming(false);
    } finally {
      inFlight.current = false;
      setBusy(false);
    }
  }

  return <Modal isOpen onClose={onClose} size="6xl" scrollBehavior="inside" closeOnEsc={!busy} closeOnOverlayClick={!busy}>
    <ModalOverlay />
    <ModalContent mx={{ base: 2, md: 6 }}>
      <ModalHeader>{title}</ModalHeader>
      <ModalCloseButton isDisabled={busy} />
      <ModalBody pb={5}>
        <Box as="fieldset" minW={0} disabled={busy}>
          <Stack spacing={4}>
            {error && <Alert status="error"><AlertIcon />{error}</Alert>}
            {children(errors)}
            {approved && <>
              <Text role="status" fontWeight="semibold">{checked.data.count} dòng hợp lệ</Text>
              {previewContent?.(checked.data)}
            </>}
            {approved && confirming && <Alert status="warning"><AlertIcon />Xác nhận {actionLabel.toLocaleLowerCase('vi-VN')} cho lô đã kiểm tra.</Alert>}
          </Stack>
        </Box>
      </ModalBody>
      <ModalFooter gap={2} flexWrap="wrap">
        <Button onClick={onClose} isDisabled={busy}>Hủy</Button>
        <Button variant="outline" onClick={() => { setConfirming(false); setChecked(null); send(true); }} isDisabled={!payload || busy}>Kiểm tra / Xem trước</Button>
        {approved && confirming
          ? <Button colorScheme="blue" onClick={() => send(false)} isLoading={busy}>Xác nhận</Button>
          : <Button colorScheme="blue" isDisabled={!approved || busy} onClick={() => setConfirming(true)}>{actionLabel}</Button>}
      </ModalFooter>
    </ModalContent>
  </Modal>;
}

function Entry({ field, value, update, row, error, fitColumn }) {
  const shared = { 'aria-label': field.label, value: value ?? '', size: 'sm' };
  return <FormControl isInvalid={Boolean(error)} minW={fitColumn ? 0 : field.width || '125px'}>
    {field.render ? field.render(value, update, row, error)
      : field.options ? <Select {...shared} onChange={(event) => update(event.target.value)}>
        <option value="">{field.optional ? '—' : 'Chọn'}</option>
        {Object.entries(field.options).map(([key, label]) => <option key={key} value={key}>{label}</option>)}
      </Select> : <Input {...shared} type={field.type || 'text'} inputMode={field.inputMode} onChange={(event) => update(event.target.value)} />}
    {error && !field.render && <FormErrorMessage whiteSpace="normal">{error}</FormErrorMessage>}
  </FormControl>;
}

export function BulkEntryDialog({ title, endpoint, fields, initial = {}, generator = undefined, summary = undefined, fixedColumns = false, onClose, onSaved }) {
  const uid = useRef(1);
  const [rows, setRows] = useState([{ ...initial, key: 0 }]);
  const [selected, setSelected] = useState([]);
  const [common, setCommon] = useState({});
  const [range, setRange] = useState({ prefix: '', start: '1', count: '1', width: '3' });
  const [rangeError, setRangeError] = useState('');
  const commonFields = fields.filter((field) => field.common);
  const columnWidths = ['64px', ...fields.map((field) => field.width || '125px'), '144px'];
  const payload = { rows: rows.map(({ key, ...row }) => Object.fromEntries(
    fields.map((field) => [field.key, row[field.key] === '' || row[field.key] === undefined ? null : row[field.key]]),
  )) };
  function change(key, field, value) {
    setRows((current) => current.map((row) => row.key === key
      ? { ...row, [field]: value, ...(field === 'householdId' && row.householdId !== value ? { registeredByMembershipId: '' } : {}) }
      : row));
  }
  function apply(all) {
    setRows((current) => current.map((row) => all || selected.includes(row.key) ? {
      ...row, ...common, ...(common.householdId && common.householdId !== row.householdId ? { registeredByMembershipId: '' } : {}),
    } : row));
  }
  function generate() {
    const { prefix, start, count, width } = range;
    const numbers = [start, count, width];
    const pristine = rows.length === 1 && !rows[0][generator];
    const current = pristine ? [] : rows;
    if (!numbers.every((value) => /^\d{1,9}$/.test(value)) || +count < 1 || +count + current.length > batchLimit
      || +width < 1 || +width > 9 || String(+start + +count - 1).length > +width) {
      setRangeError('Kiểm tra số bắt đầu, số lượng và độ dài. Mỗi lô tối đa 100 dòng.');
      return;
    }
    setRangeError('');
    const generated = Array.from({ length: +count }, (_, index) => ({
      ...initial, ...(pristine ? rows[0] : {}), ...common,
      [generator]: prefix.trim() + String(+start + index).padStart(+width, '0'), key: uid.current++,
    }));
    setRows([...current, ...generated]);
  }
  function validate() {
    return rows.flatMap((row, index) => fields.flatMap((field) => {
      const message = field.validate?.(row[field.key]);
      return message ? [{ row: index + 1, field: field.key, message }] : [];
    }));
  }

  return <BulkDialog {...{ title, endpoint, onClose, onSaved, validate }} payload={rows.length ? payload : null}>
    {(errors) => <>
      {summary}
      {commonFields.length > 0 && <Stack bg="blackAlpha.50" p={3} borderRadius="md">
        <Text fontWeight="semibold">Giá trị dùng chung</Text>
        <Flex gap={3} wrap="wrap" align="end">
          {commonFields.map((field) => <Box key={field.key} minW="150px">
            <FormLabel fontSize="sm">{field.label}</FormLabel>
            <Entry field={field} value={common[field.key]} update={(value) => setCommon({ ...common, [field.key]: value })} row={common} />
          </Box>)}
        </Flex>
        <Flex gap={2} wrap="wrap">
          <Button size="sm" isDisabled={!selected.length || !Object.keys(common).length} onClick={() => apply(false)}>Áp dụng dòng đã chọn</Button>
          <Button size="sm" isDisabled={!Object.keys(common).length} onClick={() => apply(true)}>Áp dụng tất cả</Button>
        </Flex>
      </Stack>}
      {generator && <Stack spacing={2}>
        <Text fontWeight="semibold">Sinh mã liên tiếp</Text>
        <Flex gap={2} wrap="wrap" align="end">
          {Object.entries({ prefix: 'Tiền tố', start: 'Số bắt đầu', count: 'Số lượng', width: 'Độ dài phần số' }).map(([key, label]) => (
            <FormControl key={key} w={{ base: '135px', md: '150px' }}>
              <FormLabel fontSize="sm">{label}</FormLabel>
              <Input size="sm" aria-label={label} value={range[key]} inputMode={key === 'prefix' ? 'text' : 'numeric'}
                onChange={(event) => setRange({ ...range, [key]: event.target.value })} />
            </FormControl>
          ))}
          <Button size="sm" onClick={generate}>Sinh mã</Button>
        </Flex>
        {rangeError && <Text color="red.600">{rangeError}</Text>}
      </Stack>}
      <TableContainer overflowX="auto" maxH="45vh" overflowY="auto">
        <Table size="sm" tableLayout={fixedColumns ? 'fixed' : undefined}
          minW={fixedColumns ? `calc(${columnWidths.join(' + ')})` : undefined}
          sx={fixedColumns ? { 'th, td': { px: 2, py: 2, verticalAlign: 'top' } } : undefined}>
          {fixedColumns && <colgroup>{columnWidths.map((width, index) => <col key={index} style={{ width }} />)}</colgroup>}
          <Thead><Tr><Th>#</Th>{fields.map((field) => <Th key={field.key}>{field.label}</Th>)}<Th>Thao tác</Th></Tr></Thead>
          <Tbody>{rows.map((row, index) => <Tr key={row.key}>
            <Td><Checkbox aria-label={`Chọn dòng ${index + 1}`} isChecked={selected.includes(row.key)}
              onChange={(event) => setSelected(event.target.checked ? [...selected, row.key] : selected.filter((id) => id !== row.key))}>{index + 1}</Checkbox></Td>
            {fields.map((field) => <Td key={field.key} verticalAlign="top">
              <Entry field={field} row={row} fitColumn={fixedColumns} value={row[field.key]} update={(value) => change(row.key, field.key, value)}
                error={errors.filter((item) => item.row === index + 1 && item.field === field.key).map((item) => item.message).join(' ')} />
            </Td>)}
            <Td verticalAlign="top">
              <Flex gap={1}>
                <Button size="xs" isDisabled={rows.length >= batchLimit}
                  onClick={() => setRows([...rows.slice(0, index + 1), { ...row, key: uid.current++ }, ...rows.slice(index + 1)])}>Nhân bản</Button>
                <Button size="xs" variant="outline" onClick={() => { setRows(rows.filter((item) => item.key !== row.key)); setSelected(selected.filter((id) => id !== row.key)); }}>Xóa</Button>
              </Flex>
              {errors.filter((item) => item.row === index + 1 && !fields.some((field) => field.key === item.field))
                .map((item, i) => <Text key={i} whiteSpace="normal" color="red.600">{item.message}</Text>)}
            </Td>
          </Tr>)}</Tbody>
        </Table>
      </TableContainer>
      <Flex gap={3} align="center"><Button size="sm" isDisabled={rows.length >= batchLimit}
        onClick={() => setRows([...rows, { ...initial, key: uid.current++ }])}>Thêm dòng</Button>
        <Text fontSize="sm">{rows.length}/{batchLimit} dòng</Text></Flex>
    </>}
  </BulkDialog>;
}
