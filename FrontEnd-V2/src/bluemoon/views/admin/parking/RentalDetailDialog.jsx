import {
  Button, Modal, ModalBody, ModalCloseButton, ModalContent, ModalFooter, ModalHeader, ModalOverlay,
  SimpleGrid, Spinner, Text,
} from '@/bluemoon/ui';
import { useState } from 'react';
import api from '@/bluemoon/api';
import { businessToday, errorMessage, formatDate, types } from '@/bluemoon/views/admin/vehicles/vehicleDisplay';
import { DetailField, LoadError, StatusBadge } from '@/bluemoon/views/admin/parking/ParkingComponents';
import { rentalPeriod, rentalsEndpoint, rentalStatuses, useParkingQuery } from '@/bluemoon/views/admin/parking/parkingDisplay';

const actionLabels = { activate: 'Kích hoạt', end: 'Kết thúc', cancel: 'Hủy đặt chỗ' };

export default function RentalDetailDialog({ id, close, onSaved }) {
  const url = rentalsEndpoint + '/' + id;
  const result = useParkingQuery(url);
  const [action, setAction] = useState(null);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const rental = result.data;
  const today = businessToday();
  const endDate = rental?.endsOn && rental.endsOn < today ? rental.endsOn : today;
  const actionMessage = {
    activate: 'Hợp đồng có hiệu lực từ hôm nay.',
    end: 'Hợp đồng hết hiệu lực từ ' + formatDate(endDate) + '.',
    cancel: 'Vị trí sẽ được giải phóng trong khoảng ngày đã đặt.',
  };

  function choose(next) {
    setAction(next);
    setError('');
  }

  async function confirm() {
    if (!action || saving) return;
    setSaving(true);
    setError('');
    try {
      await api.put(url + '/' + action, action === 'end' ? { endsOn: endDate } : undefined);
      onSaved();
    } catch (error) {
      setError(errorMessage(error));
    } finally {
      setSaving(false);
    }
  }

  return <Modal isOpen onClose={close} closeOnOverlayClick={!saving} closeOnEsc={!saving} size="lg">
    <ModalOverlay /><ModalContent>
      <ModalHeader>{action ? actionLabels[action] : 'Chi tiết hợp đồng'}</ModalHeader>
      <ModalCloseButton isDisabled={saving} />
      <ModalBody>
        <LoadError error={result.error || error} retry={result.error ? result.reload : undefined} />
        {result.loading && <Spinner label="Đang tải hợp đồng" />}
        {rental && <SimpleGrid columns={{ base: 1, sm: 2 }} spacing={4}>
          <DetailField label="Vị trí">{rental.lotCode}</DetailField>
          <DetailField label="Phương tiện">{rental.licensePlate} · {types[rental.vehicleType]}</DetailField>
          <DetailField label="Hộ">{rental.householdCode}</DetailField>
          <DetailField label="Trạng thái"><StatusBadge values={rentalStatuses} value={rental.status} /></DetailField>
          <DetailField label="Từ ngày">{formatDate(rental.startsOn)}</DetailField>
          <DetailField label="Đến trước ngày">{formatDate(rental.endsOn)}</DetailField>
          <DetailField label="Hiệu lực">{rentalPeriod(rental, today)}</DetailField>
        </SimpleGrid>}
        {action && <Text mt={4}>{actionMessage[action]}</Text>}
      </ModalBody>
      <ModalFooter gap={2} flexWrap="wrap">
        {!action && <>
          <Button variant="ghost" onClick={close}>Đóng</Button>
          {rental?.canCancel && <Button variant="outline" colorScheme="red" onClick={() => choose('cancel')}>Hủy đặt chỗ</Button>}
          {rental?.canEnd && <Button colorScheme="orange" onClick={() => choose('end')}>Kết thúc</Button>}
          {rental?.canActivate && <Button variant="brand" onClick={() => choose('activate')}>Kích hoạt</Button>}
        </>}
        {action && <>
          <Button variant="ghost" onClick={() => choose(null)} isDisabled={saving}>Quay lại</Button>
          <Button colorScheme={action === 'activate' ? 'blue' : 'orange'} onClick={confirm} isLoading={saving}>Xác nhận</Button>
        </>}
      </ModalFooter>
    </ModalContent>
  </Modal>;
}
