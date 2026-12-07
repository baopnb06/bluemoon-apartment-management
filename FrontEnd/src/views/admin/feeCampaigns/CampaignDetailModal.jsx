import React, { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  AlertIcon,
  Badge,
  Box,
  Button,
  Checkbox,
  CheckboxGroup,
  Divider,
  HStack,
  Input,
  Modal,
  ModalBody,
  ModalCloseButton,
  ModalContent,
  ModalFooter,
  ModalHeader,
  ModalOverlay,
  Popover,
  PopoverArrow,
  PopoverBody,
  PopoverCloseButton,
  PopoverContent,
  PopoverHeader,
  PopoverTrigger,
  Progress,
  SimpleGrid,
  Spinner,
  Table,
  Tbody,
  Td,
  Text,
  Th,
  Thead,
  Tr,
  VStack,
  useToast,
} from '@chakra-ui/react';
import {
  addFeeCampaignParticipants,
  extractApiError,
  getFeeCampaignContributions,
  getFeeCampaignDetail,
  getFeeCampaignParticipantOptions,
} from './feeCampaignApi';

const formatVnd = (value) => (value == null ? '—' : `${Number(value).toLocaleString('vi-VN')} đ`);
const PAYMENT_LABEL = {
  UNPAID: 'Đang chờ',
  PAID: 'Đã đóng',
  FAILED: 'Giao dịch lỗi',
  REFUNDED: 'Đã hoàn tiền',
};
const PARTICIPANT_LABEL = {
  NO_TRANSACTION: 'Chưa có giao dịch',
  PAID: 'Đã đóng',
  PENDING: 'Đang chờ xử lý',
  FAILED: 'Giao dịch lỗi',
  REFUNDED: 'Đã hoàn tiền',
};
const PAYMENT_COLOR = { UNPAID: 'yellow', PAID: 'green', FAILED: 'red', REFUNDED: 'purple' };
const PARTICIPANT_COLOR = { NO_TRANSACTION: 'gray', PAID: 'green', PENDING: 'yellow', FAILED: 'red', REFUNDED: 'purple' };

export default function CampaignDetailModal({ isOpen, onClose, campaignId }) {
  const toast = useToast();
  const [loading, setLoading] = useState(false);
  const [detail, setDetail] = useState(null);
  const [contributions, setContributions] = useState(null);
  const [participantOptions, setParticipantOptions] = useState([]);
  const [selectedHouseholdIds, setSelectedHouseholdIds] = useState([]);
  const [participantSearch, setParticipantSearch] = useState('');
  const [addingParticipant, setAddingParticipant] = useState(false);

  const loadDetail = useCallback(async (id, isActive = () => true) => {
    const nextDetail = await getFeeCampaignDetail(id);
    if (!isActive()) return;
    setDetail(nextDetail);
    if (nextDetail?.campaign?.obligation === 'VOLUNTARY') {
      const nextOverview = await getFeeCampaignContributions(id);
      if (!isActive()) return;
      setContributions(nextOverview);
      if (nextDetail.campaign.status === 'OPEN') {
        const options = await getFeeCampaignParticipantOptions(id);
        if (isActive()) setParticipantOptions(Array.isArray(options) ? options : []);
      } else {
        setParticipantOptions([]);
      }
    } else {
      setContributions(null);
      setParticipantOptions([]);
    }
  }, []);

  useEffect(() => {
    if (!isOpen || !campaignId) return undefined;
    let active = true;
    setLoading(true);
    setDetail(null);
    setContributions(null);
    setParticipantOptions([]);
    setSelectedHouseholdIds([]);
    setParticipantSearch('');
    loadDetail(campaignId, () => active)
      .catch((error) => {
        if (active) {
          toast({
            title: 'Không thể tải chi tiết đợt thu',
            description: extractApiError(error),
            status: 'error',
            duration: 3500,
            isClosable: true,
          });
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [isOpen, campaignId, loadDetail, toast]);

  const handleAddParticipant = async () => {
    if (selectedHouseholdIds.length === 0 || !campaignId) return;
    setAddingParticipant(true);
    try {
      const result = await addFeeCampaignParticipants(campaignId, selectedHouseholdIds);
      const createdCount = result?.createdCount || 0;
      const existingCount = result?.existingCount || 0;
      toast({
        title: `Đã thêm ${createdCount} hộ${existingCount ? `; ${existingCount} hộ đã tham gia trước đó` : ''}.`,
        status: createdCount > 0 ? 'success' : 'info',
        duration: 2500,
        isClosable: true,
      });
      setSelectedHouseholdIds([]);
      setParticipantSearch('');
      await loadDetail(campaignId);
    } catch (error) {
      toast({
        title: 'Không thể thêm hộ tham gia',
        description: extractApiError(error),
        status: 'error',
        duration: 4000,
        isClosable: true,
      });
    } finally {
      setAddingParticipant(false);
    }
  };

  const campaign = detail?.campaign;
  const bills = detail?.bills || [];
  const participants = contributions?.participants || [];
  const target = Number(contributions?.targetAmount || 0);
  const contributed = Number(contributions?.totalContributed || 0);
  const progress = target > 0 ? Math.min((contributed / target) * 100, 100) : null;
  const normalizedParticipantSearch = participantSearch.trim().toLocaleLowerCase();
  const visibleParticipantOptions = participantOptions.filter((option) =>
    !normalizedParticipantSearch
    || option.householdCode?.toLocaleLowerCase().includes(normalizedParticipantSearch)
    || option.apartmentNumber?.toLocaleLowerCase().includes(normalizedParticipantSearch)
  );
  const visibleParticipantIds = visibleParticipantOptions.map((option) => String(option.householdId));
  const selectedVisibleCount = visibleParticipantIds.filter((id) => selectedHouseholdIds.includes(id)).length;
  const allVisibleSelected = visibleParticipantIds.length > 0 && selectedVisibleCount === visibleParticipantIds.length;

  const toggleVisibleParticipants = () => {
    setSelectedHouseholdIds((current) => {
      if (allVisibleSelected) {
        return current.filter((id) => !visibleParticipantIds.includes(id));
      }
      return Array.from(new Set([...current, ...visibleParticipantIds]));
    });
  };

  return (
    <Modal isOpen={isOpen} onClose={onClose} size="6xl" scrollBehavior="inside">
      <ModalOverlay />
      <ModalContent>
        <ModalHeader>Chi tiết đợt thu {campaign ? `— ${campaign.campaignCode}` : ''}</ModalHeader>
        <ModalCloseButton />
        <ModalBody>
          {loading ? (
            <Box py={8} textAlign="center"><Spinner /></Box>
          ) : campaign ? (
            <Box>
              <SimpleGrid columns={{ base: 1, md: 3 }} spacing={3} mb={4}>
                <Box><Text fontSize="xs" color="gray.500">Tên đợt thu</Text><Text fontWeight="600">{campaign.name}</Text></Box>
                <Box><Text fontSize="xs" color="gray.500">Loại phí / Cách tính</Text><Text fontWeight="600">{campaign.feeTypeCode} ({campaign.calculationBasis})</Text></Box>
                <Box><Text fontSize="xs" color="gray.500">Trạng thái</Text><Badge colorScheme="blue">{campaign.status}</Badge></Box>
                <Box><Text fontSize="xs" color="gray.500">Thời gian</Text><Text>{campaign.startsOn} – {campaign.endsOn}</Text></Box>
                <Box><Text fontSize="xs" color="gray.500">Hạn đóng góp</Text><Text>{campaign.dueDate || 'Không đặt hạn'}</Text></Box>
                {campaign.obligation === 'VOLUNTARY' ? (
                  <Box><Text fontSize="xs" color="gray.500">Mục tiêu (tùy chọn)</Text><Text fontWeight="600">{formatVnd(campaign.targetAmount)}</Text></Box>
                ) : (
                  <Box><Text fontSize="xs" color="gray.500">Đơn giá cấu hình</Text><Text fontWeight="600">{formatVnd(campaign.unitPrice)}</Text></Box>
                )}
              </SimpleGrid>

              {campaign.obligation === 'VOLUNTARY' ? (
                <>
                  <Alert status="info" borderRadius="md" mb={4}>
                    <AlertIcon />
                    Tham gia không tạo công nợ. Tổng đã góp chỉ cộng các payment có trạng thái PAID; màn hình này không ghi nhận thanh toán.
                  </Alert>
                  <SimpleGrid columns={{ base: 1, md: 3 }} spacing={3} mb={4}>
                    <Box><Text color="gray.500" fontSize="sm">Hộ tham gia</Text><Text fontWeight="700">{contributions?.participantCount ?? 0}</Text></Box>
                    <Box><Text color="gray.500" fontSize="sm">Đã góp hợp lệ</Text><Text fontWeight="700">{formatVnd(contributions?.totalContributed)}</Text></Box>
                    <Box><Text color="gray.500" fontSize="sm">Giao dịch PAID / lỗi / hoàn tiền</Text><Text fontWeight="700">{contributions?.successfulPaymentCount ?? 0} / {contributions?.failedPaymentCount ?? 0} / {contributions?.refundedPaymentCount ?? 0}</Text></Box>
                  </SimpleGrid>
                  {progress != null && <Progress value={progress} colorScheme="green" borderRadius="md" mb={4} aria-label="Tiến độ đóng góp theo các payment PAID" />}

                  {campaign.status === 'OPEN' && (
                    <HStack mb={4} align="center" spacing={3} wrap="wrap">
                      <Popover placement="bottom-start" closeOnBlur={false}>
                        <PopoverTrigger>
                          <Button variant="outline" minW="360px" justifyContent="space-between">
                            {selectedHouseholdIds.length > 0
                              ? `Đã chọn ${selectedHouseholdIds.length} hộ`
                              : 'Chọn hộ tự nguyện tham gia'}
                          </Button>
                        </PopoverTrigger>
                        <PopoverContent minW="420px">
                          <PopoverArrow />
                          <PopoverCloseButton />
                          <PopoverHeader>Chọn một hoặc nhiều hộ</PopoverHeader>
                          <PopoverBody>
                            <Input
                              mb={3}
                              placeholder="Tìm mã hộ hoặc căn hộ"
                              value={participantSearch}
                              onChange={(event) => setParticipantSearch(event.target.value)}
                            />
                            <Checkbox
                              mb={2}
                              isChecked={allVisibleSelected}
                              isIndeterminate={selectedVisibleCount > 0 && !allVisibleSelected}
                              onChange={toggleVisibleParticipants}
                            >
                              Chọn tất cả hộ đang hiển thị ({visibleParticipantOptions.length})
                            </Checkbox>
                            <Box maxH="280px" overflowY="auto" borderWidth="1px" borderRadius="md" p={2}>
                              {visibleParticipantOptions.length === 0 ? (
                                <Text color="gray.500" py={2}>Không còn hộ phù hợp để thêm.</Text>
                              ) : (
                                <CheckboxGroup
                                  value={selectedHouseholdIds}
                                  onChange={(values) => setSelectedHouseholdIds(values.map(String))}
                                >
                                  <VStack align="stretch" spacing={2}>
                                    {visibleParticipantOptions.map((option) => (
                                      <Checkbox key={option.householdId} value={String(option.householdId)}>
                                        {option.householdCode} — {option.apartmentNumber}
                                      </Checkbox>
                                    ))}
                                  </VStack>
                                </CheckboxGroup>
                              )}
                            </Box>
                          </PopoverBody>
                        </PopoverContent>
                      </Popover>
                      <Button
                        colorScheme="brand"
                        onClick={handleAddParticipant}
                        isDisabled={selectedHouseholdIds.length === 0}
                        isLoading={addingParticipant}
                      >
                        Thêm {selectedHouseholdIds.length || ''} hộ tham gia
                      </Button>
                    </HStack>
                  )}

                  <Text fontWeight="700" mb={2}>Hộ tham gia và lịch sử đóng góp ({participants.length})</Text>
                  {participants.length === 0 ? (
                    <Text color="gray.500" py={4}>Chưa có hộ tự nguyện tham gia đợt này.</Text>
                  ) : (
                    <Box overflowX="auto">
                      <Table size="sm" variant="simple">
                        <Thead><Tr><Th>Hộ</Th><Th>Căn hộ</Th><Th>Trạng thái đóng góp</Th><Th>Lịch sử giao dịch</Th></Tr></Thead>
                        <Tbody>
                          {participants.map((participant) => (
                            <Tr key={participant.billId}>
                              <Td>{participant.householdCode || participant.householdId}</Td>
                              <Td>{participant.apartmentNumber || '—'}</Td>
                              <Td><Badge colorScheme={PARTICIPANT_COLOR[participant.contributionStatus] || 'gray'}>{PARTICIPANT_LABEL[participant.contributionStatus] || participant.contributionStatus}</Badge></Td>
                              <Td>
                                {participant.payments.length === 0 ? (
                                  <Text color="gray.500">Chưa có giao dịch</Text>
                                ) : (
                                  <Box>
                                    {participant.payments.map((payment) => (
                                      <HStack key={payment.paymentId} spacing={2} mb={1} flexWrap="wrap">
                                        <Badge colorScheme={PAYMENT_COLOR[payment.status] || 'gray'}>{PAYMENT_LABEL[payment.status] || payment.status}</Badge>
                                        <Text>{formatVnd(payment.amount)}</Text>
                                        <Text fontSize="xs" color="gray.500">{payment.receiptNumber}</Text>
                                        {payment.payerResidentId && <Text fontSize="xs" color="gray.500">Cư dân #{payment.payerResidentId}</Text>}
                                        <Text fontSize="xs" color="gray.500">{payment.paidAt || payment.recordedAt || ''}</Text>
                                      </HStack>
                                    ))}
                                  </Box>
                                )}
                              </Td>
                            </Tr>
                          ))}
                        </Tbody>
                      </Table>
                    </Box>
                  )}
                </>
              ) : (
                <>
                  <Divider my={4} />
                  <Text fontWeight="700" mb={2}>Danh sách khoản thu đã snapshot ({bills.length})</Text>
                  {bills.length === 0 ? (
                    <Text color="gray.500" py={4}>Chưa có khoản thu nào được phát hành trong đợt này.</Text>
                  ) : (
                    <Box overflowX="auto">
                      <Table size="sm" variant="simple">
                        <Thead><Tr><Th>Bill ID</Th><Th>Căn hộ</Th><Th>Hộ ID</Th><Th isNumeric>Diện tích / SL</Th><Th isNumeric>Đơn giá snapshot</Th><Th isNumeric>Số tiền</Th><Th>Trạng thái bill</Th><Th>Source Key</Th></Tr></Thead>
                        <Tbody>
                          {bills.map((bill) => (
                            <Tr key={bill.id}>
                              <Td>{bill.id}</Td><Td fontWeight="600">{bill.apartmentNumber}</Td><Td>{bill.householdId}</Td>
                              <Td isNumeric>{bill.areaM2 != null ? `${bill.areaM2} m²` : bill.quantity ?? '—'}</Td>
                              <Td isNumeric>{formatVnd(bill.unitPriceSnapshot)}</Td><Td isNumeric fontWeight="600">{formatVnd(bill.amountDue)}</Td>
                              <Td><Badge colorScheme={bill.status === 'PAID' ? 'green' : 'orange'}>{bill.status}</Badge></Td><Td fontSize="xs">{bill.sourceKey}</Td>
                            </Tr>
                          ))}
                        </Tbody>
                      </Table>
                    </Box>
                  )}
                </>
              )}
            </Box>
          ) : (
            <Text color="gray.500">Không có dữ liệu.</Text>
          )}
        </ModalBody>
        <ModalFooter><Button onClick={onClose}>Đóng</Button></ModalFooter>
      </ModalContent>
    </Modal>
  );
}
