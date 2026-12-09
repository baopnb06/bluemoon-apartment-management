import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  Box, Button, FormControl, FormLabel, Input, Select, Table, Tbody, Td, Text, Th, Thead, Tr, useToast,
} from '@chakra-ui/react';

const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;
const authHeaders = () => ({ Authorization: `Bearer ${localStorage.getItem('token')}` });

export default function AdminFeePayments() {
  const toast = useToast();
  const [target, setTarget] = useState('invoice');
  const [targetId, setTargetId] = useState('');
  const [payerId, setPayerId] = useState('');
  const [amount, setAmount] = useState('');
  const [method, setMethod] = useState('CASH');
  const [reference, setReference] = useState('');
  const [history, setHistory] = useState([]);
  const [historyFilter, setHistoryFilter] = useState('');
  const [receipt, setReceipt] = useState(null);
  const [busy, setBusy] = useState(false);
  const [invoices, setInvoices] = useState([]);
  const [invoiceSearch, setInvoiceSearch] = useState('');
  const [payers, setPayers] = useState([]);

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

  async function selectInvoice(id) {
    setTargetId(id);
    setPayers([]);
    setPayerId('');
    const invoice = invoices.find((item) => String(item.id) === id);
    setAmount(invoice?.totalAmount || '');
    if (!invoice) return;
    try {
      const response = await fetch(`${API_BASE_URL}/api/admin/invoices/${id}/payers`, { headers: authHeaders() });
      if (!response.ok) throw new Error(await response.text());
      let options = await response.json();
      if (!options.length && invoice.payerResidentId) {
        options = [{ id: invoice.payerResidentId, fullName: invoice.payerResidentName || 'Người thanh toán mặc định', defaultPayer: true }];
      }
      setPayers(options);
      const preferred = options.find((item) => item.defaultPayer) || options[0];
      if (preferred) setPayerId(String(preferred.id));
      else toast({ title: 'Hộ chưa có cư dân thanh toán hợp lệ', description: 'Hóa đơn này chưa có payer mặc định và hộ chưa có thành viên đang hoạt động.', status: 'warning', duration: 6000 });
    } catch (error) {
      toast({ title: 'Không tải được cư dân trong hộ', description: error.message, status: 'error' });
    }
  }

  function changeTarget(nextTarget) {
    setTarget(nextTarget);
    setTargetId(''); setPayerId(''); setAmount(''); setPayers([]);
  }

  const submit = async (event) => {
    event.preventDefault(); setBusy(true);
    try {
      const key = window.crypto?.randomUUID?.() || `fee-${Date.now()}-${Math.random().toString(36).slice(2)}`;
      const response = await fetch(`${API_BASE_URL}/api/admin/payments`, {
        method: 'POST', headers: { ...authHeaders(), 'Content-Type': 'application/json' },
        body: JSON.stringify({
          billId: target === 'bill' ? Number(targetId) : null,
          invoiceId: target === 'invoice' ? Number(targetId) : null,
          payerResidentId: Number(payerId), amount: Number(amount), method,
          channel: method === 'CASH' ? 'CASH' : 'TRANSFER',
          idempotencyKey: key, externalReference: reference || null,
        }),
      });
      const responseText = await response.text();
      let body;
      try { body = responseText ? JSON.parse(responseText) : null; } catch { body = responseText; }
      if (!response.ok) {
        const message = typeof body === 'string' ? body : body?.detail || body?.message;
        throw new Error(message || `Không thể ghi nhận thanh toán (HTTP ${response.status})`);
      }
      if (body == null) throw new Error('Backend trả về phản hồi rỗng sau khi gửi thanh toán');
      setReceipt(body); toast({ title: 'Đã ghi nhận thanh toán', status: 'success', duration: 3000 });
      setReference(''); await Promise.all([loadHistory(), loadInvoices()]);
      if (target === 'invoice') { setTargetId(''); setPayerId(''); setAmount(''); setPayers([]); }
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
              {invoice.invoiceNumber} · {invoice.householdCode || 'Hộ'} · căn {invoice.apartmentNumber || '—'} · {Number(invoice.totalAmount).toLocaleString('vi-VN')} ₫
            </option>)}
          </Select>
          {!filteredInvoices.length && <Text fontSize="sm" color="gray.500" mt="1">Không có hóa đơn ISSUED phù hợp.</Text>}
        </FormControl>
        <FormControl isRequired><FormLabel>Người thanh toán</FormLabel><Select value={payerId} onChange={(event) => setPayerId(event.target.value)} placeholder="Chọn cư dân trong hộ" isDisabled={!targetId}>
          {payers.map((payer) => <option key={payer.id} value={payer.id}>
            {payer.fullName}{payer.email ? ` · ${payer.email}` : ''}{payer.defaultPayer ? ' · mặc định' : ''}
          </option>)}
        </Select></FormControl>
        {targetId && !payers.length && <Text gridColumn={{ md: 'span 3' }} color="red.500" fontSize="sm">Không có cư dân hợp lệ trong hộ cho hóa đơn này; nút ghi nhận đang khóa để tránh lưu payment thiếu payer.</Text>}
      </> : <>
        <FormControl isRequired><FormLabel>Bill ID</FormLabel><Input type="number" min="1" value={targetId} onChange={(event) => setTargetId(event.target.value)} /></FormControl>
        <FormControl isRequired><FormLabel>Payer resident ID</FormLabel><Input type="number" min="1" value={payerId} onChange={(event) => setPayerId(event.target.value)} /></FormControl>
      </>}
      <FormControl isRequired><FormLabel>Số tiền toàn phần</FormLabel><Input type="number" min="1" step="1" value={amount}
        onChange={(event) => target === 'bill' && setAmount(event.target.value)} isReadOnly={target === 'invoice'} /></FormControl>
      <FormControl><FormLabel>Phương thức</FormLabel><Select value={method} onChange={(event) => setMethod(event.target.value)}>
        <option value="CASH">Tiền mặt</option><option value="BANK_TRANSFER">Chuyển khoản đã xác minh</option>
      </Select></FormControl>
      <FormControl><FormLabel>Mã tham chiếu chuyển khoản</FormLabel><Input value={reference} onChange={(event) => setReference(event.target.value)} /></FormControl>
      <Button type="submit" colorScheme="blue" isLoading={busy} alignSelf="end"
        isDisabled={!targetId || !payerId || !amount}>Ghi nhận</Button>
    </Box>
    <Text fontSize="sm" color="gray.600" mt="3">Không hỗ trợ trả một phần. QR thật đang BLOCKED cho đến khi tích hợp và xác minh callback.</Text>
    {receipt && <Box mt="4" p="3" borderWidth="1px" borderRadius="md"><Text fontWeight="bold">Biên nhận: {receipt.receiptNumber}</Text><Text>Số tiền: {receipt.amount} · Thời điểm: {receipt.paidAt}</Text></Box>}
    <Text fontSize="lg" fontWeight="semibold" mt="6" mb="2">Giao dịch gần đây (tối đa 250)</Text>
    <Input mb="2" placeholder="Lọc biên nhận, loại đích hoặc mã đích" value={historyFilter} onChange={(event) => setHistoryFilter(event.target.value)} />
    <Box overflowX="auto"><Table size="sm"><Thead><Tr><Th>Biên nhận</Th><Th>Đích</Th><Th isNumeric>Số tiền</Th><Th>Phương thức</Th><Th>Thời điểm</Th></Tr></Thead>
      <Tbody>{history.filter((item) => `${item.receiptNumber} ${item.targetType} ${item.targetId}`.toLowerCase().includes(historyFilter.toLowerCase())).map((item, index) => <Tr key={`${item.receiptNumber}-${index}`}><Td>{item.receiptNumber}</Td><Td>{item.targetType} #{item.targetId}</Td><Td isNumeric>{item.amount}</Td><Td>{item.method}</Td><Td>{item.paidAt}</Td></Tr>)}</Tbody>
    </Table></Box>
  </Box>;
}
