import React, { useEffect, useState } from 'react';
import {
  Badge,
  Box,
  Button,
  Divider,
  Modal,
  ModalBody,
  ModalCloseButton,
  ModalContent,
  ModalFooter,
  ModalHeader,
  ModalOverlay,
  SimpleGrid,
  Spinner,
  Table,
  Tbody,
  Td,
  Text,
  Th,
  Thead,
  Tr,
  useToast,
} from '@chakra-ui/react';
import { extractApiError, getFeeCampaignDetail } from './feeCampaignApi';

const formatVnd = (value) => {
  if (value == null) return '—';
  return `${Number(value).toLocaleString('vi-VN')} đ`;
};

export default function CampaignDetailModal({ isOpen, onClose, campaignId }) {
  const toast = useToast();
  const [loading, setLoading] = useState(false);
  const [detail, setDetail] = useState(null);

  useEffect(() => {
    if (!isOpen || !campaignId) return;
    let active = true;
    setLoading(true);
    getFeeCampaignDetail(campaignId)
      .then((data) => {
        if (active) setDetail(data);
      })
      .catch((error) => {
        toast({
          title: 'Không thể tải chi tiết đợt thu',
          description: extractApiError(error),
          status: 'error',
          duration: 3500,
          isClosable: true,
        });
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [isOpen, campaignId, toast]);

  const campaign = detail?.campaign;
  const bills = detail?.bills || [];

  return (
    <Modal isOpen={isOpen} onClose={onClose} size="4xl" scrollBehavior="inside">
      <ModalOverlay />
      <ModalContent>
        <ModalHeader>
          Chi tiết đợt thu {campaign ? `— ${campaign.campaignCode}` : ''}
        </ModalHeader>
        <ModalCloseButton />
        <ModalBody>
          {loading ? (
            <Box py={8} textAlign="center">
              <Spinner />
            </Box>
          ) : campaign ? (
            <Box>
              <SimpleGrid columns={{ base: 1, md: 3 }} spacing={3} mb={4}>
                <Box>
                  <Text fontSize="xs" color="gray.500">Tên đợt thu</Text>
                  <Text fontWeight="600">{campaign.name}</Text>
                </Box>
                <Box>
                  <Text fontSize="xs" color="gray.500">Loại phí / Cách tính</Text>
                  <Text fontWeight="600">{campaign.feeTypeCode} ({campaign.calculationBasis})</Text>
                </Box>
                <Box>
                  <Text fontSize="xs" color="gray.500">Trạng thái</Text>
                  <Badge colorScheme="blue">{campaign.status}</Badge>
                </Box>
                <Box>
                  <Text fontSize="xs" color="gray.500">Kỳ thu / Hạn thu</Text>
                  <Text>{campaign.billingMonth} / {campaign.dueDate || '—'}</Text>
                </Box>
                <Box>
                  <Text fontSize="xs" color="gray.500">Đơn giá cấu hình</Text>
                  <Text fontWeight="600">{formatVnd(campaign.unitPrice)}</Text>
                </Box>
                <Box>
                  <Text fontSize="xs" color="gray.500">Số bill đã phát hành / Tổng tiền</Text>
                  <Text fontWeight="600">{campaign.billCount} bill · {formatVnd(campaign.totalAmountDue)}</Text>
                </Box>
              </SimpleGrid>

              <Divider my={4} />

              <Text fontWeight="700" mb={2}>Danh sách khoản thu đã snapshot ({bills.length})</Text>
              {bills.length === 0 ? (
                <Text color="gray.500" py={4}>Chưa có khoản thu nào được phát hành trong đợt này.</Text>
              ) : (
                <Box overflowX="auto">
                  <Table size="sm" variant="simple">
                    <Thead>
                      <Tr>
                        <Th>Bill ID</Th>
                        <Th>Căn hộ</Th>
                        <Th>Hộ ID</Th>
                        <Th isNumeric>Diện tích / SL</Th>
                        <Th isNumeric>Đơn giá snapshot</Th>
                        <Th isNumeric>Số tiền</Th>
                        <Th>Trạng thái</Th>
                        <Th>Source Key</Th>
                      </Tr>
                    </Thead>
                    <Tbody>
                      {bills.map((bill) => (
                        <Tr key={bill.id}>
                          <Td>{bill.id}</Td>
                          <Td fontWeight="600">{bill.apartmentNumber}</Td>
                          <Td>{bill.householdId}</Td>
                          <Td isNumeric>
                            {bill.areaM2 != null ? `${bill.areaM2} m²` : bill.quantity != null ? bill.quantity : '—'}
                          </Td>
                          <Td isNumeric>{formatVnd(bill.unitPriceSnapshot)}</Td>
                          <Td isNumeric fontWeight="600">{formatVnd(bill.amountDue)}</Td>
                          <Td>
                            <Badge colorScheme={bill.status === 'PAID' ? 'green' : 'orange'}>{bill.status}</Badge>
                          </Td>
                          <Td fontSize="xs">{bill.sourceKey}</Td>
                        </Tr>
                      ))}
                    </Tbody>
                  </Table>
                </Box>
              )}
            </Box>
          ) : (
            <Text color="gray.500">Không có dữ liệu.</Text>
          )}
        </ModalBody>
        <ModalFooter>
          <Button onClick={onClose}>Đóng</Button>
        </ModalFooter>
      </ModalContent>
    </Modal>
  );
}
