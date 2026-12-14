import { useEffect, useRef, useState } from 'react';
import {
  Alert, AlertIcon, Button, Checkbox, FormControl, FormLabel, Input, Modal, ModalBody, ModalCloseButton,
  ModalContent, ModalFooter, ModalHeader, ModalOverlay, Select, SimpleGrid, Spinner, Stack, Text, Textarea,
} from '@/bluemoon/ui';
import { createFeeCampaign, createFeeCampaignBatch, extractApiError, listManualFeeTypes } from '@/bluemoon/views/admin/feeCampaigns/feeCampaignApi';
import { formatVnd } from '@/bluemoon/utils/formatters';

const needsPrice = (type) => type.fixedUnitPrice == null && ['AREA', 'VEHICLE_COUNT'].includes(type.calculationBasis);
const basisLabels = {
  AREA: 'Diện tích căn hộ (m²)',
  VEHICLE_COUNT: 'Số xe',
  PROVIDER_AMOUNT: 'Số tiền theo chứng từ nhà cung cấp',
  OPEN_CONTRIBUTION: 'Đóng góp tự nguyện',
};

export default function CreateCampaignDialog({ batch, onClose, onSaved }) {
  const [types, setTypes] = useState(null);
  const [selected, setSelected] = useState([]);
  const [common, setCommon] = useState({ billingMonth: '', startsOn: '', endsOn: '', dueDate: '', description: '' });
  const [amounts, setAmounts] = useState({});
  const [review, setReview] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const inFlight = useRef(false);
  const chosen = types?.filter((type) => selected.includes(type.code)) || [];
  const mandatory = chosen.some((type) => type.obligation === 'MANDATORY');

  useEffect(() => {
    const request = new AbortController();
    listManualFeeTypes(request.signal).then(setTypes).catch((failure) => {
      if (!request.signal.aborted) setError(extractApiError(failure, 'Không tải được loại phí tạo đợt thu.'));
    });
    return () => request.abort();
  }, []);

  function change({ target: { name, value } }) {
    setCommon((current) => ({ ...current, [name]: value }));
  }

  async function submit(event) {
    event.preventDefault();
    if (inFlight.current || !chosen.length) return;
    setError('');
    if (!review) {
      setReview(chosen.map((type) => ({
        ...common,
        feeTypeCode: type.code,
        dueDate: common.dueDate || null,
        ...(needsPrice(type) ? { unitPrice: amounts[type.code] } : {}),
        targetAmount: type.obligation === 'VOLUNTARY' ? amounts[type.code] || null : null,
      })));
      return;
    }
    inFlight.current = true;
    setBusy(true);
    try {
      if (batch) await createFeeCampaignBatch(review);
      else await createFeeCampaign(review[0]);
      onSaved(review.length);
    } catch (failure) {
      setError(extractApiError(failure, 'Không thể tạo đợt thu.'));
    } finally {
      inFlight.current = false;
      setBusy(false);
    }
  }

  return <Modal isOpen onClose={onClose} closeOnEsc={!busy} closeOnOverlayClick={!busy} size="2xl" scrollBehavior="inside">
    <ModalOverlay />
    <ModalContent as="form" onSubmit={submit}>
      <ModalHeader>{batch ? 'Tạo đợt thu hàng loạt' : 'Tạo đợt thu mới'}</ModalHeader>
      <ModalCloseButton isDisabled={busy} />
      <ModalBody>
        <Stack spacing={4}>
          {error && <Alert status="error"><AlertIcon />{error}</Alert>}
          {types === null && !error && <Spinner label="Đang tải loại phí" />}
          {types?.length === 0 && <Text>Chưa có loại phí đang hoạt động để tạo đợt thu.</Text>}
          {review ? <>
            <Text fontWeight="semibold">Đợt thu sẽ mở sau khi xác nhận</Text>
            <Text>Kỳ {common.billingMonth} · {common.startsOn} đến {common.endsOn}{common.dueDate && ` · Hạn thu ${common.dueDate}`}</Text>
            <Stack as="ul" pl={5}>
              {chosen.map((type, i) => <Text as="li" key={type.code}>
                {type.name} · {type.code}-{common.billingMonth} · {basisLabels[type.calculationBasis]}
                {type.fixedUnitPrice != null && ` · Đơn giá cố định ${formatVnd(type.fixedUnitPrice)}/xe/tháng`}
                {review[i].unitPrice != null && ` · Đơn giá ${formatVnd(review[i].unitPrice)}`}
                {review[i].targetAmount != null && ` · Mục tiêu ${formatVnd(review[i].targetAmount)}`}
              </Text>)}
            </Stack>
            {chosen.some((type) => type.fixedUnitPrice != null) && <Text fontSize="sm">
              Sau khi mở đợt, vào Bãi đỗ xe → Phí gửi xe tháng để xem trước và phát hành khoản thu.
            </Text>}
          </> : types?.length > 0 && <>
            {batch ? <Stack>
              <Text fontWeight="semibold">Loại phí</Text>
              <Stack direction="row">
                <Button type="button" size="sm" onClick={() => setSelected(types.map((type) => type.code))}>Chọn tất cả</Button>
                <Button type="button" size="sm" onClick={() => setSelected([])}>Bỏ chọn tất cả</Button>
              </Stack>
              <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={2}>
                {types.map((type) => <Checkbox key={type.code} isChecked={selected.includes(type.code)}
                  onChange={(event) => setSelected((current) => event.target.checked
                    ? [...current, type.code] : current.filter((code) => code !== type.code))}>{type.name}</Checkbox>)}
              </SimpleGrid>
            </Stack> : <FormControl isRequired>
              <FormLabel>Loại phí</FormLabel>
              <Select placeholder="Chọn loại phí" value={selected[0] || ''} onChange={(event) => setSelected([event.target.value])}>
                {types.map((type) => <option key={type.code} value={type.code}>{type.name}</option>)}
              </Select>
            </FormControl>}
            <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={3}>
              <FormControl isRequired><FormLabel>Kỳ thu</FormLabel>
                <Input type="month" name="billingMonth" min="1000-01" max="9999-12" value={common.billingMonth} onChange={change} />
              </FormControl>
              <FormControl isRequired={mandatory}><FormLabel>Hạn thu</FormLabel>
                <Input type="date" name="dueDate" min={common.startsOn || '1000-01-01'} max="9999-12-31" value={common.dueDate} onChange={change} />
              </FormControl>
              <FormControl isRequired><FormLabel>Ngày bắt đầu</FormLabel>
                <Input type="date" name="startsOn" min="1000-01-01" max="9999-12-31" value={common.startsOn} onChange={change} />
              </FormControl>
              <FormControl isRequired><FormLabel>Ngày kết thúc</FormLabel>
                <Input type="date" name="endsOn" min={common.startsOn || '1000-01-01'} max="9999-12-31" value={common.endsOn} onChange={change} />
              </FormControl>
            </SimpleGrid>
            {chosen.map((type) => <Stack key={type.code} borderWidth="1px" borderRadius="md" p={3}>
              <Text fontWeight="semibold">{type.name}</Text>
              <Text fontSize="sm">{basisLabels[type.calculationBasis]}</Text>
              {type.fixedUnitPrice != null && <Text>Đơn giá cố định {formatVnd(type.fixedUnitPrice)}/xe/tháng</Text>}
              {(needsPrice(type) || type.obligation === 'VOLUNTARY') && <FormControl isRequired={needsPrice(type)}>
                <FormLabel>{needsPrice(type) ? 'Đơn giá (VND)' : 'Mục tiêu đóng góp (VND, tùy chọn)'}</FormLabel>
                <Input type="number" min={needsPrice(type) ? 0 : 1} max="999999999999999" step="1"
                  value={amounts[type.code] ?? ''} onChange={(event) => setAmounts({ ...amounts, [type.code]: event.target.value })} />
              </FormControl>}
            </Stack>)}
            <FormControl><FormLabel>Mô tả</FormLabel>
              <Textarea name="description" maxLength={500} value={common.description} onChange={change} />
            </FormControl>
          </>}
        </Stack>
      </ModalBody>
      <ModalFooter gap={2}>
        {review && <Button type="button" variant="ghost" isDisabled={busy} onClick={() => { setReview(null); setError(''); }}>Quay lại</Button>}
        <Button type="button" variant="ghost" isDisabled={busy} onClick={onClose}>Đóng</Button>
        <Button type="submit" variant="brand" isLoading={busy} isDisabled={!chosen.length}>
          {review ? 'Xác nhận tạo và mở đợt thu' : 'Xem danh sách đợt thu'}
        </Button>
      </ModalFooter>
    </ModalContent>
  </Modal>;
}
