import React, { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  AlertDescription,
  AlertIcon,
  AlertTitle,
  Badge,
  Box,
  Button,
  Flex,
  FormControl,
  FormLabel,
  HStack,
  Input,
  Modal,
  ModalBody,
  ModalCloseButton,
  ModalContent,
  ModalFooter,
  ModalHeader,
  ModalOverlay,
  Select,
  SimpleGrid,
  Spinner,
  Stat,
  StatLabel,
  StatNumber,
  Tab,
  TabList,
  TabPanel,
  TabPanels,
  Table,
  Tabs,
  Tbody,
  Td,
  Text,
  Th,
  Thead,
  Tr,
  useColorModeValue,
  useDisclosure,
  useToast,
} from '@chakra-ui/react';
import Card from 'components/card/Card';
import VietQrModal from './VietQrModal';
import {
  extractApiError,
  fetchResidentBillingOverview,
  markAllResidentNotificationsRead,
  markResidentNotificationRead,
} from './residentBillingApi';

const BILL_STATUS_COLOR = {
  PAID: 'green',
  UNPAID: 'orange',
};

const INVOICE_STATUS_COLOR = {
  DRAFT: 'gray',
  ISSUED: 'orange',
  PAID: 'green',
  CANCELLED: 'red',
};

const formatVnd = (value) => {
  if (value == null) return '—';
  return `${Number(value).toLocaleString('vi-VN')} đ`;
};

const formatDateTime = (value) => {
  if (!value) return '—';
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) return String(value);
  return parsed.toLocaleString('vi-VN');
};

export default function ResidentBillingPortal({ initialTab = 0, page = 'billing' }) {
  const notificationsOnly = page === 'notifications';
  const toast = useToast();
  const cardBg = useColorModeValue('white', 'navy.800');

  const [selectedHouseholdId, setSelectedHouseholdId] = useState('');
  const [overview, setOverview] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [markingId, setMarkingId] = useState(null);
  const [markingAll, setMarkingAll] = useState(false);

  const [activeInvoice, setActiveInvoice] = useState(null);
  const [qrPayment, setQrPayment] = useState(null);
  const [donationCampaign, setDonationCampaign] = useState(null);
  const [donationAmount, setDonationAmount] = useState('');
  const invoiceModal = useDisclosure();

  function invoiceActions(invoice) {
    return (
      <Flex gap="2" wrap="wrap">
        <Button size="sm" variant="outline" onClick={() => {
          setActiveInvoice(invoice);
          invoiceModal.onOpen();
        }}>
          Xem ({(invoice.bills || []).length} khoản)
        </Button>
        {['ISSUED', 'UNPAID'].includes(invoice.status) && Number(invoice.totalAmount) > 0 && (
          <Button size="sm" colorScheme="blue" onClick={() => setQrPayment({ amount: invoice.totalAmount, apartmentNumber: invoice.apartmentNumber, reference: invoice.invoiceNumber, title: invoice.invoiceNumber })}>Thanh toán QR</Button>
        )}
      </Flex>
    );
  }

  const loadOverview = useCallback(async (householdIdFilter = selectedHouseholdId) => {
    setLoading(true);
    setError('');
    try {
      const data = await fetchResidentBillingOverview(householdIdFilter || undefined);
      setOverview(data);
    } catch (err) {
      setError(extractApiError(err, 'Không thể tải thông tin khoản thu và thông báo của cư dân.'));
    } finally {
      setLoading(false);
    }
  }, [selectedHouseholdId]);

  useEffect(() => {
    loadOverview(selectedHouseholdId);
  }, [loadOverview, selectedHouseholdId]);

  const handleMarkRead = async (notificationId) => {
    setMarkingId(notificationId);
    try {
      const updated = await markResidentNotificationRead(notificationId);
      setOverview((prev) => {
        if (!prev) return prev;
        const nextList = (prev.notifications || []).map((item) =>
          item.id === notificationId ? updated : item
        );
        return {
          ...prev,
          notifications: nextList,
          unreadNotificationCount: nextList.filter((item) => !item.read).length,
        };
      });
    } catch (err) {
      toast({
        title: 'Không thể đánh dấu đã đọc',
        description: extractApiError(err),
        status: 'error',
        duration: 3000,
        isClosable: true,
      });
    } finally {
      setMarkingId(null);
    }
  };

  const handleMarkAllRead = async () => {
    setMarkingAll(true);
    try {
      await markAllResidentNotificationsRead();
      await loadOverview(selectedHouseholdId);
      toast({
        title: 'Đã đánh dấu tất cả thông báo là đã đọc.',
        status: 'success',
        duration: 2500,
        isClosable: true,
      });
    } catch (err) {
      toast({
        title: 'Thao tác thất bại',
        description: extractApiError(err),
        status: 'error',
        duration: 3000,
        isClosable: true,
      });
    } finally {
      setMarkingAll(false);
    }
  };

  const households = overview?.households || [];
  const qrHousehold = households.find((item) => String(item.householdId) === String(selectedHouseholdId)) || households[0];
  const bills = overview?.bills || [];
  const invoices = overview?.invoices || [];
  const payments = overview?.payments || [];
  const voluntaryCampaigns = overview?.voluntaryCampaigns || [];
  const notifications = overview?.notifications || [];
  const unreadCount = overview?.unreadNotificationCount || 0;

  const unpaidBillsCount = bills.filter((b) => b.status === 'UNPAID' && b.obligation === 'MANDATORY').length;
  const issuedInvoicesTotal = invoices
    .filter((inv) => inv.status === 'ISSUED')
    .reduce((sum, inv) => sum + Number(inv.totalAmount || 0), 0);

  return (
    <Box pt={{ base: '130px', md: '80px', xl: '80px' }}>
      <Flex justify="space-between" align="center" wrap="wrap" gap={3} mb={4}>
        <Box>
          <Text fontSize="xl" fontWeight="700">
            {notificationsOnly ? 'Thông báo' : 'Thanh toán & hóa đơn'}
          </Text>
          <Text fontSize="sm" color="gray.500">
            {notificationsOnly
              ? 'Danh sách thông báo dành cho cư dân.'
              : 'Theo dõi hóa đơn, khoản thu, đóng góp và lịch sử thanh toán của hộ gia đình.'}
          </Text>
        </Box>

        <HStack spacing={3}>
          {!notificationsOnly && households.length > 1 && (
            <Select
              w="240px"
              bg={cardBg}
              placeholder="Tất cả hộ hiện tại"
              value={selectedHouseholdId}
              onChange={(e) => setSelectedHouseholdId(e.target.value)}
            >
              {households.map((hh) => (
                <option key={hh.householdId} value={hh.householdId}>
                  Căn {hh.apartmentNumber} (Hộ #{hh.householdId})
                </option>
              ))}
            </Select>
          )}
          <Button size="sm" onClick={() => loadOverview(selectedHouseholdId)} isLoading={loading}>
            Làm mới
          </Button>
        </HStack>
      </Flex>

      {!notificationsOnly && <Alert status="info" borderRadius="lg" mb={4}>
        <AlertIcon />
        <AlertDescription>
          Mở hóa đơn còn phải thu để thanh toán qua QR. Trạng thái cập nhật sau khi Ban quản trị đối chiếu và ghi nhận giao dịch.
        </AlertDescription>
      </Alert>}

      {error && (
        <Alert status="error" borderRadius="lg" mb={4}>
          <AlertIcon />
          <Box flex="1">
            <AlertTitle>Lỗi tải dữ liệu</AlertTitle>
            <AlertDescription>{error}</AlertDescription>
          </Box>
          <Button size="sm" colorScheme="red" variant="outline" onClick={() => loadOverview(selectedHouseholdId)}>
            Thử lại
          </Button>
        </Alert>
      )}

      {loading && !overview ? (
        <Card bg={cardBg} p={10} textAlign="center">
          <Spinner size="lg" mx="auto" mb={3} />
          <Text color="gray.500">Đang tải dữ liệu khoản thu và thông báo...</Text>
        </Card>
      ) : (
        <>
          {!notificationsOnly && <SimpleGrid columns={{ base: 1, md: 3 }} spacing={4} mb={5}>
            <Card bg={cardBg} p={4}>
              <Stat>
                <StatLabel>Khoản thu bắt buộc chưa nộp</StatLabel>
                <StatNumber>{unpaidBillsCount}</StatNumber>
              </Stat>
            </Card>
            <Card bg={cardBg} p={4}>
              <Stat>
                <StatLabel>Hóa đơn chờ thanh toán</StatLabel>
                <StatNumber>{formatVnd(issuedInvoicesTotal)}</StatNumber>
              </Stat>
            </Card>
            <Card bg={cardBg} p={4}>
              <Stat>
                <StatLabel>Giao dịch đã ghi nhận</StatLabel>
                <StatNumber>{payments.length}</StatNumber>
              </Stat>
            </Card>

          </SimpleGrid>}

          <Card bg={cardBg} p={5}>
            <Tabs colorScheme="brand" variant="enclosed" defaultIndex={notificationsOnly ? 0 : initialTab}>
              <TabList flexWrap="wrap">
                {notificationsOnly ? (
                  <Tab fontWeight="600">Thông báo {unreadCount > 0 && <Badge ml={2} colorScheme="red">{unreadCount}</Badge>}</Tab>
                ) : (
                  <>
                    <Tab fontWeight="600">Hóa đơn ({invoices.length})</Tab>
                    <Tab fontWeight="600">Khoản thu ({bills.length})</Tab>
                    <Tab fontWeight="600">Đóng góp tự nguyện ({voluntaryCampaigns.length})</Tab>
                    <Tab fontWeight="600">Lịch sử thanh toán ({payments.length})</Tab>
                  </>
                )}
              </TabList>

              {notificationsOnly ? (
                <TabPanels>
                  <TabPanel px={0} pt={4}>
                  <Flex justify="space-between" align="center" mb={4}>
                    <Text fontWeight="600">Danh sách thông báo của bạn</Text>
                    <Button
                      size="sm"
                      colorScheme="brand"
                      variant="outline"
                      isDisabled={unreadCount === 0}
                      isLoading={markingAll}
                      onClick={handleMarkAllRead}
                    >
                      Đánh dấu tất cả đã đọc
                    </Button>
                  </Flex>

                  {notifications.length === 0 ? (
                    <Text color="gray.500" py={6} textAlign="center">
                      Chưa có thông báo nào.
                    </Text>
                  ) : (
                    <Box overflowX="auto">
                      <Table size="sm" variant="simple">
                        <Thead>
                          <Tr>
                            <Th>Trạng thái</Th>
                            <Th>Tiêu đề / Nội dung</Th>
                            <Th>Thời gian tạo</Th>
                            <Th>Thời điểm đọc</Th>
                            <Th>Thao tác</Th>
                          </Tr>
                        </Thead>
                        <Tbody>
                          {notifications.map((item) => (
                            <Tr key={item.id} bg={item.read ? 'transparent' : 'blackAlpha.50'}>
                              <Td>
                                <Badge colorScheme={item.read ? 'gray' : 'red'}>
                                  {item.read ? 'Đã đọc' : 'Chưa đọc'}
                                </Badge>
                              </Td>
                              <Td>
                                {item.title && (
                                  <Text fontWeight="600" fontSize="sm">
                                    {item.title}
                                  </Text>
                                )}
                                <Text fontSize="sm">{item.message}</Text>
                              </Td>
                              <Td fontSize="xs">{formatDateTime(item.createdAt)}</Td>
                              <Td fontSize="xs">{formatDateTime(item.readAt)}</Td>
                              <Td>
                                {!item.read && (
                                  <Button
                                    size="xs"
                                    colorScheme="brand"
                                    isLoading={markingId === item.id}
                                    onClick={() => handleMarkRead(item.id)}
                                  >
                                    Đánh dấu đã đọc
                                  </Button>
                                )}
                              </Td>
                            </Tr>
                          ))}
                        </Tbody>
                      </Table>
                    </Box>
                  )}
                </TabPanel>
                </TabPanels>
              ) : (
                <TabPanels>
                  <TabPanel px={0} pt={4}>
                  {invoices.length === 0 ? (
                    <Text color="gray.500" py={6} textAlign="center">
                      Chưa có hóa đơn nào thuộc hộ hiện tại của bạn.
                    </Text>
                  ) : (<>
                    <SimpleGrid display={{ base: 'grid', md: 'none' }} spacing="3">
                      {invoices.map((inv) => <Box key={inv.id} p="3" borderWidth="1px" borderRadius="md">
                        <Flex gap="2" align="center" wrap="wrap" justify="space-between">
                          <Text fontWeight="600" overflowWrap="anywhere">{inv.invoiceNumber}</Text>
                          <Badge colorScheme={INVOICE_STATUS_COLOR[inv.status] || 'gray'}>{inv.status}</Badge>
                        </Flex>
                        <Text mb="2">{inv.apartmentNumber || `Hộ #${inv.householdId}`} · {formatVnd(inv.totalAmount)}</Text>
                        {inv.dueDate && <Text mb="2" fontSize="sm">Hạn thanh toán {inv.dueDate}</Text>}
                        {invoiceActions(inv)}
                      </Box>)}
                    </SimpleGrid>
                    <Box overflowX="auto" display={{ base: 'none', md: 'block' }}>
                      <Table size="sm" variant="simple">
                        <Thead>
                          <Tr>
                            <Th>Mã hóa đơn</Th>
                            <Th>Căn hộ</Th>
                            <Th>Hạn thanh toán</Th>
                            <Th isNumeric>Tổng tiền</Th>
                            <Th>Trạng thái</Th>
                            <Th>Chi tiết</Th>
                          </Tr>
                        </Thead>
                        <Tbody>
                          {invoices.map((inv) => (
                            <Tr key={inv.id}>
                              <Td fontWeight="600">{inv.invoiceNumber}</Td>
                              <Td>{inv.apartmentNumber || `Hộ #${inv.householdId}`}</Td>
                              <Td>{inv.dueDate || '—'}</Td>
                              <Td isNumeric fontWeight="600">{formatVnd(inv.totalAmount)}</Td>
                              <Td>
                                <Badge colorScheme={INVOICE_STATUS_COLOR[inv.status] || 'gray'}>
                                  {inv.status}
                                </Badge>
                              </Td>
                              <Td>{invoiceActions(inv)}</Td>
                            </Tr>
                          ))}
                        </Tbody>
                      </Table>
                    </Box>
                  </>)}
                </TabPanel>
                  <TabPanel px={0} pt={4}>
                  {bills.length === 0 ? (
                    <Text color="gray.500" py={6} textAlign="center">
                      Chưa có khoản thu nào thuộc hộ hiện tại của bạn.
                    </Text>
                  ) : (
                    <Box overflowX="auto">
                      <Table size="sm" variant="simple">
                        <Thead>
                          <Tr>
                            <Th>Căn hộ</Th>
                            <Th>Loại phí</Th>
                            <Th>Kỳ</Th>
                            <Th isNumeric>SL / Diện tích</Th>
                            <Th isNumeric>Đơn giá</Th>
                            <Th isNumeric>Số tiền</Th>
                            <Th>Hạn thu</Th>
                            <Th>Trạng thái</Th>
                            <Th>Thanh toán</Th>
                          </Tr>
                        </Thead>
                        <Tbody>
                          {bills.map((bill) => (
                            <Tr key={bill.id}>
                              <Td fontWeight="600">{bill.apartmentNumber}</Td>
                              <Td>
                                {bill.feeTypeName || bill.feeTypeCode || '—'}
                                {bill.description && <Text fontSize="sm" color="gray.500">{bill.description}</Text>}
                              </Td>
                              <Td>{bill.billingMonth || '—'}</Td>
                              <Td isNumeric>
                                {bill.areaM2 != null ? `${bill.areaM2} m²` : bill.quantity != null ? bill.quantity : '—'}
                              </Td>
                              <Td isNumeric>{formatVnd(bill.unitPriceSnapshot)}</Td>
                              <Td isNumeric fontWeight="600">{formatVnd(bill.amountDue)}</Td>
                              <Td>{bill.dueDate || '—'}</Td>
                              <Td>
                                <Badge colorScheme={BILL_STATUS_COLOR[bill.status] || 'gray'}>
                                  {bill.status}
                                </Badge>
                              </Td>
                              <Td>
                                {bill.obligation === 'MANDATORY' && ['UNPAID', 'PENDING'].includes(bill.status)
                                  && Number(bill.amountDue) > 0 && (
                                    <Button size="sm" colorScheme="blue" onClick={() => setQrPayment({
                                      amount: bill.amountDue, apartmentNumber: bill.apartmentNumber,
                                      reference: `BILL${bill.id}`, title: `Khoản thu BILL${bill.id}`,
                                    })}>Tạo mã QR</Button>
                                  )}
                              </Td>
                            </Tr>
                          ))}
                        </Tbody>
                      </Table>
                    </Box>
                  )}
                </TabPanel>
                  <TabPanel px={0} pt={4}>
                  {voluntaryCampaigns.length === 0 ? (
                    <Text color="gray.500" py={6} textAlign="center">
                      Hiện chưa có đợt đóng góp tự nguyện nào đang mở.
                    </Text>
                  ) : (
                    <Box overflowX="auto">
                      <Table size="sm" variant="simple">
                        <Thead>
                          <Tr>
                            <Th>Mã đợt</Th>
                            <Th>Tên đợt đóng góp</Th>
                            <Th>Thời gian</Th>
                            <Th isNumeric>Mục tiêu (tùy chọn)</Th>
                            <Th>Mô tả</Th>
                            <Th>Ủng hộ</Th>
                          </Tr>
                        </Thead>
                        <Tbody>
                          {voluntaryCampaigns.map((c) => (
                            <Tr key={c.id}>
                              <Td fontWeight="600">{c.campaignCode}</Td>
                              <Td>{c.name}</Td>
                              <Td>{c.startsOn} → {c.endsOn}</Td>
                              <Td isNumeric>{formatVnd(c.targetAmount)}</Td>
                              <Td>{c.description || '—'}</Td>
                              <Td>
                                {qrHousehold && <Button size="sm" colorScheme="blue" onClick={() => {
                                  setDonationCampaign(c);
                                  setDonationAmount('');
                                }}>Ủng hộ qua QR</Button>}
                              </Td>
                            </Tr>
                          ))}
                        </Tbody>
                      </Table>
                    </Box>
                  )}
                </TabPanel>
                  <TabPanel px={0} pt={4}>
                  {payments.length === 0 ? (
                    <Text color="gray.500" py={6} textAlign="center">
                      Chưa có giao dịch thanh toán nào được ghi nhận.
                    </Text>
                  ) : (
                    <Box overflowX="auto">
                      <Table size="sm" variant="simple">
                        <Thead>
                          <Tr>
                            <Th>Mã biên lai</Th>
                            <Th>Đích thanh toán</Th>
                            <Th>Kênh / Phương thức</Th>
                            <Th isNumeric>Số tiền</Th>
                            <Th>Trạng thái</Th>
                            <Th>Thời điểm thu</Th>
                          </Tr>
                        </Thead>
                        <Tbody>
                          {payments.map((p) => (
                            <Tr key={p.id}>
                              <Td fontWeight="600">{p.receiptNumber}</Td>
                              <Td>{p.invoiceId ? `Invoice #${p.invoiceId}` : `Bill #${p.billId}`}</Td>
                              <Td>{p.paymentChannel || p.method}</Td>
                              <Td isNumeric fontWeight="600">{formatVnd(p.amount)}</Td>
                              <Td>
                                <Badge colorScheme={p.status === 'PAID' ? 'green' : 'gray'}>{p.status}</Badge>
                              </Td>
                              <Td fontSize="xs">{formatDateTime(p.paidAt || p.recordedAt)}</Td>
                            </Tr>
                          ))}
                        </Tbody>
                      </Table>
                    </Box>
                  )}
                </TabPanel>
                </TabPanels>
              )}
            </Tabs>
          </Card>
        </>
      )}

      <Modal isOpen={invoiceModal.isOpen} onClose={invoiceModal.onClose} size="3xl">
        <ModalOverlay />
        <ModalContent>
          <ModalHeader>
            Chi tiết hóa đơn {activeInvoice ? activeInvoice.invoiceNumber : ''}
          </ModalHeader>
          <ModalCloseButton />
          <ModalBody>
            {activeInvoice && (
              <Box>
                <SimpleGrid columns={{ base: 1, md: 3 }} spacing={3} mb={4}>
                  <Box>
                    <Text fontSize="xs" color="gray.500">Căn hộ</Text>
                    <Text fontWeight="600">{activeInvoice.apartmentNumber}</Text>
                  </Box>
                  <Box>
                    <Text fontSize="xs" color="gray.500">Tổng tiền</Text>
                    <Text fontWeight="600">{formatVnd(activeInvoice.totalAmount)}</Text>
                  </Box>
                  <Box>
                    <Text fontSize="xs" color="gray.500">Trạng thái</Text>
                    <Badge colorScheme={INVOICE_STATUS_COLOR[activeInvoice.status] || 'gray'}>
                      {activeInvoice.status}
                    </Badge>
                  </Box>
                </SimpleGrid>
                <Table size="sm" variant="simple">
                  <Thead>
                    <Tr>
                      <Th>Loại phí</Th>
                      <Th>Kỳ</Th>
                      <Th isNumeric>Số tiền</Th>
                      <Th>Trạng thái</Th>
                    </Tr>
                  </Thead>
                  <Tbody>
                    {(activeInvoice.bills || []).map((b) => (
                      <Tr key={b.id}>
                        <Td>
                          {b.feeTypeName || b.feeTypeCode || '—'}
                          {b.description && <Text fontSize="sm" color="gray.500">{b.description}</Text>}
                        </Td>
                        <Td>{b.billingMonth || '—'}</Td>
                        <Td isNumeric>{formatVnd(b.amountDue)}</Td>
                        <Td>
                          <Badge colorScheme={BILL_STATUS_COLOR[b.status] || 'gray'}>{b.status}</Badge>
                        </Td>
                      </Tr>
                    ))}
                  </Tbody>
                </Table>
              </Box>
            )}
          </ModalBody>
          <ModalFooter>
            {['ISSUED', 'UNPAID'].includes(activeInvoice?.status) && Number(activeInvoice.totalAmount) > 0 && (
              <Button colorScheme="blue" mr="3" onClick={() => {
                invoiceModal.onClose();
                setQrPayment({ amount: activeInvoice.totalAmount, apartmentNumber: activeInvoice.apartmentNumber, reference: activeInvoice.invoiceNumber, title: activeInvoice.invoiceNumber });
              }}>Thanh toán QR</Button>
            )}
            <Button onClick={invoiceModal.onClose}>Đóng</Button>
          </ModalFooter>
        </ModalContent>
      </Modal>
      {donationCampaign && (
        <Modal isOpen onClose={() => setDonationCampaign(null)} size="md">
          <ModalOverlay />
          <ModalContent>
            <ModalHeader>Ủng hộ · {donationCampaign.name}</ModalHeader>
            <ModalCloseButton />
            <ModalBody>
              <FormControl isRequired>
                <FormLabel>Số tiền ủng hộ (VND)</FormLabel>
                <Input type="number" min="1" max="999999999999999" step="1" inputMode="numeric"
                  value={donationAmount} onChange={(event) => setDonationAmount(event.target.value)} />
              </FormControl>
              <Text mt="2" fontSize="sm" color="gray.500">
                Nội dung chuyển khoản sẽ gắn với căn {qrHousehold?.apartmentNumber || 'của bạn'} và mã chiến dịch.
              </Text>
            </ModalBody>
            <ModalFooter gap="2">
              <Button onClick={() => setDonationCampaign(null)}>Hủy</Button>
              <Button colorScheme="blue" isDisabled={!Number.isSafeInteger(Number(donationAmount)) || Number(donationAmount) <= 0}
                onClick={() => {
                  setDonationCampaign(null);
                  setQrPayment({ amount: Math.round(Number(donationAmount)), apartmentNumber: qrHousehold?.apartmentNumber,
                    reference: `DONATE${donationCampaign.id}`, title: donationCampaign.name });
                }}>Tạo mã QR</Button>
            </ModalFooter>
          </ModalContent>
        </Modal>
      )}
      {qrPayment && <VietQrModal key={`${qrPayment.reference}-${qrPayment.amount}`} {...qrPayment} onClose={() => setQrPayment(null)} />}
    </Box>
  );
}
