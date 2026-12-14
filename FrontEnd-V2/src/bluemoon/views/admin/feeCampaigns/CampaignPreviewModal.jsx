import React, { useEffect, useState } from 'react';
import {
  Alert, AlertIcon, Box, Button, Checkbox, Modal, ModalBody, ModalCloseButton,
  ModalContent, ModalFooter, ModalHeader, ModalOverlay, Spinner, Table, Tbody,
  Td, Text, Th, Thead, Tr, useToast,
} from '@/bluemoon/ui';
import { extractApiError, issueFeeCampaign, previewFeeCampaign } from '@/bluemoon/views/admin/feeCampaigns/feeCampaignApi';

const money = (value) => value == null ? '—' : `${Number(value).toLocaleString('vi-VN')} đ`;

export default function CampaignPreviewModal({ isOpen, onClose, campaign, onIssued }) {
  const toast = useToast();
  const [preview, setPreview] = useState(null);
  const [loading, setLoading] = useState(false);
  const [issuing, setIssuing] = useState(false);
  const [confirmed, setConfirmed] = useState(false);

  useEffect(() => {
    if (!isOpen || !campaign?.id) return undefined;
    let current = true;
    setLoading(true);
    setPreview(null);
    setConfirmed(false);
    previewFeeCampaign(campaign.id).then((data) => {
      if (current) setPreview(data);
    }).catch((error) => toast({ title: 'Không tải được preview', description: extractApiError(error), status: 'error' }))
      .finally(() => { if (current) setLoading(false); });
    return () => { current = false; };
  }, [campaign?.id, isOpen, toast]);

  const issue = async () => {
    if (!preview || !confirmed) return;
    setIssuing(true);
    try {
      const result = await issueFeeCampaign(campaign.id, preview.confirmationToken);
      toast({ title: `Đã phát hành ${result.createdCount} bill; ${result.existingCount} bill đã tồn tại.`, status: 'success' });
      onIssued();
      onClose();
    } catch (error) {
      toast({ title: 'Phát hành thất bại', description: extractApiError(error), status: 'error', duration: 5000 });
    } finally { setIssuing(false); }
  };

  return (
    <Modal isOpen={isOpen} onClose={onClose} size="6xl" scrollBehavior="inside">
      <ModalOverlay /><ModalContent>
        <ModalHeader>Preview phát hành · {campaign?.campaignCode}</ModalHeader><ModalCloseButton />
        <ModalBody>
          <Alert status="warning" mb={4}><AlertIcon />{preview?.policy || 'Hộ hiệu lực ngày đầu tháng; không prorate; căn trống bị loại.'}</Alert>
          {loading ? <Box py={8} textAlign="center"><Spinner /></Box> : preview && <>
            <Text mb={3}>Đủ điều kiện: <b>{preview.eligibleCount}</b> hộ · Tổng dự kiến: <b>{money(preview.totalAmountDue)}</b></Text>
            <Box overflowX="auto"><Table size="sm"><Thead><Tr><Th>Hộ</Th><Th>Căn hộ</Th><Th isNumeric>Diện tích</Th><Th isNumeric>Đơn giá/m²</Th><Th isNumeric>Dự kiến</Th><Th>Kết quả</Th></Tr></Thead>
              <Tbody>{preview.items.map((item) => <Tr key={item.householdId}>
                <Td>{item.householdId}</Td><Td>{item.apartmentNumber || '—'}</Td>
                <Td isNumeric>{item.areaM2 == null ? '—' : `${item.areaM2} m²`}</Td>
                <Td isNumeric>{money(item.unitPrice)}</Td><Td isNumeric>{money(item.amountDue)}</Td>
                <Td>{item.eligible ? 'Đủ điều kiện' : item.reason}</Td>
              </Tr>)}</Tbody></Table></Box>
            <Checkbox mt={4} isChecked={confirmed} onChange={(event) => setConfirmed(event.target.checked)}>
              Tôi xác nhận danh sách, diện tích và số tiền dự kiến trước khi phát hành.
            </Checkbox>
          </>}
        </ModalBody>
        <ModalFooter><Button mr={3} onClick={onClose}>Đóng</Button>
          <Button colorScheme="brand" onClick={issue} isLoading={issuing} isDisabled={!preview || !confirmed || preview.eligibleCount === 0}>Xác nhận và phát hành</Button>
        </ModalFooter>
      </ModalContent>
    </Modal>
  );
}
