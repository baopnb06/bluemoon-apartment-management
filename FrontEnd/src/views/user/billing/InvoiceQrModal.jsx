import { useEffect, useState } from 'react';
import { extractApiError, fetchInvoiceQr } from './residentBillingApi';
import VietQrModal from './VietQrModal';

export default function InvoiceQrModal({ invoice, onClose }) {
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

  return <VietQrModal qr={qr} error={error} onRetry={() => setAttempt((count) => count + 1)} onClose={onClose} />;
}
