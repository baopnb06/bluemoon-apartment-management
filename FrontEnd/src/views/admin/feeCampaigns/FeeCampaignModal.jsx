import React, { useEffect, useMemo, useState } from 'react';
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
} from '@chakra-ui/react';
import { createFeeCampaign, extractApiError, updateFeeCampaign } from './feeCampaignApi';

const hasMeaningfulText = (value) => /[\p{L}\p{N}]/u.test(value) && !/[<>]/.test(value);

export default function FeeCampaignModal({ isOpen, onClose, editingCampaign, feeTypes, onSaved }) {
  const toast = useToast();
  const isEditing = Boolean(editingCampaign);
  const isDraft = !editingCampaign || editingCampaign.status === 'DRAFT';
  const hasBills = Boolean(editingCampaign && editingCampaign.billCount > 0);
  const coreLocked = isEditing && (!isDraft || hasBills);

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

  const availableFeeTypes = useMemo(() => {
    if (isEditing) return feeTypes;
    return feeTypes.filter((item) => item.active);
  }, [feeTypes, isEditing]);

  const selectedFeeType = useMemo(
    () => feeTypes.find((item) => item.code === feeTypeCode) || null,
    [feeTypes, feeTypeCode]
  );

  const needsUnitPrice =
    selectedFeeType?.calculationBasis === 'AREA' || selectedFeeType?.calculationBasis === 'VEHICLE_COUNT';
  const isVoluntary = selectedFeeType?.obligation === 'VOLUNTARY';

  useEffect(() => {
    if (!isOpen) return;
    if (editingCampaign) {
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
    } else {
      const firstActive = feeTypes.find((item) => item.active);
      setFeeTypeCode(firstActive ? firstActive.code : '');
      setCampaignCode('');
      setName('');
      setBillingMonth('');
      setStartsOn('');
      setEndsOn('');
      setDueDate('');
      setUnitPrice('');
      setTargetAmount('');
      setDescription('');
    }
  }, [isOpen, editingCampaign, feeTypes]);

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
    if (!feeTypeCode || !campaignCode.trim() || !name.trim() || !billingMonth || !startsOn || !endsOn) {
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
        description: 'Đợt thu bắt buộc phải có hạn thu (dueDate).',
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

    setSubmitting(true);
    try {
      if (isEditing) {
        await updateFeeCampaign(editingCampaign.id, payload);
        toast({ title: 'Đã cập nhật đợt thu.', status: 'success', duration: 2500, isClosable: true });
      } else {
        await createFeeCampaign(payload);
        toast({ title: 'Đã tạo đợt thu ở trạng thái DRAFT.', status: 'success', duration: 2500, isClosable: true });
      }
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
      setSubmitting(false);
    }
  };

  return (
    <Modal isOpen={isOpen} onClose={onClose} size="xl">
      <ModalOverlay />
      <ModalContent as="form" onSubmit={handleSubmit}>
        <ModalHeader>{isEditing ? `Chỉnh sửa đợt thu #${editingCampaign.campaignCode}` : 'Tạo đợt thu mới'}</ModalHeader>
        <ModalCloseButton />
        <ModalBody>
          <Stack spacing={4}>
            {coreLocked && (
              <Alert status="info" borderRadius="md">
                <AlertIcon />
                Đợt thu đang ở trạng thái {editingCampaign.status}
                {hasBills ? ' và đã phát hành khoản thu' : ''}: các trường loại phí, mã đợt, kỳ thu và đơn giá đã được khóa để giữ nguyên lịch sử.
              </Alert>
            )}

            <SimpleGrid columns={{ base: 1, md: 2 }} spacing={4}>
              <FormControl isRequired isDisabled={coreLocked}>
                <FormLabel>Loại phí</FormLabel>
                <Select value={feeTypeCode} onChange={(e) => handleFeeTypeChange(e.target.value)}>
                  <option value="">-- Chọn loại phí --</option>
                  {availableFeeTypes.map((ft) => (
                    <option key={ft.code} value={ft.code}>
                      {ft.code} - {ft.name}
                    </option>
                  ))}
                </Select>
              </FormControl>

              <FormControl isRequired isDisabled={coreLocked}>
                <FormLabel>Mã đợt thu</FormLabel>
                <Input
                  value={campaignCode}
                  onChange={(e) => setCampaignCode(e.target.value)}
                  placeholder="VD: SERVICE-2026-12"
                  maxLength={48}
                />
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
                  {isVoluntary ? 'Tùy chọn cho quỹ đóng góp.' : 'Bắt buộc với khoản thu MANDATORY.'}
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
          <Button variant="ghost" mr={3} onClick={onClose}>
            Đóng
          </Button>
          <Button colorScheme="brand" type="submit" isLoading={submitting}>
            {isEditing ? 'Lưu thay đổi' : 'Tạo đợt thu'}
          </Button>
        </ModalFooter>
      </ModalContent>
    </Modal>
  );
}
