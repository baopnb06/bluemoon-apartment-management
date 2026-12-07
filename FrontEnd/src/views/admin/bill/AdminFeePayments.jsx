import { useCallback, useEffect, useState } from 'react';
import { Box, Button, FormControl, FormLabel, Input, Select, Table, Tbody, Td, Text, Th, Thead, Tr, useToast } from '@chakra-ui/react';

const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;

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
  const loadHistory = useCallback(async () => {
    const token = localStorage.getItem('token');
    const response = await fetch(`${API_BASE_URL}/api/admin/payments`, { headers: { Authorization: `Bearer ${token}` } });
    if (response.ok) setHistory(await response.json());
  }, []);
  useEffect(() => { loadHistory(); }, [loadHistory]);

  const submit = async (event) => {
    event.preventDefault(); setBusy(true);
    try {
      const token = localStorage.getItem('token');
      const key = window.crypto?.randomUUID?.() || `fee-${Date.now()}-${Math.random().toString(36).slice(2)}`;
      const response = await fetch(`${API_BASE_URL}/api/admin/payments`, {
        method: 'POST', headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({
          billId: target === 'bill' ? Number(targetId) : null,
          invoiceId: target === 'invoice' ? Number(targetId) : null,
          payerResidentId: Number(payerId), amount: Number(amount), method,
          channel: method === 'CASH' ? 'CASH' : 'TRANSFER',
          idempotencyKey: key, externalReference: reference || null,
        }),
      });
      const body = await response.json();
      if (!response.ok) throw new Error(typeof body === 'string' ? body : body.message || 'Không thể ghi nhận thanh toán');
      setReceipt(body); toast({ title: 'Đã ghi nhận thanh toán', status: 'success', duration: 3000 });
      setReference(''); await loadHistory();
    } catch (error) { toast({ title: 'Không thể ghi nhận', description: error.message, status: 'error', duration: 5000, isClosable: true }); }
    finally { setBusy(false); }
  };

  return <Box mt="24px" p="20px" bg="white" borderRadius="lg" boxShadow="sm">
    <Text fontSize="xl" fontWeight="bold" mb="4">Ghi nhận thanh toán và lịch sử</Text>
    <Box as="form" onSubmit={submit} display="grid" gridTemplateColumns={{ base: '1fr', md: 'repeat(3, 1fr)' }} gap="12px">
      <FormControl><FormLabel>Loại đích</FormLabel><Select value={target} onChange={e => setTarget(e.target.value)}><option value="invoice">Invoice bắt buộc (toàn bộ)</option><option value="bill">Bill tự nguyện</option></Select></FormControl>
      <FormControl isRequired><FormLabel>{target === 'invoice' ? 'Invoice ID' : 'Bill ID'}</FormLabel><Input type="number" min="1" value={targetId} onChange={e => setTargetId(e.target.value)} /></FormControl>
      <FormControl isRequired><FormLabel>Payer resident ID</FormLabel><Input type="number" min="1" value={payerId} onChange={e => setPayerId(e.target.value)} /></FormControl>
      <FormControl isRequired><FormLabel>Số tiền toàn phần</FormLabel><Input type="number" min="1" step="1" value={amount} onChange={e => setAmount(e.target.value)} /></FormControl>
      <FormControl><FormLabel>Phương thức</FormLabel><Select value={method} onChange={e => setMethod(e.target.value)}><option value="CASH">Tiền mặt</option><option value="BANK_TRANSFER">Chuyển khoản đã xác minh</option></Select></FormControl>
      <FormControl><FormLabel>Mã tham chiếu chuyển khoản</FormLabel><Input value={reference} onChange={e => setReference(e.target.value)} /></FormControl>
      <Button type="submit" colorScheme="blue" isLoading={busy} alignSelf="end">Ghi nhận</Button>
    </Box>
    <Text fontSize="sm" color="gray.600" mt="3">Không hỗ trợ trả một phần. QR thật đang BLOCKED cho đến khi tích hợp và xác minh callback.</Text>
    {receipt && <Box mt="4" p="3" borderWidth="1px" borderRadius="md"><Text fontWeight="bold">Biên nhận: {receipt.receiptNumber}</Text><Text>Số tiền: {receipt.amount} · Thời điểm: {receipt.paidAt}</Text></Box>}
    <Text fontSize="lg" fontWeight="semibold" mt="6" mb="2">Giao dịch gần đây (tối đa 250)</Text>
    <Input mb="2" placeholder="Lọc biên nhận, loại đích hoặc mã đích" value={historyFilter} onChange={e => setHistoryFilter(e.target.value)} />
    <Box overflowX="auto"><Table size="sm"><Thead><Tr><Th>Biên nhận</Th><Th>Đích</Th><Th isNumeric>Số tiền</Th><Th>Phương thức</Th><Th>Thời điểm</Th></Tr></Thead>
      <Tbody>{history.filter(item => `${item.receiptNumber} ${item.targetType} ${item.targetId}`.toLowerCase().includes(historyFilter.toLowerCase())).map((item, index) => <Tr key={`${item.receiptNumber}-${index}`}><Td>{item.receiptNumber}</Td><Td>{item.targetType} #{item.targetId}</Td><Td isNumeric>{item.amount}</Td><Td>{item.method}</Td><Td>{item.paidAt}</Td></Tr>)}</Tbody>
    </Table></Box>
  </Box>;
}
