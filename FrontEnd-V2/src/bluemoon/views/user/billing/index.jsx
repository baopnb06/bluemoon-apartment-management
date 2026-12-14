import { BlueMoonLogo } from '@/bluemoon/brand';
/* global BigInt */
import { useCallback, useState } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { BillList, ContributionList, InvoiceList, PaymentList, canPayInvoice } from './BillingTabs';
import {
  Alert,
  AlertDescription,
  AlertIcon,
  AlertTitle,
  Badge,
  Box,
  Button,
  Flex,
  Heading, HStack,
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
  useToast,
} from '@/bluemoon/ui';
import Card from '@/bluemoon/components/card/Card';
import { CompactId, EnumBadge, feeTypeLabel, formatDateTime, formatDay, formatPeriod, formatVnd } from '@/bluemoon/utils/formatters';
import InvoiceQrModal from '@/bluemoon/views/user/billing/InvoiceQrModal';
import ContributionQrDialog from '@/bluemoon/views/user/billing/ContributionQrDialog';
import {
  extractApiError,
  fetchDemoContributionAvailability,
  fetchResidentInvoice,
  fetchResidentBillingOverview,
  markAllResidentNotificationsRead,
  markResidentNotificationRead,
} from '@/bluemoon/views/user/billing/residentBillingApi';

export default function ResidentBillingPortal({ initialTab = 0, page = 'billing' }) {
  const notificationsOnly = page === 'notifications';
  const toast = useToast();
  const queryClient = useQueryClient();
  const cardBg = useColorModeValue('white', 'navy.800');

  const [selectedHouseholdId, setSelectedHouseholdId] = useState('');
  const billing = useQuery({
    queryKey: ['business', '/user/billing/overview', selectedHouseholdId ? { householdId: selectedHouseholdId } : undefined],
    queryFn: ({ signal }) => fetchResidentBillingOverview(selectedHouseholdId, signal),
    refetchOnMount: 'always',
    refetchInterval: (query) => query.state.fetchStatus === 'idle' ? 4000 : false,
    refetchIntervalInBackground: false,
  });
  const overview = billing.data;
  const loading = billing.isPending;
  const error = billing.isError
    ? extractApiError(billing.error, 'Kh?ng th? t?i th?ng tin kho?n thu v? th?ng b?o c?a c? d?n.') : '';
  const refresh = () => billing.refetch({ cancelRefetch: false });
  const [markingId, setMarkingId] = useState(null);
  const [markingAll, setMarkingAll] = useState(false);

  const [invoiceId, setInvoiceId] = useState(null);
  const [qrInvoice, setQrInvoice] = useState(null);
  const invoiceDetail = useQuery({
    queryKey: ['business', '/user/billing/invoices', invoiceId],
    queryFn: ({ signal }) => fetchResidentInvoice(invoiceId, signal),
    enabled: invoiceId != null,
  });
  const activeInvoice = invoiceDetail.data && (
    overview?.invoices?.find((entry) => String(entry.id) === String(invoiceId)) ?? invoiceDetail.data
  );
  const availability = useQuery({
    queryKey: ['business', '/user/billing/demo-contributions'],
    queryFn: ({ signal }) => fetchDemoContributionAvailability(signal),
    enabled: !notificationsOnly,
  });
  const [qrCampaign, setQrCampaign] = useState(null);
  const refreshBilling = useCallback(() => queryClient.invalidateQueries({
    queryKey: ['business', '/user/billing/overview'],
  }, { cancelRefetch: false }), [queryClient]);

  const onContributionSettled = useCallback((status) => {
    setQrCampaign(null);
    void refreshBilling();
    toast({ title: status === 'PAID' ? 'Đã ghi nhận đóng góp mô phỏng.' : 'Đợt đã ngừng nhận đóng góp.',
      status: status === 'PAID' ? 'success' : 'warning', isClosable: true });
  }, [refreshBilling, toast]);

  const onDemoSettled = useCallback(() => {
    setQrInvoice(null);
    void refreshBilling();
  }, [refreshBilling]);

  const handleMarkRead = async (notificationId) => {
    setMarkingId(notificationId);
    try {
      await markResidentNotificationRead(notificationId);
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
  const bills = overview?.bills || [];
  const invoices = (overview?.invoices || []).filter((invoice) => invoice.status !== 'DRAFT');
  const payments = overview?.payments || [];
  const voluntaryCampaigns = overview?.voluntaryCampaigns || [];
  const notifications = overview?.notifications || [];
  const unreadCount = overview?.unreadNotificationCount || 0;

  const invoicesById = new Map(invoices.map((invoice) => [String(invoice.id), invoice]));
  const debtWithoutIssuedInvoice = bills.filter((bill) => bill.obligation === 'MANDATORY' && bill.status === 'UNPAID'
    && invoicesById.get(String(bill.billingInvoiceId))?.status !== 'ISSUED').length;
  const issuedInvoicesTotal = invoices
    .filter((inv) => inv.status === 'ISSUED')
    .reduce((sum, inv) => sum + BigInt(inv.totalAmount ?? 0), 0n);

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
              onChange={(e) => { setInvoiceId(null); setSelectedHouseholdId(e.target.value); }}
            >
              {households.map((hh) => (
                <option key={hh.householdId} value={hh.householdId}>
                  Căn {hh.apartmentNumber} (Hộ #{hh.householdId})
                </option>
              ))}
            </Select>
          )}
          <Button size="sm" onClick={() => refresh()} isLoading={loading}>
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
          <Button size="sm" colorScheme="red" variant="outline" onClick={() => refresh()}>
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
          {!notificationsOnly && <SimpleGrid className="bm-resident-payment-summary" columns={{ base: 1, md: 3 }} spacing={4} mb={5}>
            <Card bg={cardBg} p={4}>
              <Stat>
                <StatLabel>Khoản bắt buộc chưa có hóa đơn phát hành</StatLabel>
                <StatNumber>{debtWithoutIssuedInvoice}</StatNumber>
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
                    <InvoiceList invoices={invoices} onView={setInvoiceId} onPay={setQrInvoice} />
                  </TabPanel>
                  <TabPanel px={0} pt={4}>
                    <BillList bills={bills} invoicesById={invoicesById} onView={setInvoiceId} onPay={setQrInvoice} />
                  </TabPanel>
                  <TabPanel px={0} pt={4}>
                    <ContributionList campaigns={voluntaryCampaigns} availability={availability} onContribute={setQrCampaign} />
                  </TabPanel>
                  <TabPanel px={0} pt={4}>
                    <PaymentList payments={payments} invoicesById={invoicesById} onView={setInvoiceId} />
                  </TabPanel>
                </TabPanels>
              )}
            </Tabs>
          </Card>
        </>
      )}

      <Modal isOpen={invoiceId != null} onClose={() => setInvoiceId(null)} size="3xl">
        <ModalOverlay />
        <ModalContent>
          <ModalHeader>
            Chi tiết hóa đơn {activeInvoice && <CompactId value={activeInvoice.invoiceNumber} />}
          </ModalHeader>
          <ModalCloseButton />
          <ModalBody>
            {invoiceDetail.isPending && <Spinner label="?ang t?i h?a ??n" />}
            {invoiceDetail.isError && <Alert status="error">
              <AlertIcon />{extractApiError(invoiceDetail.error, 'Kh?ng t?i ???c chi ti?t h?a ??n.')}
              <Button size="sm" variant="outline" onClick={() => invoiceDetail.refetch()}>Th? l?i</Button>
            </Alert>}
            {activeInvoice && (
              <Box>
                <div className="bm-invoice-summary">
                  <BlueMoonLogo /><EnumBadge value={activeInvoice.status} />
                </div>
                <SimpleGrid columns={{ base: 2, md: 3 }} spacing={3} mb={4}>
                  <Box>
                    <Text fontSize="xs" color="gray.500">Căn hộ</Text>
                    <Text fontWeight="600">{activeInvoice.apartmentNumber}</Text>
                  </Box>
                  <Box>
                    <Text fontSize="xs" color="gray.500">Tổng tiền</Text>
                    <Text fontWeight="600">{formatVnd(activeInvoice.totalAmount)}</Text>
                  </Box>
                  <Box>
                    <Text fontSize="xs" color="gray.500">Hạn thanh toán</Text>
                    <Text fontWeight="600">{formatDay(activeInvoice.dueDate)}</Text>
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
                          {b.feeTypeName || feeTypeLabel(b.feeTypeCode)}
                          {b.description && <Text fontSize="sm" color="gray.500">{b.description}</Text>}
                        </Td>
                        <Td>{formatPeriod(b.billingMonth)}</Td>
                        <Td isNumeric>{formatVnd(b.amountDue)}</Td>
                        <Td>
                          <EnumBadge value={b.status} />
                        </Td>
                      </Tr>
                    ))}
                  </Tbody>
                </Table>
                {payments.some((payment) => String(payment.invoiceId) === String(activeInvoice.id)) &&
                  <div className="mt-5">
                    <Heading size="sm" mb={2}>Lịch sử thanh toán</Heading>
                    {payments.filter((payment) => String(payment.invoiceId) === String(activeInvoice.id)).map((payment) =>
                      <p className="flex flex-wrap justify-between gap-2 border-b py-2 text-sm" key={payment.id}>
                        <CompactId value={payment.receiptNumber} />
                        <span>{formatDay(payment.paidAt)} · <strong>{formatVnd(payment.amount)}</strong></span>
                      </p>)}
                  </div>}
              </Box>
            )}
          </ModalBody>
          <ModalFooter>
            {canPayInvoice(activeInvoice) && (
              <Button colorScheme="blue" mr="3" onClick={() => {
                setInvoiceId(null);
                setQrInvoice(activeInvoice);
              }}>Thanh toán QR</Button>
            )}
            <Button onClick={() => setInvoiceId(null)}>Đóng</Button>
          </ModalFooter>
        </ModalContent>
      </Modal>
      {qrCampaign && <ContributionQrDialog key={qrCampaign.id} campaign={qrCampaign} households={households}
        selectedHouseholdId={selectedHouseholdId} onClose={() => setQrCampaign(null)} onSettled={onContributionSettled} />}
      {qrInvoice && <InvoiceQrModal key={qrInvoice.id} invoice={qrInvoice}
        onClose={() => setQrInvoice(null)} onDemoSettled={onDemoSettled} />}
    </Box>
  );
}
