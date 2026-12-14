import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  Alert,
  AlertIcon,
  Button,
  FormControl,
  FormHelperText,
  FormLabel,
  Input,
  Modal,
  ModalBody,
  ModalCloseButton,
  ModalContent,
  ModalFooter,
  ModalHeader,
  ModalOverlay,
  Select,
  SimpleGrid,
  Stack,
  Textarea,
  useToast,
} from '@/bluemoon/ui';
import { extractApiError, listManualFeeTypes, updateFeeCampaign } from '@/bluemoon/views/admin/feeCampaigns/feeCampaignApi';

const hasMeaningfulText = (value) => /[\p{L}\p{N}]/u.test(value) && !/[<>]/.test(value);

export default function FeeCampaignModal({ isOpen, onClose, editingCampaign, feeTypes, onSaved }) {
  const toast = useToast();
  const isDraft = editingCampaign?.status === 'DRAFT';
  const hasBills = Boolean(editingCampaign && editingCampaign.billCount > 0);
  const coreLocked = !isDraft || hasBills;

  const [feeTypeCode, setFeeTypeCode] = useState('');
  const [campaignCode, setCampaignCode] = useState('');
  const [name, setName] = useState('');
  const [billingMonth, setBillingMonth] = useState('');
  const [startsOn, setStartsOn] = useState('');
  const [endsOn, setEndsOn] = useState('');
  const [dueDate, setDueDate] = useState('');
  const [unitPrice, setUnitPrice] = useState('');
  const [targetAmount, setTargetAmount] = useState('');
  const [description, setDescription] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [manualTypes, setManualTypes] = useState([]);
  const inFlight = useRef(false);

  const availableFeeTypes = useMemo(() => feeTypes.filter((type) => type.code === editingCampaign?.feeTypeCode
    || (!coreLocked && manualTypes.some((item) => item.code === type.code))), [feeTypes, editingCampaign, coreLocked, manualTypes]);

  const selectedFeeType = useMemo(
    () => feeTypes.find((item) => item.code === feeTypeCode) || null,
    [feeTypes, feeTypeCode]
  );

  const needsUnitPrice =
    selectedFeeType?.calculationBasis === 'AREA' || selectedFeeType?.calculationBasis === 'VEHICLE_COUNT';
  const isVoluntary = selectedFeeType?.obligation === 'VOLUNTARY';

  useEffect(() => {
    if (!isOpen || !editingCampaign) return;
    setFeeTypeCode(editingCampaign.feeTypeCode || '');
    setCampaignCode(editingCampaign.campaignCode || '');
    setName(editingCampaign.name || '');
    setBillingMonth(editingCampaign.billingMonth || '');
    setStartsOn(editingCampaign.startsOn || '');
    setEndsOn(editingCampaign.endsOn || '');
    setDueDate(editingCampaign.dueDate || '');
    setUnitPrice(editingCampaign.unitPrice != null ? String(editingCampaign.unitPrice) : '');
    setTargetAmount(editingCampaign.targetAmount != null ? String(editingCampaign.targetAmount) : '');
    setDescription(editingCampaign.description || '');
  }, [isOpen, editingCampaign]);

  useEffect(() => {
    if (!isOpen || coreLocked) return undefined;
    const request = new AbortController();
    listManualFeeTypes(request.signal).then(setManualTypes).catch((error) => {
      if (!request.signal.aborted) toast({ title: 'Không tải được loại phí', description: extractApiError(error), status: 'error' });
    });
    return () => request.abort();
  }, [isOpen, coreLocked, toast]);

  const handleFeeTypeChange = (nextCode) => {
    setFeeTypeCode(nextCode);
    const nextType = feeTypes.find((item) => item.code === nextCode);
    if (!nextType) return;
    if (nextType.calculationBasis !== 'AREA' && nextType.calculationBasis !== 'VEHICLE_COUNT') {
      setUnitPrice('');
    }
    if (nextType.obligation !== 'VOLUNTARY') {
      setTargetAmount('');
    }
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (inFlight.current) return;
    if (!feeTypeCode || !name.trim() || !billingMonth || !startsOn || !endsOn) {
      toast({
        title: 'Thiếu thông tin bắt buộc.',
        description: 'Vui lòng nhập đầy đủ loại phí, mã đợt, tên đợt, tháng thu và khoảng ngày.',
        status: 'warning',
        duration: 3500,
        isClosable: true,
      });
      return;
    }
    if (!hasMeaningfulText(campaignCode.trim()) || !hasMeaningfulText(name.trim())
      || (description.trim() && !hasMeaningfulText(description.trim()))) {
      toast({
        title: 'Nội dung nhập không hợp lệ.',
        description: 'Mã, tên và mô tả phải có chữ hoặc số, không dùng dấu ngoặc nhọn.',
        status: 'warning', duration: 3500, isClosable: true,
      });
      return;
    }
    if (!isVoluntary && !dueDate) {
      toast({
        title: 'Thiếu hạn thu.',
        description: 'Đợt thu bắt buộc phải có hạn thu.',
        status: 'warning',
        duration: 3500,
        isClosable: true,
      });
      return;
    }
    if (needsUnitPrice && unitPrice === '') {
      toast({
        title: 'Thiếu đơn giá.',
        description: 'Vui lòng nhập đơn giá nguyên VND (không tự đặt giá mặc định).',
        status: 'warning',
        duration: 3500,
        isClosable: true,
      });
      return;
    }

    const payload = {
      feeTypeCode,
      campaignCode: campaignCode.trim(),
      name: name.trim(),
      billingMonth,
      startsOn,
      endsOn,
      dueDate: dueDate || null,
      unitPrice: needsUnitPrice ? Number(unitPrice) : null,
      targetAmount: isVoluntary && targetAmount !== '' ? Number(targetAmount) : null,
      description: description.trim() || null,
    };

    inFlight.current = true;
    setSubmitting(true);
    try {
      await updateFeeCampaign(editingCampaign.id, payload);
      toast({ title: 'Đã cập nhật đợt thu.', status: 'success', duration: 2500, isClosable: true });
      onSaved();
      onClose();
    } catch (error) {
      toast({
        title: 'Không thể lưu đợt thu',
        description: extractApiError(error),
        status: 'error',
        duration: 4500,
        isClosable: true,
      });
    } finally {
      inFlight.current = false;
      setSubmitting(false);
    }
  };

  if (!editingCampaign) return null;
  return (
    <Modal isOpen={isOpen} onClose={onClose} closeOnEsc={!submitting} closeOnOverlayClick={!submitting} size="xl">
      <ModalOverlay />
      <ModalContent as="form" onSubmit={handleSubmit}>
        <ModalHeader>Chỉnh sửa đợt thu {editingCampaign.campaignCode}</ModalHeader>
        <ModalCloseButton isDisabled={submitting} />
        <ModalBody>
          <Stack spacing={4}>
            {coreLocked && (
              <Alert status="info" borderRadius="md">
                <AlertIcon />
                Loại phí, mã đợt, kỳ thu và đơn giá được khóa khi đợt đã mở hoặc đã phát hành khoản thu.
              </Alert>
            )}

            <SimpleGrid columns={{ base: 1, md: 2 }} spacing={4}>
              <FormControl isRequired isDisabled={coreLocked}>
                <FormLabel>Loại phí</FormLabel>
                <Select value={feeTypeCode} onChange={(e) => handleFeeTypeChange(e.target.value)}>
                  <option value="">-- Chọn loại phí --</option>
                  {availableFeeTypes.map((ft) => (
                    <option key={ft.code} value={ft.code}>
                      {ft.name}
                    </option>
                  ))}
                </Select>
              </FormControl>

            </SimpleGrid>

            <FormControl isRequired>
              <FormLabel>Tên đợt thu</FormLabel>
              <Input
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="VD: Phí dịch vụ tháng 12/2026"
                maxLength={160}
              />
            </FormControl>

            <SimpleGrid columns={{ base: 1, md: 3 }} spacing={4}>
              <FormControl isRequired isDisabled={coreLocked}>
                <FormLabel>Kỳ thu (YYYY-MM)</FormLabel>
                <Input
                  type="month"
                  min="1000-01"
                  max="9999-12"
                  value={billingMonth}
                  onChange={(e) => setBillingMonth(e.target.value)}
                />
              </FormControl>

              <FormControl isRequired isDisabled={coreLocked}>
                <FormLabel>Ngày bắt đầu</FormLabel>
                <Input type="date" min="1000-01-01" max="9999-12-31" value={startsOn} onChange={(e) => setStartsOn(e.target.value)} />
              </FormControl>

              <FormControl isRequired isDisabled={hasBills}>
                <FormLabel>Ngày kết thúc</FormLabel>
                <Input type="date" min={startsOn || '1000-01-01'} max="9999-12-31" value={endsOn} onChange={(e) => setEndsOn(e.target.value)} />
              </FormControl>
            </SimpleGrid>

            <SimpleGrid columns={{ base: 1, md: 2 }} spacing={4}>
              <FormControl isRequired={!isVoluntary} isDisabled={hasBills}>
                <FormLabel>Hạn thu</FormLabel>
                <Input type="date" min={startsOn || '1000-01-01'} max="9999-12-31" value={dueDate} onChange={(e) => setDueDate(e.target.value)} />
                <FormHelperText>
                  {isVoluntary ? 'Tùy chọn cho quỹ đóng góp.' : 'Bắt buộc với đợt thu bắt buộc.'}
                </FormHelperText>
              </FormControl>

              {needsUnitPrice && (
                <FormControl isRequired isDisabled={coreLocked}>
                  <FormLabel>Đơn giá (VND)</FormLabel>
                  <Input
                    type="number"
                    min={0}
                    max={999999999999999}
                    step={1}
                    value={unitPrice}
                    onChange={(e) => setUnitPrice(e.target.value)}
                    placeholder="Nhập đơn giá nguyên VND"
                  />
                  <FormHelperText>Nhập giá đã được duyệt; hệ thống không tự đặt giá mặc định.</FormHelperText>
                </FormControl>
              )}

              {isVoluntary && (
                <FormControl isDisabled={hasBills}>
                  <FormLabel>Mục tiêu thu (VND, tùy chọn)</FormLabel>
                  <Input
                    type="number"
                    min={1}
                    max={999999999999999}
                    step={1}
                    value={targetAmount}
                    onChange={(e) => setTargetAmount(e.target.value)}
                    placeholder="Để trống nếu không đặt mục tiêu"
                  />
                </FormControl>
              )}
            </SimpleGrid>

            <FormControl>
              <FormLabel>Mô tả</FormLabel>
              <Textarea
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="Ghi chú đợt thu"
                maxLength={500}
              />
            </FormControl>
          </Stack>
        </ModalBody>
        <ModalFooter>
          <Button variant="ghost" mr={3} onClick={onClose} isDisabled={submitting}>
            Đóng
          </Button>
          <Button colorScheme="brand" type="submit" isLoading={submitting}>
            Lưu thay đổi
          </Button>
        </ModalFooter>
      </ModalContent>
    </Modal>
  );
}
