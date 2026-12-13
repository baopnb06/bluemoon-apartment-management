import React, { useEffect, useState } from 'react';
import {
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
  Stack,
  Switch,
  Textarea,
  useToast,
} from '@/bluemoon/ui';
import { createFeeType, extractApiError, updateFeeType } from '@/bluemoon/views/admin/feeCampaigns/feeCampaignApi';

const BASIS_OPTIONS_BY_OBLIGATION = {
  MANDATORY: [
    { value: 'AREA', label: 'Theo diện tích' },
    { value: 'VEHICLE_COUNT', label: 'Theo số lượng xe' },
    { value: 'PROVIDER_AMOUNT', label: 'Nhập số tiền' },
  ],
  VOLUNTARY: [
    { value: 'OPEN_CONTRIBUTION', label: 'Đóng góp tự nguyện' },
  ],
};

const hasMeaningfulText = (value) => /[\p{L}\p{N}]/u.test(value) && !/[<>]/.test(value);

export default function FeeTypeModal({ isOpen, onClose, editingFeeType, onSaved }) {
  const toast = useToast();
  const isEditing = Boolean(editingFeeType);

  const [code, setCode] = useState('');
  const [name, setName] = useState('');
  const [obligation, setObligation] = useState('MANDATORY');
  const [calculationBasis, setCalculationBasis] = useState('AREA');
  const [description, setDescription] = useState('');
  const [active, setActive] = useState(true);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!isOpen) return;
    if (editingFeeType) {
      setCode(editingFeeType.code || '');
      setName(editingFeeType.name || '');
      setObligation(editingFeeType.obligation || 'MANDATORY');
      setCalculationBasis(editingFeeType.calculationBasis || 'AREA');
      setDescription(editingFeeType.description || '');
      setActive(Boolean(editingFeeType.active));
    } else {
      setCode('');
      setName('');
      setObligation('MANDATORY');
      setCalculationBasis('AREA');
      setDescription('');
      setActive(true);
    }
  }, [isOpen, editingFeeType]);

  const handleObligationChange = (nextObligation) => {
    setObligation(nextObligation);
    const options = BASIS_OPTIONS_BY_OBLIGATION[nextObligation] || [];
    if (options.length > 0 && !options.some((item) => item.value === calculationBasis)) {
      setCalculationBasis(options[0].value);
    }
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (!name.trim() || !hasMeaningfulText(name.trim())
      || (description.trim() && !hasMeaningfulText(description.trim()))) {
      toast({ title: 'Vui lòng nhập tên loại phí.', status: 'warning', duration: 3000, isClosable: true });
      return;
    }
    if (!isEditing && !/^[A-Za-z0-9_]{2,32}$/.test(code.trim())) {
      toast({
        title: 'Mã loại phí không hợp lệ.',
        description: 'Chỉ gồm chữ, số và dấu gạch dưới (2-32 ký tự).',
        status: 'warning',
        duration: 3500,
        isClosable: true,
      });
      return;
    }

    setSubmitting(true);
    try {
      if (isEditing) {
        await updateFeeType(editingFeeType.code, {
          name: name.trim(),
          description: description.trim() || null,
          active,
        });
        toast({ title: 'Đã cập nhật loại phí.', status: 'success', duration: 2500, isClosable: true });
      } else {
        await createFeeType({
          code: code.trim().toUpperCase(),
          name: name.trim(),
          obligation,
          calculationBasis,
          description: description.trim() || null,
          active,
        });
        toast({ title: 'Đã tạo loại phí mới.', status: 'success', duration: 2500, isClosable: true });
      }
      onSaved();
      onClose();
    } catch (error) {
      toast({
        title: 'Không thể lưu loại phí',
        description: extractApiError(error),
        status: 'error',
        duration: 4000,
        isClosable: true,
      });
    } finally {
      setSubmitting(false);
    }
  };

  const basisOptions = (BASIS_OPTIONS_BY_OBLIGATION[obligation] || [])
    .filter((option) => isEditing || option.value !== 'VEHICLE_COUNT');

  return (
    <Modal isOpen={isOpen} onClose={onClose} size="lg">
      <ModalOverlay />
      <ModalContent as="form" onSubmit={handleSubmit}>
        <ModalHeader>{isEditing ? `Cập nhật loại phí ${editingFeeType.code}` : 'Tạo loại phí mới'}</ModalHeader>
        <ModalCloseButton />
        <ModalBody>
          <Stack spacing={4}>
            <FormControl isRequired isDisabled={isEditing}>
              <FormLabel>Mã loại phí</FormLabel>
              <Input
                value={code}
                onChange={(e) => setCode(e.target.value.toUpperCase())}
                placeholder="VD: SERVICE_EXTRA"
                maxLength={32}
              />
              <FormHelperText>Không thể đổi mã sau khi tạo.</FormHelperText>
            </FormControl>

            <FormControl isRequired>
              <FormLabel>Tên loại phí</FormLabel>
              <Input
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="VD: Phí dịch vụ chung cư"
                maxLength={120}
              />
            </FormControl>

            <FormControl isRequired isDisabled={isEditing}>
              <FormLabel>Nghĩa vụ</FormLabel>
              <Select value={obligation} onChange={(e) => handleObligationChange(e.target.value)}>
                <option value="MANDATORY">Bắt buộc</option>
                <option value="VOLUNTARY">Tự nguyện</option>
              </Select>
            </FormControl>

            <FormControl isRequired isDisabled={isEditing}>
              <FormLabel>Cách tính</FormLabel>
              <Select value={calculationBasis} onChange={(e) => setCalculationBasis(e.target.value)}>
                {basisOptions.map((option) => (
                  <option key={option.value} value={option.value}>
                    {option.label}
                  </option>
                ))}
              </Select>
              {isEditing && (
                <FormHelperText>Nghĩa vụ và cách tính bị khóa để bảo toàn lịch sử đợt thu.</FormHelperText>
              )}
            </FormControl>

            <FormControl>
              <FormLabel>Mô tả</FormLabel>
              <Textarea
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="Ghi chú phạm vi áp dụng loại phí"
                maxLength={500}
              />
            </FormControl>

            <FormControl display="flex" alignItems="center" justifyContent="space-between">
              <FormLabel mb="0">Đang kích hoạt</FormLabel>
              <Switch isChecked={active} onChange={(e) => setActive(e.target.checked)} colorScheme="brand" />
            </FormControl>
          </Stack>
        </ModalBody>
        <ModalFooter>
          <Button variant="ghost" mr={3} onClick={onClose}>
            Hủy
          </Button>
          <Button colorScheme="brand" type="submit" isLoading={submitting}>
            {isEditing ? 'Lưu thay đổi' : 'Tạo loại phí'}
          </Button>
        </ModalFooter>
      </ModalContent>
    </Modal>
  );
}
