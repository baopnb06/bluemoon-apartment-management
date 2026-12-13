import { BlueMoonLogo } from '@/bluemoon/brand';
/* global BigInt */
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
  useDisclosure,
  useToast,
} from '@/bluemoon/ui';
import Card from '@/bluemoon/components/card/Card';
import { CompactId, EnumBadge, feeTypeLabel, formatArea, formatDateTime, formatDay, formatPeriod, formatVnd } from '@/bluemoon/utils/formatters';
import InvoiceQrModal from '@/bluemoon/views/user/billing/InvoiceQrModal';
import ContributionQrDialog from '@/bluemoon/views/user/billing/ContributionQrDialog';
import {
  extractApiError,
  fetchDemoContributionAvailability,
  fetchResidentBillingOverview,
  markAllResidentNotificationsRead,
  markResidentNotificationRead,
} from '@/bluemoon/views/user/billing/residentBillingApi';

const canPayInvoice = (invoice) => invoice?.status === 'ISSUED' && Number(invoice.totalAmount) > 0;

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
  const [qrInvoice, setQrInvoice] = useState(null);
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
        {canPayInvoice(invoice) && (
          <Button size="sm" colorScheme="blue" onClick={() => setQrInvoice(invoice)}>Thanh toán QR</Button>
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

  const [demoContributions, setDemoContributions] = useState(false);
  const [qrCampaign, setQrCampaign] = useState(null);
  useEffect(() => {
    const request = new AbortController();
    fetchDemoContributionAvailability(request.signal).then((data) => {
      if (!request.signal.aborted) setDemoContributions(data.enabled);
    }).catch(() => {});
    return () => request.abort();
  }, []);

  const onContributionSettled = useCallback((status) => {
    setQrCampaign(null);
    loadOverview();
    toast({ title: status === 'PAID' ? 'Đã ghi nhận đóng góp mô phỏng.' : 'Đợt đã ngừng nhận đóng góp.',
      status: status === 'PAID' ? 'success' : 'warning', isClosable: true });
  }, [loadOverview, toast]);

  const onDemoSettled = useCallback(() => {
    setQrInvoice(null);
    loadOverview();
  }, [loadOverview]);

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
  const bills = overview?.bills || [];
  const invoices = overview?.invoices || [];
  const payments = overview?.payments || [];
  const voluntaryCampaigns = overview?.voluntaryCampaigns || [];
  const notifications = overview?.notifications || [];
  const unreadCount = overview?.unreadNotificationCount || 0;

  const unpaidBillsCount = bills.filter((b) => b.status === 'UNPAID' && b.obligation === 'MANDATORY').length;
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
          {!notificationsOnly && <SimpleGrid className="bm-resident-payment-summary" columns={{ base: 1, md: 3 }} spacing={4} mb={5}>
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
                {debtWithoutIssuedInvoice > 0 &&
                  <Text fontSize="sm">{debtWithoutIssuedInvoice} khoản chưa có hóa đơn chờ thanh toán.</Text>}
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
                          <CompactId value={inv.invoiceNumber} fontWeight="600" />
                          <EnumBadge value={inv.status} />
                        </Flex>
                        <Text mb="2">{inv.apartmentNumber || `Hộ #${inv.householdId}`} · {formatVnd(inv.totalAmount)}</Text>
                        {inv.dueDate && <Text mb="2" fontSize="sm">Hạn thanh toán {formatDay(inv.dueDate)}</Text>}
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
                              <Td fontWeight="600"><CompactId value={inv.invoiceNumber} /></Td>
                              <Td>{inv.apartmentNumber || `Hộ #${inv.householdId}`}</Td>
                              <Td>{formatDay(inv.dueDate)}</Td>
                              <Td isNumeric fontWeight="600">{formatVnd(inv.totalAmount)}</Td>
                              <Td>
                                <EnumBadge value={inv.status} />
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
                          {bills.map((bill) => {
                            const invoice = invoicesById.get(String(bill.billingInvoiceId));
                            const unpaidMandatory = bill.status === 'UNPAID' && bill.obligation === 'MANDATORY';
                            return (
                            <Tr key={bill.id}>
                              <Td fontWeight="600">{bill.apartmentNumber}</Td>
                              <Td>
                                {bill.feeTypeName || feeTypeLabel(bill.feeTypeCode)}
                                {bill.description && <Text fontSize="sm" color="gray.500">{bill.description}</Text>}
                              </Td>
                              <Td>{formatPeriod(bill.billingMonth)}</Td>
                              <Td isNumeric>
                                {bill.areaM2 != null ? formatArea(bill.areaM2) : bill.quantity ?? '—'}
                              </Td>
                              <Td isNumeric>{formatVnd(bill.unitPriceSnapshot)}</Td>
                              <Td isNumeric fontWeight="600">{formatVnd(bill.amountDue)}</Td>
                              <Td>{formatDay(bill.dueDate)}</Td>
                              <Td>
                                <EnumBadge value={bill.status} />
                                {unpaidMandatory && (
                                  <Text fontSize="xs" mt={1}>
                                    {invoice?.status === 'ISSUED'
                                      ? 'Đã lập hóa đơn' : invoice?.status === 'CANCELLED'
                                        ? 'Hóa đơn đã hủy · còn khoản phải nộp' : 'Chưa có hóa đơn phát hành'}
                                  </Text>
                                )}
                              </Td>
                              <Td>
                                {unpaidMandatory && canPayInvoice(invoice) &&
                                  <Button size="sm" colorScheme="blue" onClick={() => setQrInvoice(invoice)}>
                                    Thanh toán hóa đơn qua QR
                                  </Button>}
                              </Td>
                            </Tr>
                            );
                          })}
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
                            {demoContributions && households.length > 0 && <Th>Đóng góp</Th>}
                          </Tr>
                        </Thead>
                        <Tbody>
                          {voluntaryCampaigns.map((c) => (
                            <Tr key={c.id}>
                              <Td fontWeight="600">{c.campaignCode}</Td>
                              <Td>{c.name}</Td>
                              <Td>{formatDay(c.startsOn)} – {formatDay(c.endsOn)}</Td>
                              <Td isNumeric>{formatVnd(c.targetAmount)}</Td>
                              <Td>{c.description || '—'}</Td>
                              {demoContributions && households.length > 0 && <Td>
                                <Button size="sm" colorScheme="blue" onClick={() => setQrCampaign(c)}>Đóng góp qua QR Demo</Button>
                              </Td>}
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
                              <Td>{p.invoiceId ? 'Hóa đơn' : 'Khoản thu'}</Td>
                              <Td>{p.providerCode === 'BLUEMOON_DEMO' ? 'QR mô phỏng' : <EnumBadge value={p.paymentChannel || p.method} />}</Td>
                              <Td isNumeric fontWeight="600">{formatVnd(p.amount)}</Td>
                              <Td>
                                <EnumBadge value={p.status} />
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
            Chi tiết hóa đơn {activeInvoice && <CompactId value={activeInvoice.invoiceNumber} />}
          </ModalHeader>
          <ModalCloseButton />
          <ModalBody>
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
                invoiceModal.onClose();
                setQrInvoice(activeInvoice);
              }}>Thanh toán QR</Button>
            )}
            <Button onClick={invoiceModal.onClose}>Đóng</Button>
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
