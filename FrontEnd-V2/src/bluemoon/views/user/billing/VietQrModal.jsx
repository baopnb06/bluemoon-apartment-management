import {
  Alert, AlertIcon, Button, Center, Image, Modal, ModalBody, ModalCloseButton,
  ModalContent, ModalFooter, ModalHeader, ModalOverlay, SimpleGrid, Spinner, Stack, Text, useToast,
} from '@/bluemoon/ui';
import { formatVnd } from '@/bluemoon/utils/formatters';
import { vietQrImageSource } from '@/bluemoon/utils/vietQr';

export default function VietQrModal({ qr, error, onRetry, onClose, retrying }) {
  const toast = useToast();
  const imageUrl = vietQrImageSource(qr?.pngBase64);
  const demo = qr?.mode === 'DEMO';
  const demoWarning = 'Thanh toán mô phỏng — Không phát sinh giao dịch ngân hàng thật';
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
    <Modal isOpen onClose={onClose} size="lg" scrollBehavior="inside">
      <ModalOverlay />
      <ModalContent>
        <ModalHeader pr="12">Thanh toán QR</ModalHeader>
        <ModalCloseButton />
        <ModalBody>
          {!qr && !error && <Center py="8" role="status"><Spinner mr="3" />Đang tải mã QR…</Center>}
          {error && <Stack>
            <Alert status="error"><AlertIcon />{error}</Alert>
            <Button alignSelf="start" isLoading={retrying} onClick={onRetry}>Thử lại</Button>
          </Stack>}
          {qr && <Stack spacing="4">
            <Text fontWeight="semibold" overflowWrap="anywhere">{qr.campaignName ? `Đóng góp cho ${qr.campaignName} · ${qr.invoiceNumber}` : `Hóa đơn ${qr.invoiceNumber}`}</Text>
            {imageUrl && <Image src={imageUrl} alt={demo ? 'Mã QR mở thanh toán mô phỏng' : 'Mã VietQR chuyển khoản hóa đơn'} w="230px" aspectRatio="1"
              maxW="100%" objectFit="contain" alignSelf="center" />}
            {demo ? <>
              <Alert status="warning"><AlertIcon />{demoWarning}</Alert>
              <Text>Số tiền mô phỏng {formatVnd(qr.amount)}</Text>
              <Text fontSize="sm">{qr.campaignName ? 'Quét mã hoặc mở đường dẫn bằng tài khoản cư dân đã tạo mã QR.' : 'Quét bằng camera hoặc mở đường dẫn và đăng nhập bằng tài khoản cư dân của hộ.'}</Text>
            </> : <><SimpleGrid as="dl" columns={{ base: 1, sm: 2 }} spacing="3">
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
            </>}
          </Stack>}
        </ModalBody>
        <ModalFooter>
          <Stack direction={{ base: 'column', sm: 'row' }} gap="2">
            {demo && <Button as="a" href={qr.paymentUrl} target="_blank" rel="noopener noreferrer" colorScheme="blue">Mở thanh toán mô phỏng</Button>}
            {qr && !demo && <Button variant="outline" onClick={() => copy(details.map(([label, value]) => `${label}: ${value}`).join('\n'))}>
              Sao chép tất cả
            </Button>}
            {imageUrl && !demo && <Button as="a" href={imageUrl} download={`VietQR-${qr.transferReference}.png`} colorScheme="blue">Tải mã QR</Button>}
            <Button onClick={onClose}>Đóng</Button>
          </Stack>
        </ModalFooter>
      </ModalContent>
    </Modal>
  );
}
