import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Alert, AlertIcon, AlertDialog, AlertDialogBody, AlertDialogContent, AlertDialogFooter, AlertDialogHeader,
  AlertDialogOverlay, Box, Button, FormControl, FormLabel, HStack, Input, Select, Table, Tbody, Td, Text,
  Th, Thead, Tr, useToast,
} from '@chakra-ui/react';
import { CompactId, EnumBadge, formatVnd } from 'utils/formatters';

const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;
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
  const [invoiceSearch, setInvoiceSearch] = useState('');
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
    const response = await fetch(`${API_BASE_URL}/api/admin/payments`, { headers: authHeaders() });
    if (response.ok) setHistory(await response.json());
  }, []);

  const loadInvoices = useCallback(async () => {
    const response = await fetch(`${API_BASE_URL}/api/admin/invoices?status=ISSUED`, { headers: authHeaders() });
    if (!response.ok) throw new Error('Không tải được danh sách hóa đơn còn phải thu.');
    setInvoices(await response.json());
  }, []);

  useEffect(() => {
    if (!active) return;
    loadHistory();
    loadInvoices().catch((error) => toast({ title: 'Không tải được hóa đơn', description: error.message, status: 'error' }));
  }, [active, loadHistory, loadInvoices, toast]);

  const filteredInvoices = useMemo(() => {
    const query = invoiceSearch.trim().toLowerCase();
    if (!query) return invoices;
    return invoices.filter((invoice) =>
      `${invoice.invoiceNumber} ${invoice.householdCode} ${invoice.apartmentNumber} ${invoice.totalAmount} ${invoice.transferReference}`
        .toLowerCase().includes(query));
  }, [invoiceSearch, invoices]);

  const selectedInvoice = invoices.find((item) => String(item.id) === targetId);
  const displayedInvoice = lookup || selectedInvoice;

  async function selectInvoice(id, date = paidOn, invoice = invoices.find((item) => String(item.id) === id)) {
    const requestId = ++payerRequest.current;
    setTargetId(id);
    setPayers([]);
    setPayerId('');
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
      const response = await fetch(`${API_BASE_URL}/api/admin/invoices/by-transfer-reference?description=${encodeURIComponent(statement.trim())}`,
        { headers: authHeaders() });
      if (!response.ok) {
        const body = await response.json().catch(() => null);
        throw new Error(body?.detail || 'Không tìm được hóa đơn theo nội dung chuyển khoản.');
      }
      const invoice = await response.json();
      if (requestId !== lookupRequest.current) return;
      setLookup(invoice);
      if (invoice.status === 'ISSUED') {
        setInvoices((items) => items.some((item) => item.id === invoice.id)
          ? items.map((item) => item.id === invoice.id ? invoice : item)
          : [invoice, ...items]);
        setInvoiceSearch('');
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
    if (submitting.current || confirmation || !targetId || !payerId || !amount || !paidOn || lookingUp) return;
    const payment = {
      billId: target === 'bill' ? Number(targetId) : null,
      invoiceId: target === 'invoice' ? Number(targetId) : null,
      payerResidentId: Number(payerId), amount: Number(amount), method,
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
      setConfirmation(null);
      setReceipt(body); toast({ title: 'Đã ghi nhận thanh toán', status: 'success', duration: 3000 });
      setReference('');
      if (payment.invoiceId) {
        setInvoices((items) => items.filter((item) => item.id !== payment.invoiceId));
        setLookup((invoice) => invoice ? { ...invoice, status: 'PAID' } : null);
        selectInvoice('');
      } else setAmount('');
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
        display="grid" gridTemplateColumns={{ base: '1fr', md: 'repeat(3, 1fr)' }} gap="12px">
      <FormControl><FormLabel>Loại đích</FormLabel><Select value={target} onChange={(event) => changeTarget(event.target.value)}>
        <option value="invoice">Invoice bắt buộc (toàn bộ)</option><option value="bill">Bill tự nguyện</option>
      </Select></FormControl>
      {target === 'invoice' ? <>
        <FormControl gridColumn={{ md: 'span 2' }}>
          <FormLabel htmlFor="transfer-statement">Nội dung chuyển khoản trên sao kê</FormLabel>
          <HStack>
            <Input id="transfer-statement" value={statement} maxLength={500} placeholder="Dán nội dung có mã BMHD"
              onChange={(event) => { setStatement(event.target.value); setLookupError(''); }} />
            <Button type="button" isLoading={lookingUp} isDisabled={!statement.trim()} onClick={findTransfer}>Tra cứu</Button>
          </HStack>
          {lookupError && <Alert status="error" mt="2"><AlertIcon />{lookupError}</Alert>}
        </FormControl>
        <FormControl gridColumn={{ md: 'span 2' }}>
          <FormLabel>Tìm hóa đơn còn phải thu</FormLabel>
          <Input value={invoiceSearch} onChange={(event) => setInvoiceSearch(event.target.value)}
            placeholder="Tìm mã hóa đơn, hộ, căn hộ hoặc số tiền" mb="2" />
          <Select value={targetId} onChange={(event) => {
            setLookup(null);
            setReference('');
            selectInvoice(event.target.value);
          }} placeholder="Chọn hóa đơn">
            {filteredInvoices.map((invoice) => <option key={invoice.id} value={invoice.id}>
              {invoice.invoiceNumber} · {invoice.householdCode || 'Hộ'} · căn {invoice.apartmentNumber || '—'} · {formatVnd(invoice.totalAmount)}
            </option>)}
          </Select>
          {!filteredInvoices.length && <Text fontSize="sm" color="gray.500" mt="1">Không có hóa đơn ISSUED phù hợp.</Text>}
        </FormControl>
        {displayedInvoice && <Box gridColumn={{ md: 'span 3' }} borderWidth="1px" borderRadius="md" p="3">
          <Text fontWeight="bold">{displayedInvoice.invoiceNumber} · {displayedInvoice.status}</Text>
          <Text>Hộ {displayedInvoice.householdCode} · Căn {displayedInvoice.apartmentNumber}</Text>
          <Text>Tổng tiền {formatVnd(displayedInvoice.totalAmount)} · Nội dung {displayedInvoice.transferReference}</Text>
          {displayedInvoice.dueDate && <Text>Hạn nộp {displayedInvoice.dueDate}</Text>}
          {displayedInvoice.description && <Text>{displayedInvoice.description}</Text>}
          {displayedInvoice.bills?.map((bill) => <Text key={bill.id} fontSize="sm">
            {bill.description || bill.feeTypeCode || bill.billType} · {formatVnd(bill.amountDue)}
          </Text>)}
          {displayedInvoice.status !== 'ISSUED' && <Text color="gray.600">Hóa đơn này không thể ghi nhận thanh toán.</Text>}
        </Box>}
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
      <FormControl isRequired><FormLabel>{target === 'bill' ? 'Số tiền đóng góp' : 'Số tiền toàn phần'}</FormLabel><Input type="number" min="1" max="999999999999999" step="1" value={amount}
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
            <Text>Số tiền {formatVnd(confirmation?.amount)} · Ngày nộp {confirmation?.paidOn}</Text>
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
      <Text>Số tiền: {formatVnd(receipt.amount)} · Ngày nộp: {receipt.paidAt?.slice(0, 10)}</Text>
      {receipt.externalReference && <Text>Mã giao dịch ngân hàng {receipt.externalReference}</Text>}
      <Text>Ghi nhận lúc {receipt.recordedAt?.replace('T', ' ').slice(0, 19)} (giờ Việt Nam)</Text>
    </Box>}
    <Text fontSize="lg" fontWeight="semibold" mt="6" mb="2">Giao dịch gần đây (tối đa 250)</Text>
    <Input mb="2" placeholder="Lọc biên nhận, loại đích hoặc mã đích" value={historyFilter} onChange={(event) => setHistoryFilter(event.target.value)} />
    <Box overflowX="auto"><Table size="sm"><Thead><Tr><Th>Biên nhận</Th><Th>Đích</Th><Th isNumeric>Số tiền</Th><Th>Phương thức</Th><Th>Ngày nộp</Th><Th>Ghi nhận lúc</Th></Tr></Thead>
      <Tbody>{history.filter((item) => `${item.receiptNumber} ${item.targetType} ${item.targetId}`.toLowerCase().includes(historyFilter.toLowerCase())).map((item, index) => <Tr key={`${item.receiptNumber}-${index}`}><Td whiteSpace="nowrap"><CompactId value={item.receiptNumber} /></Td><Td whiteSpace="nowrap">{item.targetType} #{item.targetId}</Td><Td isNumeric whiteSpace="nowrap">{formatVnd(item.amount)}</Td><Td><EnumBadge value={item.method} /></Td><Td whiteSpace="nowrap">{item.paidAt?.slice(0, 10)}</Td><Td whiteSpace="nowrap">{item.recordedAt?.replace('T', ' ').slice(0, 19) || '—'}</Td></Tr>)}</Tbody>
    </Table></Box>
  </Box>;
}
