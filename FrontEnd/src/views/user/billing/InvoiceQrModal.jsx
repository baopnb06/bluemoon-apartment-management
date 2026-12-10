import { useEffect, useState } from 'react';
import {
  Alert, AlertIcon, Button, Center, Image, Modal, ModalBody, ModalCloseButton, ModalContent,
  ModalFooter, ModalHeader, ModalOverlay, SimpleGrid, Spinner, Stack, Text, useToast,
} from '@chakra-ui/react';
import { extractApiError, fetchInvoiceQr } from './residentBillingApi';

export default function InvoiceQrModal({ invoice, onClose }) {
  const toast = useToast();
  const [qr, setQr] = useState(null);
  const [error, setError] = useState('');
  const [attempt, setAttempt] = useState(0);
  const invoiceId = invoice.id;

  useEffect(() => {
    const request = new AbortController();
    setQr(null);
    setError('');
    fetchInvoiceQr(invoiceId, request.signal)
      .then((result) => { if (!request.signal.aborted) setQr(result); })
      .catch((failure) => {
        if (!request.signal.aborted) setError(extractApiError(failure, 'Không thể tải mã thanh toán QR.'));
      });
    return () => request.abort();
  }, [invoiceId, attempt]);

  const fields = qr ? [
    ['Ngân hàng', qr.bankName],
    ['Chủ tài khoản', qr.accountName],
    ['Số tài khoản', qr.accountNumber],
    ['Số tiền', `${Number(qr.amount).toLocaleString('vi-VN')} ₫`],
    ['Nội dung chuyển khoản', qr.transferReference],
  ] : [];
  const imageUrl = qr ? `data:image/png;base64,${qr.pngBase64}` : undefined;

  async function copyDetails() {
    const details = fields.map(([label, value]) => `${label}: ${value}`).join('\n');
    try {
      await navigator.clipboard.writeText(details);
      toast({ title: 'Đã sao chép thông tin chuyển khoản', status: 'success' });
    } catch {
      toast({ title: 'Không thể sao chép tự động', description: 'Bạn có thể chọn và sao chép thông tin hiển thị.', status: 'warning' });
    }
  }

  return (
    <Modal isOpen onClose={onClose} size={{ base: 'full', sm: 'lg' }} scrollBehavior="inside">
      <ModalOverlay />
      <ModalContent>
        <ModalHeader pr="12">Thanh toán QR</ModalHeader>
        <ModalCloseButton />
        <ModalBody>
          {!qr && !error && <Center py="12" role="status"><Spinner mr="3" />Đang tải mã QR…</Center>}
          {error && <Stack>
            <Alert status="error"><AlertIcon />{error}</Alert>
            <Button alignSelf="start" onClick={() => setAttempt(attempt + 1)}>Thử lại</Button>
          </Stack>}
          {qr && <Stack spacing="4">
            <Text fontWeight="semibold">Hóa đơn {qr.invoiceNumber}</Text>
            <Image src={imageUrl} alt="Mã VietQR chuyển khoản hóa đơn" boxSize="230px" maxW="100%" objectFit="contain" alignSelf="center" />
            <SimpleGrid as="dl" columns={{ base: 1, sm: 2 }} spacing="2">
              {fields.map(([label, value]) => <Stack key={label} spacing="0">
                <Text as="dt" fontSize="sm">{label}</Text>
                <Text as="dd" fontWeight="semibold" overflowWrap="anywhere">{value}</Text>
              </Stack>)}
            </SimpleGrid>
            <Text fontSize="sm">Quét mã trong ứng dụng ngân hàng hoặc tải ảnh để mở từ thư viện ảnh. Kiểm tra người nhận, số tiền và giữ nguyên nội dung chuyển khoản.</Text>
            <Alert status="info"><AlertIcon />Sau khi chuyển, chờ Ban quản trị đối chiếu sao kê. Kết quả sẽ xuất hiện trong lịch sử thanh toán.</Alert>
          </Stack>}
        </ModalBody>
        <ModalFooter>
          {qr && <Stack w="full" direction={{ base: 'column', sm: 'row' }} justify="flex-end">
            <Button onClick={copyDetails}>Sao chép thông tin</Button>
            <Button as="a" href={imageUrl} download={`VietQR-${qr.transferReference}.png`} colorScheme="blue">Tải mã QR</Button>
          </Stack>}
        </ModalFooter>
      </ModalContent>
    </Modal>
  );
}
