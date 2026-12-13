import { useEffect, useState } from 'react';
import { extractApiError, fetchDemoStatus, fetchInvoiceQr } from '@/bluemoon/views/user/billing/residentBillingApi';
import VietQrModal from '@/bluemoon/views/user/billing/VietQrModal';

export default function InvoiceQrModal({ invoice, onClose, onDemoSettled }) {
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

  useDemoQrStatus(qr, setQr, setError, onDemoSettled);
  return <VietQrModal qr={qr} error={error} onRetry={() => setAttempt((count) => count + 1)} onClose={onClose} />;
}

export function useDemoQrStatus(qr, setQr, setError, onDemoSettled) {
  useEffect(() => {
    if (qr?.mode !== 'DEMO' || !qr.token || !qr.expiresAt) return;
    const request = new AbortController();
    let poll;
    const remaining = Math.max(0, Date.parse(qr.expiresAt) - Date.now());
    const expire = () => {
      request.abort();
      clearTimeout(poll);
      setQr(null);
      setError('Đường dẫn đã hết hạn. Tạo mã QR mới để tiếp tục.');
    };
    const deadline = setTimeout(expire, remaining);
    async function check() {
      try {
        const { status } = await fetchDemoStatus(qr.token, request.signal);
        if (request.signal.aborted) return;
        if (status === 'PAID' || status === 'CANCELLED') {
          clearTimeout(deadline);
          onDemoSettled?.(status);
          return;
        }
      } catch (failure) {
        if (request.signal.aborted) return;
        const status = failure.response?.status;
        if (status === 410) { expire(); return; }
        if (status === 401 || status === 403 || status === 404) {
          clearTimeout(deadline);
          setQr(null);
          setError(extractApiError(failure, 'Không thể theo dõi giao dịch mô phỏng.'));
          return;
        }
      }
      poll = setTimeout(check, 2000);
    }
    poll = setTimeout(check, 2000);
    return () => {
      request.abort();
      clearTimeout(poll);
      clearTimeout(deadline);
    };
  }, [qr, setQr, setError, onDemoSettled]);
}
