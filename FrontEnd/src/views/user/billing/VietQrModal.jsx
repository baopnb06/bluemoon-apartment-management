import {
  Alert, AlertIcon, Button, Center, Image, Modal, ModalBody, ModalCloseButton,
  ModalContent, ModalFooter, ModalHeader, ModalOverlay, SimpleGrid, Spinner, Stack, Text, useToast,
} from '@chakra-ui/react';
import { formatVnd } from 'utils/formatters';
import { vietQrImageSource } from 'utils/vietQr';

export default function VietQrModal({ qr, error, onRetry, onClose }) {
  const toast = useToast();
  const imageUrl = vietQrImageSource(qr?.pngBase64);
  const details = qr ? [
    ['Ngân hàng', qr.bankName],
    ['Số tài khoản', qr.accountNumber],
    ['Chủ tài khoản', qr.accountName],
    ['Số tiền', formatVnd(qr.amount)],
    ['Nội dung chuyển khoản', qr.transferReference],
  ] : [];

  async function copy(value) {
    try {
      await navigator.clipboard.writeText(String(value));
      toast({ title: 'Đã sao chép thông tin chuyển khoản.', status: 'success', duration: 2000 });
    } catch {
      toast({ title: 'Không thể sao chép tự động.', description: 'Bạn có thể chọn và sao chép nội dung hiển thị.', status: 'warning' });
    }
  }

  return (
    <Modal isOpen onClose={onClose} size={{ base: 'full', sm: 'lg' }} scrollBehavior="inside">
      <ModalOverlay />
      <ModalContent>
        <ModalHeader pr="12">Thanh toán QR</ModalHeader>
        <ModalCloseButton />
        <ModalBody>
          {!qr && !error && <Center py="8" role="status"><Spinner mr="3" />Đang tải mã QR…</Center>}
          {error && <Stack>
            <Alert status="error"><AlertIcon />{error}</Alert>
            <Button alignSelf="start" onClick={onRetry}>Thử lại</Button>
          </Stack>}
          {qr && <Stack spacing="4">
            <Text fontWeight="semibold" overflowWrap="anywhere">Hóa đơn {qr.invoiceNumber}</Text>
            {imageUrl && <Image src={imageUrl} alt="Mã VietQR chuyển khoản hóa đơn" boxSize="230px"
              maxW="100%" objectFit="contain" alignSelf="center" />}
            <SimpleGrid as="dl" columns={{ base: 1, sm: 2 }} spacing="3">
              {details.map(([label, value]) => (
                <Stack key={label} spacing="1" minW="0">
                  <Text as="dt" fontSize="sm" color="gray.500">{label}</Text>
                  <Stack direction="row" align="start" justify="space-between">
                    <Text as="dd" fontWeight="semibold" overflowWrap="anywhere">{value}</Text>
                    <Button size="xs" variant="ghost" onClick={() => copy(value)} aria-label={`Sao chép ${label}`}>Sao chép</Button>
                  </Stack>
                </Stack>
              ))}
            </SimpleGrid>
            <Text fontSize="sm">Kiểm tra người nhận, số tiền và giữ nguyên nội dung chuyển khoản.</Text>
            <Alert status="info"><AlertIcon />Sau khi chuyển khoản, chờ Ban quản trị đối chiếu sao kê. Kết quả sẽ xuất hiện trong lịch sử thanh toán.</Alert>
          </Stack>}
        </ModalBody>
        <ModalFooter>
          <Stack direction={{ base: 'column', sm: 'row' }} gap="2">
            {qr && <Button variant="outline" onClick={() => copy(details.map(([label, value]) => `${label}: ${value}`).join('\n'))}>
              Sao chép tất cả
            </Button>}
            {imageUrl && <Button as="a" href={imageUrl} download={`VietQR-${qr.transferReference}.png`} colorScheme="blue">Tải mã QR</Button>}
            <Button onClick={onClose}>Đóng</Button>
          </Stack>
        </ModalFooter>
      </ModalContent>
    </Modal>
  );
}
