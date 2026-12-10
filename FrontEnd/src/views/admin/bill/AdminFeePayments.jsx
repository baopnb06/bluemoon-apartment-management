import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Box, Button, FormControl, FormLabel, Input, Select, Table, Tbody, Td, Text, Th, Thead, Tr, useToast,
} from '@chakra-ui/react';
import { CompactId, EnumBadge, formatVnd } from 'utils/formatters';

const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;
const authHeaders = () => ({ Authorization: `Bearer ${localStorage.getItem('token')}` });
const vietnamToday = () => new Intl.DateTimeFormat('sv-SE', {
  timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit',
}).format(new Date());

export default function AdminFeePayments({ initialBill, onInitialized = () => {} }) {
  const toast = useToast();
  const [target, setTarget] = useState('invoice');
  const [targetId, setTargetId] = useState('');
  const [payerId, setPayerId] = useState('');
  const [amount, setAmount] = useState('');
  const [paidOn, setPaidOn] = useState(vietnamToday);
  const [method, setMethod] = useState('CASH');
  const [reference, setReference] = useState('');
  const [history, setHistory] = useState([]);
  const [historyFilter, setHistoryFilter] = useState('');
  const [receipt, setReceipt] = useState(null);
  const [busy, setBusy] = useState(false);
  const pendingPayment = useRef(null);
  const [invoices, setInvoices] = useState([]);
  const [invoiceSearch, setInvoiceSearch] = useState('');
  const [payers, setPayers] = useState([]);
  const payerRequest = useRef(0);

  useEffect(() => {
    if (!initialBill) return;
    setTarget('bill'); setTargetId(String(initialBill.id)); setAmount(String(initialBill.amountDue || ''));
    onInitialized();
  }, [initialBill, onInitialized]);

  const loadHistory = useCallback(async () => {
    const response = await fetch(`${API_BASE_URL}/api/admin/payments`, { headers: authHeaders() });
    if (response.ok) setHistory(await response.json());
  }, []);

  const loadInvoices = useCallback(async () => {
    const response = await fetch(`${API_BASE_URL}/api/admin/invoices?status=ISSUED`, { headers: authHeaders() });
    if (!response.ok) throw new Error('Không tải được danh sách hóa đơn còn phải thu.');
    setInvoices(await response.json());
  }, []);

  useEffect(() => {
    loadHistory();
    loadInvoices().catch((error) => toast({ title: 'Không tải được hóa đơn', description: error.message, status: 'error' }));
  }, [loadHistory, loadInvoices, toast]);

  const filteredInvoices = useMemo(() => {
    const query = invoiceSearch.trim().toLowerCase();
    if (!query) return invoices;
    return invoices.filter((invoice) =>
      `${invoice.invoiceNumber} ${invoice.householdCode} ${invoice.apartmentNumber} ${invoice.totalAmount}`
        .toLowerCase().includes(query));
  }, [invoiceSearch, invoices]);

  async function selectInvoice(id, date = paidOn) {
    const requestId = ++payerRequest.current;
    setTargetId(id);
    setPayers([]);
    setPayerId('');
    const invoice = invoices.find((item) => String(item.id) === id);
    setAmount(invoice?.totalAmount || '');
    if (!invoice || !date) return;
    try {
      const response = await fetch(`${API_BASE_URL}/api/admin/invoices/${id}/payers?paidOn=${encodeURIComponent(date)}`, { headers: authHeaders() });
      if (!response.ok) throw new Error(await response.text());
      let options = await response.json();
      if (requestId !== payerRequest.current) return;
      if (!options.length && invoice.payerResidentId) {
        options = [{ id: invoice.payerResidentId, fullName: invoice.payerResidentName || 'Người thanh toán mặc định', defaultPayer: true }];
      }
      setPayers(options);
      const preferred = options.find((item) => item.defaultPayer) || options[0];
      if (preferred) setPayerId(String(preferred.id));
      else toast({ title: 'Chưa có người nộp hợp lệ cho ngày đã chọn', status: 'warning', duration: 6000 });
    } catch (error) {
      if (requestId !== payerRequest.current) return;
      toast({ title: 'Không tải được cư dân trong hộ', description: error.message, status: 'error' });
    }
  }

  function changeTarget(nextTarget) {
    payerRequest.current++;
    setTarget(nextTarget);
    setTargetId(''); setPayerId(''); setAmount(''); setPayers([]);
  }

  const submit = async (event) => {
    event.preventDefault(); setBusy(true);
    try {
      const payment = {
        billId: target === 'bill' ? Number(targetId) : null,
        invoiceId: target === 'invoice' ? Number(targetId) : null,
        payerResidentId: Number(payerId), amount: Number(amount), method,
        channel: method === 'CASH' ? 'CASH' : 'TRANSFER',
        externalReference: reference || null, paidOn,
      };
      const payload = JSON.stringify(payment);
      if (pendingPayment.current?.payload !== payload) {
        const key = window.crypto?.randomUUID?.() || `fee-${Date.now()}-${Math.random().toString(36).slice(2)}`;
        pendingPayment.current = { payload, key };
      }
      const response = await fetch(`${API_BASE_URL}/api/admin/payments`, {
        method: 'POST', headers: { ...authHeaders(), 'Content-Type': 'application/json' },
        body: JSON.stringify({ ...payment, idempotencyKey: pendingPayment.current.key }),
      });
      const responseText = await response.text();
      let body;
      try { body = responseText ? JSON.parse(responseText) : null; } catch { body = responseText; }
      if (!response.ok) {
        const message = typeof body === 'string' ? body : body?.detail || body?.message;
        throw new Error(message || `Không thể ghi nhận thanh toán (HTTP ${response.status})`);
      }
      if (body == null) throw new Error('Backend trả về phản hồi rỗng sau khi gửi thanh toán');
      pendingPayment.current = null;
      setReceipt(body); toast({ title: 'Đã ghi nhận thanh toán', status: 'success', duration: 3000 });
      setReference(''); await Promise.all([loadHistory(), loadInvoices()]);
      if (target === 'invoice') { setTargetId(''); setPayerId(''); setAmount(''); setPayers([]); }
      else setAmount('');
    } catch (error) {
      toast({ title: 'Không thể ghi nhận', description: error.message, status: 'error', duration: 5000, isClosable: true });
    } finally { setBusy(false); }
  };

  return <Box mt="24px" p="20px" bg="white" borderRadius="lg" boxShadow="sm">
    <Text fontSize="xl" fontWeight="bold" mb="4">Ghi nhận thanh toán và lịch sử</Text>
    <Box as="form" onSubmit={submit} display="grid" gridTemplateColumns={{ base: '1fr', md: 'repeat(3, 1fr)' }} gap="12px">
      <FormControl><FormLabel>Loại đích</FormLabel><Select value={target} onChange={(event) => changeTarget(event.target.value)}>
        <option value="invoice">Invoice bắt buộc (toàn bộ)</option><option value="bill">Bill tự nguyện</option>
      </Select></FormControl>
      {target === 'invoice' ? <>
        <FormControl gridColumn={{ md: 'span 2' }}>
          <FormLabel>Tìm hóa đơn còn phải thu</FormLabel>
          <Input value={invoiceSearch} onChange={(event) => setInvoiceSearch(event.target.value)}
            placeholder="Tìm mã hóa đơn, hộ, căn hộ hoặc số tiền" mb="2" />
          <Select value={targetId} onChange={(event) => selectInvoice(event.target.value)} placeholder="Chọn hóa đơn">
            {filteredInvoices.map((invoice) => <option key={invoice.id} value={invoice.id}>
              {invoice.invoiceNumber} · {invoice.householdCode || 'Hộ'} · căn {invoice.apartmentNumber || '—'} · {formatVnd(invoice.totalAmount)}
            </option>)}
          </Select>
          {!filteredInvoices.length && <Text fontSize="sm" color="gray.500" mt="1">Không có hóa đơn ISSUED phù hợp.</Text>}
        </FormControl>
        <FormControl isRequired><FormLabel>Người thanh toán</FormLabel><Select value={payerId} onChange={(event) => setPayerId(event.target.value)} placeholder="Chọn cư dân trong hộ" isDisabled={!targetId}>
          {payers.map((payer) => <option key={payer.id} value={payer.id}>
            {payer.fullName}{payer.email ? ` · ${payer.email}` : ''}{payer.defaultPayer ? ' · mặc định' : ''}
          </option>)}
        </Select></FormControl>
        {targetId && !payers.length && <Text gridColumn={{ md: 'span 3' }} color="gray.600" fontSize="sm">Chưa có người nộp hợp lệ cho ngày đã chọn.</Text>}
      </> : <>
        <FormControl isRequired><FormLabel>Bill ID</FormLabel><Input type="number" min="1" value={targetId} onChange={(event) => setTargetId(event.target.value)} /></FormControl>
        <FormControl isRequired><FormLabel>Payer resident ID</FormLabel><Input type="number" min="1" value={payerId} onChange={(event) => setPayerId(event.target.value)} /></FormControl>
      </>}
      <FormControl isRequired><FormLabel>{target === 'bill' ? 'Số tiền đóng góp' : 'Số tiền toàn phần'}</FormLabel><Input type="number" min="1" step="1" value={amount}
        onChange={(event) => target === 'bill' && setAmount(event.target.value)} isReadOnly={target === 'invoice'} /></FormControl>
      <FormControl isRequired>
        <FormLabel htmlFor="payment-paid-on">Ngày nộp</FormLabel>
        <Input id="payment-paid-on" type="date" min="1000-01-01" max={vietnamToday()} value={paidOn}
          onChange={(event) => {
            const date = event.target.value;
            setPaidOn(date);
            if (target === 'invoice' && targetId) selectInvoice(targetId, date);
          }} />
      </FormControl>
      <FormControl><FormLabel>Phương thức</FormLabel><Select value={method} onChange={(event) => setMethod(event.target.value)}>
        <option value="CASH">Tiền mặt</option><option value="BANK_TRANSFER">Chuyển khoản đã xác minh</option>
      </Select></FormControl>
      <FormControl isDisabled={method === 'CASH'}><FormLabel>Mã tham chiếu chuyển khoản</FormLabel><Input value={reference} onChange={(event) => setReference(event.target.value)} placeholder="Nhập mã giao dịch ngân hàng" /></FormControl>
      <Button type="submit" colorScheme="blue" isLoading={busy} alignSelf="end"
        isDisabled={!targetId || !payerId || !amount || !paidOn || paidOn > vietnamToday()}>Ghi nhận</Button>
    </Box>
    <Text fontSize="sm" color="gray.600" mt="3">Hóa đơn bắt buộc thanh toán toàn phần. Khoản tự nguyện có thể đóng nhiều lần. QR đang chờ xác minh callback.</Text>
    {receipt && <Box mt="4" p="3" borderWidth="1px" borderRadius="md"><Text fontWeight="bold">Biên nhận: <CompactId value={receipt.receiptNumber} /></Text>
      <Text>Số tiền: {formatVnd(receipt.amount)} · Ngày nộp: {receipt.paidAt?.slice(0, 10)}</Text>
      <Text>Ghi nhận lúc {receipt.recordedAt?.replace('T', ' ').slice(0, 19)} (giờ Việt Nam)</Text>
    </Box>}
    <Text fontSize="lg" fontWeight="semibold" mt="6" mb="2">Giao dịch gần đây (tối đa 250)</Text>
    <Input mb="2" placeholder="Lọc biên nhận, loại đích hoặc mã đích" value={historyFilter} onChange={(event) => setHistoryFilter(event.target.value)} />
    <Box overflowX="auto"><Table size="sm"><Thead><Tr><Th>Biên nhận</Th><Th>Đích</Th><Th isNumeric>Số tiền</Th><Th>Phương thức</Th><Th>Ngày nộp</Th><Th>Ghi nhận lúc</Th></Tr></Thead>
      <Tbody>{history.filter((item) => `${item.receiptNumber} ${item.targetType} ${item.targetId}`.toLowerCase().includes(historyFilter.toLowerCase())).map((item, index) => <Tr key={`${item.receiptNumber}-${index}`}><Td whiteSpace="nowrap"><CompactId value={item.receiptNumber} /></Td><Td whiteSpace="nowrap">{item.targetType} #{item.targetId}</Td><Td isNumeric whiteSpace="nowrap">{formatVnd(item.amount)}</Td><Td><EnumBadge value={item.method} /></Td><Td whiteSpace="nowrap">{item.paidAt?.slice(0, 10)}</Td><Td whiteSpace="nowrap">{item.recordedAt?.replace('T', ' ').slice(0, 19) || '—'}</Td></Tr>)}</Tbody>
    </Table></Box>
  </Box>;
}
