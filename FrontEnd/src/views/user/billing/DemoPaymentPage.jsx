import { useEffect, useRef, useState } from 'react';
import { Alert, AlertIcon, Box, Button, Heading, Spinner, Stack, Text } from '@chakra-ui/react';
import { Link, useParams } from 'react-router-dom';
import AuthGuard from 'authguard/AuthGuard';
import { HorizonLogo } from 'components/icons/Icons';
import { EnumBadge, formatPeriod, formatVnd } from 'utils/formatters';
import { confirmDemoInvoice, extractApiError, fetchDemoInvoice } from './residentBillingApi';

export default function DemoPaymentPage() {
  const { token } = useParams();
  if (!/^[A-Za-z0-9_-]{43}$/.test(token)) return <Text p={6}>Đường dẫn thanh toán không hợp lệ.</Text>;
  return <AuthGuard requiredRole="ROLE_USER" signInPath={`/auth/sign-in?demoToken=${token}`}>
    <DemoPayment key={token} token={token} />
  </AuthGuard>;
}

function DemoPayment({ token }) {
  const [invoice, setInvoice] = useState(null);
  const [receipt, setReceipt] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const confirming = useRef(false);

  useEffect(() => {
    const request = new AbortController();
    fetchDemoInvoice(token, request.signal)
      .then((data) => { if (!request.signal.aborted) setInvoice(data); })
      .catch((failure) => {
        if (!request.signal.aborted) setError(extractApiError(failure, 'Không tải được hóa đơn mô phỏng.'));
      });
    return () => request.abort();
  }, [token]);

  async function confirm() {
    if (confirming.current) return;
    confirming.current = true;
    setBusy(true);
    setError('');
    try {
      setReceipt(await confirmDemoInvoice(token));
    } catch (failure) {
      setError(extractApiError(failure, 'Không thể xác nhận thanh toán mô phỏng.'));
    } finally {
      confirming.current = false;
      setBusy(false);
    }
  }

  const details = invoice ? [
    ['Mã hóa đơn', invoice.invoiceNumber],
    ['Mã căn hộ', invoice.apartmentNumber || '—'],
    ['Kỳ thanh toán', invoice.billingPeriods.map(formatPeriod).join(', ') || '—'],
    ['Nội dung thanh toán', invoice.description],
    ['Tổng số tiền', formatVnd(invoice.amount)],
    ['Trạng thái hóa đơn', <EnumBadge value={receipt?.status || invoice.status} />],
  ] : [];

  return <Box as="main" maxW="md" mx="auto" p={{ base: 5, md: 8 }} mt={{ base: 4, md: 12 }}>
    <Stack spacing={4}>
      <HorizonLogo role="img" aria-label="BlueMoon" w="160px" h="30px" alignSelf="center" />
      <Alert status="warning"><AlertIcon />Thanh toán mô phỏng — Không phát sinh giao dịch ngân hàng thật</Alert>
      {error && <Alert status="error"><AlertIcon />{error}</Alert>}
      {!invoice && !error && <Spinner label="Đang tải hóa đơn" />}
      {invoice && <>
        {receipt && <Heading size="md">Kết quả thanh toán</Heading>}
        <Stack as="dl" spacing={3} borderWidth={1} borderRadius="lg" p={4} m={0}>
          {details.map(([label, value]) => (
            <Box key={label}>
              <Text as="dt" fontSize="sm" color="gray.500">{label}</Text>
              <Box as="dd" m={0} fontWeight="semibold" overflowWrap="anywhere">{value}</Box>
            </Box>
          ))}
        </Stack>
        {receipt && <Alert status="success"><AlertIcon />Biên nhận {receipt.receiptNumber}</Alert>}
        {!receipt && invoice.status === 'ISSUED' &&
          <Button colorScheme="blue" isLoading={busy} onClick={confirm}>Xác nhận chuyển tiền</Button>}
      </>}
      {receipt && <Button as={Link} to="/user/payment" variant="outline">Về danh sách hóa đơn</Button>}
    </Stack>
  </Box>;
}
