import { parseBusinessJson, readBusinessJson } from '@/bluemoon/json';
import { businessFetch } from '@/bluemoon/api-core';
import { useCallback, useEffect, useRef, useState } from 'react';
import {
  Alert, AlertIcon, AlertDialog, AlertDialogBody, AlertDialogContent, AlertDialogFooter, AlertDialogHeader,
  AlertDialogOverlay, Box, Button, FormControl, FormErrorMessage, FormLabel, HStack, Input, Select, Table, Tbody, Td, Text,
  Th, Thead, Tr, useToast,
} from '@/bluemoon/ui';
import { CompactId, EnumBadge, feeTypeLabel, formatDay, formatDateTime, formatVnd } from '@/bluemoon/utils/formatters';
import SearchableSelect, { residentOptions } from '@/bluemoon/components/fields/SearchableSelect';
import api from '@/bluemoon/api';
import { requestKey } from '@/bluemoon/utils/requestKey';

const API_BASE_URL = import.meta.env.VITE_API_ORIGIN || '';
const validPaymentAmount = (amount) => /^[1-9]\d{0,14}$/.test(String(amount));
const paymentAmountError = 'Số tiền phải là VND nguyên dương, tối đa 15 chữ số.';
const authHeaders = () => ({ Authorization: `Bearer ${localStorage.getItem('token')}` });
const vietnamToday = () => new Intl.DateTimeFormat('sv-SE', {
  timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit',
}).format(new Date());

export default function AdminFeePayments({ active = true, initialBill, onInitialized }) {
  const toast = useToast();
  const [target, setTarget] = useState('invoice');
  const [targetId, setTargetId] = useState('');
  const [payerId, setPayerId] = useState('');
  const [amount, setAmount] = useState('');
  const [amountError, setAmountError] = useState('');
  const [paidOn, setPaidOn] = useState(vietnamToday);
  const [method, setMethod] = useState('CASH');
  const [reference, setReference] = useState('');
  const [history, setHistory] = useState([]);
  const [historyFilter, setHistoryFilter] = useState('');
  const [receipt, setReceipt] = useState(null);
  const [busy, setBusy] = useState(false);
  const submitting = useRef(false);
  const pendingPayment = useRef(null);
  const [confirmation, setConfirmation] = useState(null);
  const cancelConfirmation = useRef(null);
  const [invoices, setInvoices] = useState([]);
  const [invoiceLoading, setInvoiceLoading] = useState(false);
  const [invoiceError, setInvoiceError] = useState('');
  const [voluntaryBills, setVoluntaryBills] = useState([]);
  const [voluntaryLoading, setVoluntaryLoading] = useState(false);
  const [voluntaryError, setVoluntaryError] = useState('');
  const [payerLoading, setPayerLoading] = useState(false);
  const [payerError, setPayerError] = useState('');
  const [statement, setStatement] = useState('');
  const [lookup, setLookup] = useState(null);
  const [lookupError, setLookupError] = useState('');
  const [lookingUp, setLookingUp] = useState(false);
  const [payers, setPayers] = useState([]);
  const payerRequest = useRef(0);
  const lookupRequest = useRef(0);

  useEffect(() => {
    if (!initialBill) return;
    payerRequest.current++;
    lookupRequest.current++;
    setTarget('bill');
    setTargetId(String(initialBill.id));
    setAmount(String(initialBill.amountDue ?? ''));
    setPayerId('');
    setPayers([]);
    setLookup(null);
    setLookupError('');
    setLookingUp(false);
    setReference('');
    setMethod('CASH');
    onInitialized?.();
  }, [initialBill, onInitialized]);

  const loadHistory = useCallback(async () => {
    const response = await businessFetch(`${API_BASE_URL}/api/admin/payments`, { headers: authHeaders() });
    if (response.ok) setHistory(await readBusinessJson(response));
  }, []);

  const loadInvoices = useCallback(async () => {
    setInvoiceLoading(true);
    setInvoiceError('');
    try {
      const { data } = await api.get('/admin/invoices', { params: { status: 'ISSUED' } });
      setInvoices(data);
    } catch {
      setInvoiceError('Không tải được danh sách hóa đơn chờ thanh toán.');
    } finally {
      setInvoiceLoading(false);
    }
  }, []);

  useEffect(() => {
    if (!active) return;
    loadHistory();
    loadInvoices();
  }, [active, loadHistory, loadInvoices]);

  const refreshVoluntary = useCallback(async (signal) => {
    setVoluntaryLoading(true);
    setVoluntaryError('');
    try {
      const { data } = await api.get('/admin/bills', { signal });
      if (!signal?.aborted) setVoluntaryBills(data.filter((bill) => bill.directPaymentEligible));
    } catch {
      if (!signal?.aborted) setVoluntaryError('Không tải được danh sách khoản đóng góp.');
    } finally {
      if (!signal?.aborted) setVoluntaryLoading(false);
    }
  }, []);

  useEffect(() => {
    if (!active || target !== 'bill') return;
    const request = new AbortController();
    refreshVoluntary(request.signal);
    return () => request.abort();
  }, [active, target, refreshVoluntary]);

  const bill = voluntaryBills.find((item) => String(item.id) === targetId);
  const selectedBillId = bill ? String(bill.id) : '';
  useEffect(() => {
    if (target !== 'bill') return;
    setPayers([]);
    setPayerId('');
    setPayerError('');
    setPayerLoading(Boolean(selectedBillId && paidOn));
    if (!selectedBillId || !paidOn) return;
    const controller = new AbortController();
    api.get(`/admin/payments/voluntary-bills/${selectedBillId}/payers`, {
      params: { paidOn }, signal: controller.signal,
    }).then(({ data }) => {
      if (controller.signal.aborted) return;
      setPayers(data);
    }).catch(() => {
      if (!controller.signal.aborted) setPayerError('Không tải được người nộp theo ngày đã chọn.');
    }).finally(() => { if (!controller.signal.aborted) setPayerLoading(false); });
    return () => controller.abort();
  }, [target, selectedBillId, paidOn]);

  const selectedInvoice = invoices.find((item) => String(item.id) === targetId);
  const displayedInvoice = lookup || selectedInvoice;

  async function selectInvoice(id, date = paidOn, invoice = invoices.find((item) => String(item.id) === id)) {
    const requestId = ++payerRequest.current;
    setTargetId(id);
    setPayers([]);
    setPayerId('');
    setPayerError('');
    setAmount(invoice?.totalAmount || '');
    setPayerLoading(Boolean(invoice && date));
    if (!invoice || !date) return;
    try {
      const response = await businessFetch(`${API_BASE_URL}/api/admin/invoices/${id}/payers?paidOn=${encodeURIComponent(date)}`, { headers: authHeaders() });
      if (!response.ok) throw new Error(await response.text());
      const options = await readBusinessJson(response);
      if (requestId !== payerRequest.current) return;
      setPayers(options);
      const preferred = options.find((item) => item.defaultPayer) || options[0];
      if (preferred) setPayerId(String(preferred.id));
      else toast({ title: 'Chưa có người nộp hợp lệ cho ngày đã chọn', status: 'warning', duration: 6000 });
    } catch (error) {
      if (requestId !== payerRequest.current) return;
      setPayerError('Không tải được người nộp trong hộ.');
    } finally { if (requestId === payerRequest.current) setPayerLoading(false); }
  }

  function changeTarget(nextTarget) {
    payerRequest.current++;
    setTarget(nextTarget);
    setTargetId(''); setPayerId(''); setAmount(''); setPayers([]);
    setPayerLoading(false); setPayerError('');
    setAmountError('');
    setLookup(null); setLookupError('');
  }

  async function findTransfer() {
    if (lookingUp || !statement.trim()) return;
    const requestId = ++lookupRequest.current;
    setLookingUp(true);
    setLookup(null);
    setLookupError('');
    selectInvoice('');
    try {
      const response = await businessFetch(`${API_BASE_URL}/api/admin/invoices/by-transfer-reference?description=${encodeURIComponent(statement.trim())}`,
        { headers: authHeaders() });
      if (!response.ok) {
        const body = await readBusinessJson(response).catch(() => null);
        throw new Error(body?.detail || 'Không tìm được hóa đơn theo nội dung chuyển khoản.');
      }
      const invoice = await readBusinessJson(response);
      if (requestId !== lookupRequest.current) return;
      setLookup(invoice);
      if (invoice.status === 'ISSUED') {
        setInvoices((items) => items.some((item) => item.id === invoice.id)
          ? items.map((item) => item.id === invoice.id ? invoice : item)
          : [invoice, ...items]);
        setMethod('BANK_TRANSFER');
        setReference('');
        await selectInvoice(String(invoice.id), paidOn, invoice);
      }
    } catch (error) {
      if (requestId === lookupRequest.current) setLookupError(error.message);
    } finally {
      if (requestId === lookupRequest.current) setLookingUp(false);
    }
  }

  const submit = (event) => {
    event.preventDefault();
    if (submitting.current || confirmation || !targetId || !payerId || !paidOn || lookingUp || payerLoading) return;
    if (!validPaymentAmount(amount)) {
      setAmountError(paymentAmountError);
      return;
    }
    const payment = {
      billId: target === 'bill' ? targetId : null,
      invoiceId: target === 'invoice' ? targetId : null,
      payerResidentId: payerId, amount: String(amount), method,
      channel: method === 'CASH' ? 'CASH' : 'TRANSFER',
      externalReference: method === 'BANK_TRANSFER' ? reference.trim() || null : null, paidOn,
    };
    if (target === 'invoice' && payment.channel === 'TRANSFER') {
      setConfirmation(payment);
    } else {
      record(payment);
    }
  };

  async function record(payment) {
    if (submitting.current) return;
    submitting.current = true;
    setBusy(true);
    try {
      const payload = JSON.stringify(payment);
      if (pendingPayment.current?.payload !== payload) {
        const key = requestKey();
        pendingPayment.current = { payload, key };
      }
      const response = await businessFetch(`${API_BASE_URL}/api/admin/payments`, {
        method: 'POST', headers: { ...authHeaders(), 'Content-Type': 'application/json' },
        body: JSON.stringify({ ...payment, idempotencyKey: pendingPayment.current.key }),
      });
      const responseText = await response.text();
      let body;
      try { body = responseText ? parseBusinessJson(responseText) : null; } catch { body = responseText; }
      if (!response.ok) {
        const message = typeof body === 'string' ? body : body?.detail || body?.message;
        throw new Error(message || `Không thể ghi nhận thanh toán (HTTP ${response.status})`);
      }
      if (body == null) throw new Error('Backend trả về phản hồi rỗng sau khi gửi thanh toán');
      pendingPayment.current = null;
      setConfirmation(null);
      setReceipt(body); toast({ title: 'Đã ghi nhận thanh toán', status: 'success', duration: 3000 });
      setReference('');
      if (payment.invoiceId) {
        setLookup(null);
        selectInvoice('');
      } else {
        setAmount('');
        await refreshVoluntary();
      }
      await Promise.all([loadHistory(), loadInvoices()]).catch(() =>
        toast({ title: 'Chưa làm mới được danh sách thanh toán', status: 'warning' }));
    } catch (error) {
      toast({ title: 'Không thể ghi nhận', description: error.message, status: 'error', duration: 5000, isClosable: true });
    } finally {
      submitting.current = false;
      setBusy(false);
    }
  }

  return <Box mt="24px" p="20px" bg="white" borderRadius="lg" boxShadow="sm">
    <Text fontSize="xl" fontWeight="bold" mb="4">Ghi nhận thanh toán và lịch sử</Text>
    <Box as="form" onSubmit={submit}>
      <Box as="fieldset" border="0" p="0" m="0" minW="0" disabled={busy || lookingUp}
        display="grid" gridTemplateColumns={{ base: 'minmax(0, 1fr)', md: 'repeat(3, minmax(0, 1fr))' }} gap="12px">
      <FormControl><FormLabel>Loại thanh toán</FormLabel><Select value={target} onChange={(event) => changeTarget(event.target.value)}>
        <option value="invoice">Toàn bộ hóa đơn bắt buộc</option><option value="bill">Khoản đóng góp tự nguyện</option>
      </Select></FormControl>
      {target === 'invoice' ? <>
        <FormControl gridColumn={{ md: 'span 2' }}>
          <FormLabel htmlFor="transfer-statement">Nội dung chuyển khoản trên sao kê</FormLabel>
          <HStack flexWrap="wrap">
            <Input id="transfer-statement" value={statement} maxLength={500} placeholder="Dán nội dung có mã BMHD"
              onChange={(event) => { setStatement(event.target.value); setLookupError(''); }} />
            <Button type="button" isLoading={lookingUp} isDisabled={!statement.trim()} onClick={findTransfer}>Tra cứu</Button>
          </HStack>
          {lookupError && <Alert status="error" mt="2"><AlertIcon />{lookupError}</Alert>}
        </FormControl>
        <Box gridColumn={{ md: 'span 2' }}>
          <SearchableSelect label="Hóa đơn chờ thanh toán" value={targetId}
            loading={invoiceLoading} error={invoiceError}
            options={invoices.map((invoice) => ({
              id: invoice.id, label: invoice.invoiceNumber,
              detail: [invoice.apartmentNumber, invoice.householdCode, formatVnd(invoice.totalAmount)].filter(Boolean).join(' — '),
              search: invoice.transferReference,
            }))}
            placeholder="Tìm mã hóa đơn, hộ, căn hộ hoặc số tiền" onChange={(id) => {
            setLookup(null);
            setReference('');
            selectInvoice(id);
          }} />
        </Box>
        {displayedInvoice && <Box gridColumn={{ md: 'span 3' }} borderWidth="1px" borderRadius="md" p="3">
          <HStack><CompactId value={displayedInvoice.invoiceNumber} fontWeight="bold" /><EnumBadge value={displayedInvoice.status} /></HStack>
          <Text>Hộ {displayedInvoice.householdCode} · Căn {displayedInvoice.apartmentNumber}</Text>
          <Text>Tổng tiền {formatVnd(displayedInvoice.totalAmount)} · Nội dung {displayedInvoice.transferReference}</Text>
          {displayedInvoice.dueDate && <Text>Hạn nộp {formatDay(displayedInvoice.dueDate)}</Text>}
          {displayedInvoice.description && <Text>{displayedInvoice.description}</Text>}
          {displayedInvoice.bills?.map((bill) => <Text key={bill.id} fontSize="sm">
            {bill.description || feeTypeLabel(bill.feeTypeCode)} · {formatVnd(bill.amountDue)}
          </Text>)}
          {displayedInvoice.status !== 'ISSUED' && <Text color="gray.600">Hóa đơn này không thể ghi nhận thanh toán.</Text>}
        </Box>}
      </> : <SearchableSelect label="Khoản đóng góp" value={targetId} loading={voluntaryLoading} error={voluntaryError} isRequired
        options={voluntaryBills.map((item) => ({
          id: item.id, label: item.description || feeTypeLabel(item.feeTypeCode),
          detail: [item.apartmentNumber, item.householdCode].filter(Boolean).join(' — '),
        }))} onChange={(id) => {
          setTargetId(id);
          setPayerId('');
          setAmount(String(voluntaryBills.find((item) => String(item.id) === id)?.amountDue ?? ''));
        }} />}
      <SearchableSelect label="Người thanh toán" value={payerId} options={residentOptions(payers)} onChange={setPayerId}
        isRequired isDisabled={!targetId} loading={payerLoading} error={payerError} />
      <FormControl id="payment-amount" isRequired isInvalid={Boolean(amountError)}><FormLabel>{target === 'bill' ? 'Số tiền đóng góp' : 'Số tiền toàn phần'}</FormLabel><Input inputMode="numeric" value={amount}
        onChange={(event) => { if (target === 'bill') setAmount(event.target.value); setAmountError(''); }}
        onBlur={() => setAmountError(amount && !validPaymentAmount(amount) ? paymentAmountError : '')} isReadOnly={target === 'invoice'} />
        <FormErrorMessage>{amountError}</FormErrorMessage></FormControl>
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
      <FormControl isDisabled={method === 'CASH'}>
        <FormLabel htmlFor="payment-bank-reference">Mã giao dịch ngân hàng</FormLabel>
        <Input id="payment-bank-reference" value={reference} maxLength={128} placeholder="Nhập mã giao dịch ngân hàng"
          onChange={(event) => setReference(event.target.value)} />
      </FormControl>
      <Button type="submit" colorScheme="blue" isLoading={busy} alignSelf="end"
        isDisabled={!targetId || !payerId || !amount || !paidOn || paidOn > vietnamToday()}>Ghi nhận</Button>
      </Box>
    </Box>
    <AlertDialog isOpen={Boolean(confirmation)} leastDestructiveRef={cancelConfirmation}
      onClose={() => { if (!busy) setConfirmation(null); }} closeOnOverlayClick={!busy} closeOnEsc={!busy}>
      <AlertDialogOverlay>
        <AlertDialogContent>
          <AlertDialogHeader>Xác nhận chuyển khoản đã đối chiếu</AlertDialogHeader>
          <AlertDialogBody>
            <Text>Chỉ ghi nhận khi sao kê xác nhận đúng giao dịch cho hóa đơn {selectedInvoice?.invoiceNumber} của hộ {selectedInvoice?.householdCode}.</Text>
            <Text>Số tiền {formatVnd(confirmation?.amount)} · Ngày nộp {formatDay(confirmation?.paidOn)}</Text>
            <Text>Nội dung {selectedInvoice?.transferReference}{confirmation?.externalReference && ` · Mã ngân hàng ${confirmation.externalReference}`}</Text>
          </AlertDialogBody>
          <AlertDialogFooter>
            <Button ref={cancelConfirmation} onClick={() => setConfirmation(null)} isDisabled={busy}>Quay lại</Button>
            <Button ml="3" colorScheme="blue" isLoading={busy} onClick={() => record(confirmation)}>Xác nhận ghi nhận</Button>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialogOverlay>
    </AlertDialog>
    <Text fontSize="sm" color="gray.600" mt="3">Hóa đơn bắt buộc thanh toán toàn phần. Khoản tự nguyện có thể đóng nhiều lần.</Text>
    {receipt && <Box mt="4" p="3" borderWidth="1px" borderRadius="md"><Text fontWeight="bold">Biên nhận: <CompactId value={receipt.receiptNumber} /></Text>
      <Text>Số tiền {formatVnd(receipt.amount)} · Ngày nộp {formatDay(receipt.paidAt)}</Text>
      {receipt.externalReference && <Text>Mã giao dịch ngân hàng {receipt.externalReference}</Text>}
      <Text>Ghi nhận lúc {formatDateTime(receipt.recordedAt)} (giờ Việt Nam)</Text>
    </Box>}
    <Text fontSize="lg" fontWeight="semibold" mt="6" mb="2">Giao dịch gần đây (tối đa 250)</Text>
    <HStack mb={2} flexWrap="wrap">
      <Input aria-label="Tìm giao dịch" flex="1" minW="180px" placeholder="Tìm biên nhận, loại hoặc mã khoản thanh toán"
        value={historyFilter} onChange={(event) => setHistoryFilter(event.target.value)} />
      <Button variant="ghost" onClick={() => { setHistoryFilter(''); loadHistory(); }}>Đặt lại</Button>
    </HStack>
    <Box overflowX="auto"><Table size="sm"><Thead><Tr><Th>Biên nhận</Th><Th>Khoản thanh toán</Th><Th isNumeric>Số tiền</Th><Th>Phương thức</Th><Th>Ngày nộp</Th><Th>Ghi nhận lúc</Th></Tr></Thead>
      <Tbody>{history.filter((item) => `${item.receiptNumber} ${item.targetType === 'INVOICE' ? 'Hóa đơn' : 'Khoản đóng góp'} ${item.targetId}`.toLocaleLowerCase('vi-VN').includes(historyFilter.trim().toLocaleLowerCase('vi-VN'))).map((item) => <Tr key={item.receiptNumber}><Td whiteSpace="nowrap"><CompactId value={item.receiptNumber} /></Td><Td whiteSpace="nowrap"><EnumBadge value={item.targetType} /> #{item.targetId}</Td><Td isNumeric whiteSpace="nowrap">{formatVnd(item.amount)}</Td><Td>{item.providerCode === 'BLUEMOON_DEMO' ? 'QR mô phỏng' : <EnumBadge value={item.method} />}</Td><Td whiteSpace="nowrap">{formatDay(item.paidAt)}</Td><Td whiteSpace="nowrap">{formatDateTime(item.recordedAt)}</Td></Tr>)}</Tbody>
    </Table></Box>
  </Box>;
}
