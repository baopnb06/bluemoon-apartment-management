import { useMemo, useState } from 'react';
import {
  Alert, AlertIcon, Button, Center, Image, Modal, ModalBody, ModalCloseButton,
  ModalContent, ModalFooter, ModalHeader, ModalOverlay, SimpleGrid, Spinner, Stack, Text, useToast,
} from '@chakra-ui/react';
import { buildVietQrImageUrl, buildVietQrTransferInfo, VIET_QR_ACCOUNT } from 'utils/vietQr';

const formatVnd = (amount) => `${Number(amount).toLocaleString('vi-VN')} ₫`;

export default function VietQrModal({ amount, apartmentNumber, paymentReference, title, onClose }) {
  const toast = useToast();
  const [imageLoading, setImageLoading] = useState(true);
  const [imageError, setImageError] = useState(false);
  const transferInfo = useMemo(
    () => buildVietQrTransferInfo(apartmentNumber, paymentReference),
    [apartmentNumber, paymentReference]
  );
  const imageUrl = useMemo(
    () => buildVietQrImageUrl(amount, apartmentNumber, paymentReference),
    [amount, apartmentNumber, paymentReference]
  );
  const details = [
    ['Ngân hàng', 'Vietcombank'],
    ['Số tài khoản', VIET_QR_ACCOUNT.accountNo],
    ['Chủ tài khoản', VIET_QR_ACCOUNT.accountName],
    ['Số tiền', formatVnd(amount)],
    ['Nội dung chuyển khoản', transferInfo],
  ];

  async function copy(value, label) {
    try {
      await navigator.clipboard.writeText(String(value));
      toast({ title: `Đã sao chép ${label}.`, status: 'success', duration: 2000 });
    } catch {
      toast({ title: 'Không thể sao chép tự động.', description: 'Bạn có thể chọn và sao chép nội dung hiển thị.', status: 'warning' });
    }
  }

  return (
    <Modal isOpen onClose={onClose} size={{ base: 'full', sm: 'lg' }} scrollBehavior="inside">
      <ModalOverlay />
      <ModalContent>
        <ModalHeader pr="12">Thanh toán QR{title ? ` · ${title}` : ''}</ModalHeader>
        <ModalCloseButton />
        <ModalBody>
          <Stack spacing="4">
            <Center minH="240px" flexDirection="column">
              {imageLoading && !imageError && <Center py="8" role="status"><Spinner mr="3" />Đang tải mã QR…</Center>}
              {imageError ? (
                <Alert status="warning"><AlertIcon />Không tải được ảnh QR. Bạn vẫn có thể chuyển khoản thủ công bằng thông tin bên dưới.</Alert>
              ) : (
                <Image
                  src={imageUrl}
                  alt="Mã VietQR chuyển khoản BlueMoon"
                  boxSize="260px"
                  maxW="100%"
                  objectFit="contain"
                  display={imageLoading ? 'none' : 'block'}
                  onLoad={() => setImageLoading(false)}
                  onError={() => { setImageLoading(false); setImageError(true); }}
                />
              )}
            </Center>
            <SimpleGrid as="dl" columns={{ base: 1, sm: 2 }} spacing="3">
              {details.map(([label, value]) => (
                <Stack key={label} spacing="1" minW="0">
                  <Text as="dt" fontSize="sm" color="gray.500">{label}</Text>
                  <Stack direction="row" align="start" justify="space-between">
                    <Text as="dd" fontWeight="semibold" overflowWrap="anywhere">{value}</Text>
                    <Button size="xs" variant="ghost" onClick={() => copy(value, label)}>Copy</Button>
                  </Stack>
                </Stack>
              ))}
            </SimpleGrid>
            <Alert status="info">
              <AlertIcon />
              Quét mã bằng ứng dụng ngân hàng bất kỳ (hệ thống tự điền sẵn số tiền và nội dung). Sau khi chuyển khoản thành công, trạng thái sẽ cập nhật sang Đã thanh toán sau khi Ban quản trị đối chiếu sao kê.
            </Alert>
          </Stack>
        </ModalBody>
        <ModalFooter gap="2">
          <Button variant="outline" onClick={() => copy(details.map(([label, value]) => `${label}: ${value}`).join('\n'), 'thông tin chuyển khoản')}>Copy tất cả</Button>
          <Button onClick={onClose}>Đóng</Button>
        </ModalFooter>
      </ModalContent>
    </Modal>
  );
}
