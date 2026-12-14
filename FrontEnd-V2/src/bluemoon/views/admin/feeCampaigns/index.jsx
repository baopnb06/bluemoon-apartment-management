import React, { useCallback, useEffect, useRef, useState } from 'react';
import {
  Alert,
  AlertDescription,
  AlertIcon,
  AlertTitle,
  Badge,
  Box,
  Button,
  Flex,
  HStack,
  Input,
  Select,
  Spinner,
  Tab,
  TabList,
  TabPanel,
  TabPanels,
  Table,
  TableContainer,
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
import { Link } from '@/bluemoon/navigation';
import {
  extractApiError,
  listFeeCampaigns,
  listFeeTypes,
  transitionFeeCampaignStatus,
} from '@/bluemoon/views/admin/feeCampaigns/feeCampaignApi';
import FeeTypeModal from '@/bluemoon/views/admin/feeCampaigns/FeeTypeModal';
import FeeCampaignModal from '@/bluemoon/views/admin/feeCampaigns/FeeCampaignModal';
import CreateCampaignDialog from '@/bluemoon/views/admin/feeCampaigns/CreateCampaignDialog';
import CampaignDetailModal from '@/bluemoon/views/admin/feeCampaigns/CampaignDetailModal';
import CampaignPreviewModal from '@/bluemoon/views/admin/feeCampaigns/CampaignPreviewModal';
import { EnumBadge, formatDay, formatPeriod, formatVnd } from '@/bluemoon/utils/formatters';

const statusLabels = { DRAFT: 'Bản nháp', OPEN: 'Đang mở', CLOSED: 'Đã đóng', CANCELLED: 'Đã hủy' };

const STATUS_COLOR = {
  DRAFT: 'gray',
  OPEN: 'green',
  CLOSED: 'blue',
  CANCELLED: 'red',
};

export default function FeeCampaignManagement() {
  const toast = useToast();
  const cardBg = useColorModeValue('white', 'navy.800');

  const [feeTypes, setFeeTypes] = useState([]);
  const feeTypeNames = new Map(feeTypes.map((feeType) => [feeType.code, feeType.name]));
  const [loadingTypes, setLoadingTypes] = useState(false);

  const [campaigns, setCampaigns] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loadingCampaigns, setLoadingCampaigns] = useState(false);

  const [internal, setInternal] = useState(false);
  const [createMode, setCreateMode] = useState(null);
  const [changingStatus, setChangingStatus] = useState(false);
  const statusInFlight = useRef(false);
  const listingRequest = useRef(0);

  const [filterMonth, setFilterMonth] = useState('');
  const [filterTypeCode, setFilterTypeCode] = useState('');
  const [filterObligation, setFilterObligation] = useState('');
  const [filterStatus, setFilterStatus] = useState('');
  const [filterKeyword, setFilterKeyword] = useState('');

  const [editingFeeType, setEditingFeeType] = useState(null);
  const [editingCampaign, setEditingCampaign] = useState(null);
  const [detailCampaignId, setDetailCampaignId] = useState(null);
  const [previewCampaign, setPreviewCampaign] = useState(null);

  const feeTypeModal = useDisclosure();
  const campaignModal = useDisclosure();
  const detailModal = useDisclosure();

  const loadFeeTypes = useCallback(async () => {
    setLoadingTypes(true);
    try {
      const data = await listFeeTypes();
      setFeeTypes(Array.isArray(data) ? data : []);
    } catch (error) {
      toast({
        title: 'Không thể tải danh sách loại phí',
        description: extractApiError(error),
        status: 'error',
        duration: 3500,
        isClosable: true,
      });
    } finally {
      setLoadingTypes(false);
    }
  }, [toast]);

  const loadCampaigns = useCallback(async (targetPage = 0) => {
    const request = ++listingRequest.current;
    setLoadingCampaigns(true);
    try {
      const params = { page: targetPage, size: 15, internal };
      if (filterMonth) params.billingMonth = filterMonth;
      if (filterTypeCode) params.feeTypeCode = filterTypeCode;
      if (filterObligation) params.obligation = filterObligation;
      if (filterStatus) params.status = filterStatus;
      if (filterKeyword.trim()) params.q = filterKeyword.trim();

      const data = await listFeeCampaigns(params);
      if (request !== listingRequest.current) return;
      setCampaigns(data?.items || []);
      setPage(data?.page || 0);
      setTotalPages(data?.totalPages || 0);
    } catch (error) {
      if (request !== listingRequest.current) return;
      setCampaigns([]);
      setTotalPages(0);
      toast({
        title: 'Không thể tải danh sách đợt thu',
        description: extractApiError(error),
        status: 'error',
        duration: 3500,
        isClosable: true,
      });
    } finally {
      if (request === listingRequest.current) setLoadingCampaigns(false);
    }
  }, [filterKeyword, filterMonth, filterObligation, filterStatus, filterTypeCode, internal, toast]);

  useEffect(() => {
    loadFeeTypes();
  }, [loadFeeTypes]);

  useEffect(() => {
    loadCampaigns(0);
  }, [loadCampaigns]);

  const handleTransitionStatus = async (campaign, nextStatus) => {
    if (statusInFlight.current) return;
    statusInFlight.current = true;
    setChangingStatus(true);
    try {
      await transitionFeeCampaignStatus(campaign.id, nextStatus);
      toast({
        title: `Đã chuyển đợt ${campaign.campaignCode} sang ${statusLabels[nextStatus].toLowerCase()}.`,
        status: 'success',
        duration: 2500,
        isClosable: true,
      });
      loadCampaigns(page);
    } catch (error) {
      toast({
        title: 'Không thể đổi trạng thái',
        description: extractApiError(error),
        status: 'error',
        duration: 4000,
        isClosable: true,
      });
    } finally {
      statusInFlight.current = false;
      setChangingStatus(false);
    }
  };

  const obligationFeeTypes = filterObligation
    ? feeTypes.filter((feeType) => feeType.obligation === filterObligation)
    : feeTypes;

  const changeObligationFilter = (event) => {
    const nextObligation = event.target.value;
    setFilterObligation(nextObligation);
    if (filterTypeCode) {
      const selectedType = feeTypes.find((feeType) => feeType.code === filterTypeCode);
      if (selectedType && nextObligation && selectedType.obligation !== nextObligation) {
        setFilterTypeCode('');
      }
    }
  };

  return (
    <Box pt={{ base: '130px', md: '80px', xl: '80px' }}>
      <Alert status="info" borderRadius="lg" mb={4}>
        <AlertIcon />
        <Box>
          <AlertTitle>Quản lý đợt phí và đóng góp tự nguyện</AlertTitle>
          <AlertDescription fontSize="sm">
            Đợt tự nguyện ghi nhận số tiền đã đóng góp. Nghĩa vụ bắt buộc của hộ được theo dõi riêng.
          </AlertDescription>
        </Box>
      </Alert>

      <Card bg={cardBg} p={5}>
        <Tabs colorScheme="brand" variant="enclosed">
          <TabList>
            <Tab fontWeight="600">Đợt thu phí</Tab>
            <Tab fontWeight="600">Loại phí</Tab>
          </TabList>

          <TabPanels>
            <TabPanel px={0} pt={4}>
              <Flex justify="space-between" align="center" wrap="wrap" gap={3} mb={4}>
                <HStack spacing={3} wrap="wrap">
                  <Select w="215px" aria-label="Nhóm đợt thu" value={internal ? 'internal' : 'manual'}
                    onChange={(event) => { setInternal(event.target.value === 'internal'); setFilterTypeCode(''); setFilterObligation(''); }}>
                    <option value="manual">Đợt thu thông thường</option>
                    <option value="internal">Lịch sử khoản thu riêng</option>
                  </Select>
                  <Input
                    type="month"
                    w="170px"
                    value={filterMonth}
                    onChange={(e) => setFilterMonth(e.target.value)}
                  />
                  <Select
                    w="190px"
                    placeholder="Tất cả loại phí"
                    value={filterTypeCode}
                    onChange={(e) => setFilterTypeCode(e.target.value)}
                  >
                    {obligationFeeTypes.map((ft) => (
                      <option key={ft.code} value={ft.code}>
                        {ft.name}
                      </option>
                    ))}
                  </Select>
                  <Select
                    w="170px"
                    placeholder="Tất cả nghĩa vụ"
                    value={filterObligation}
                    onChange={changeObligationFilter}
                  >
                    <option value="MANDATORY">Bắt buộc</option>
                    <option value="VOLUNTARY">Tự nguyện</option>
                  </Select>
                  <Select
                    w="160px"
                    placeholder="Tất cả trạng thái"
                    value={filterStatus}
                    onChange={(e) => setFilterStatus(e.target.value)}
                  >
                    <option value="DRAFT">Bản nháp</option>
                    <option value="OPEN">Đang mở</option>
                    <option value="CLOSED">Đã đóng</option>
                    <option value="CANCELLED">Đã hủy</option>
                  </Select>
                  <Input
                    w="220px"
                    placeholder="Tìm mã hoặc tên đợt..."
                    value={filterKeyword}
                    onChange={(e) => setFilterKeyword(e.target.value)}
                  />
                </HStack>

                {!internal && <HStack wrap="wrap">
                  <Button colorScheme="brand" onClick={() => setCreateMode('single')}>+ Tạo đợt thu</Button>
                  <Button variant="outline" onClick={() => setCreateMode('batch')}>Tạo đợt thu hàng loạt</Button>
                </HStack>}
              </Flex>

              {loadingCampaigns ? (
                <Box py={10} textAlign="center">
                  <Spinner />
                </Box>
              ) : campaigns.length === 0 ? (
                <Text color="gray.500" py={6} textAlign="center">
                  Chưa có đợt thu nào phù hợp bộ lọc.
                </Text>
              ) : (
                <TableContainer overflowX="auto" w="100%">
                  <Table size="sm" variant="simple" minW="1100px">
                    <Thead>
                      <Tr>
                        <Th>Mã đợt</Th>
                        <Th>Tên đợt thu</Th>
                        <Th>Loại phí</Th>
                        <Th>Kỳ</Th>
                        <Th>Hạn thu</Th>
                        <Th isNumeric>Đơn giá</Th>
                        <Th isNumeric>Tham gia / đã phát hành</Th>
                        <Th>Trạng thái</Th>
                        <Th>Thao tác</Th>
                      </Tr>
                    </Thead>
                    <Tbody>
                      {campaigns.map((campaign) => (
                        <Tr key={campaign.id}>
                          <Td fontWeight="600" whiteSpace="nowrap">{campaign.campaignCode}</Td>
                          <Td>{campaign.name}</Td>
                          <Td><EnumBadge value={campaign.feeTypeCode} label={feeTypeNames.get(campaign.feeTypeCode)} /></Td>
                          <Td whiteSpace="nowrap">{formatPeriod(campaign.billingMonth)}</Td>
                          <Td whiteSpace="nowrap">{formatDay(campaign.dueDate)}</Td>
                          <Td isNumeric whiteSpace="nowrap">{formatVnd(campaign.unitPrice)}</Td>
                          <Td isNumeric whiteSpace="nowrap">
                            {campaign.obligation === 'VOLUNTARY'
                              ? 'Xem số hộ đã góp trong chi tiết'
                              : `${campaign.billCount} khoản thu (${formatVnd(campaign.totalAmountDue)})`}
                          </Td>
                          <Td>
                            <Badge colorScheme={STATUS_COLOR[campaign.status] || 'gray'}>
                              {campaign.status === 'OPEN' ? 'Đang mở' : campaign.status === 'CLOSED' ? 'Đã đóng' : campaign.status === 'DRAFT' ? 'Bản nháp' : 'Đã hủy'}
                            </Badge>
                          </Td>
                          <Td>
                            <HStack spacing={2} minW="max-content" whiteSpace="nowrap">
                              <Button
                                size="xs"
                                variant="outline"
                                onClick={() => {
                                  setDetailCampaignId(campaign.id);
                                  detailModal.onOpen();
                                }}
                              >
                                Chi tiết
                              </Button>
                              {!internal && (campaign.status === 'DRAFT' || campaign.status === 'OPEN') && (
                                <Button
                                  size="xs"
                                  onClick={() => {
                                    setEditingCampaign(campaign);
                                    campaignModal.onOpen();
                                  }}
                                >
                                  Sửa
                                </Button>
                              )}
                              {!internal && campaign.status === 'DRAFT' && (
                                <>
                                  <Button
                                    size="xs"
                                    colorScheme="green"
                                    isDisabled={changingStatus || !feeTypes.some((type) => type.code === campaign.feeTypeCode && type.active)}
                                    onClick={() => handleTransitionStatus(campaign, 'OPEN')}
                                  >
                                    Mở đợt
                                  </Button>
                                  <Button
                                    size="xs"
                                    colorScheme="red"
                                    variant="outline"
                                    isDisabled={changingStatus}
                                    onClick={() => handleTransitionStatus(campaign, 'CANCELLED')}
                                  >
                                    Hủy
                                  </Button>
                                </>
                              )}
                              {!internal && campaign.status === 'OPEN' && (
                                <>
                                  {campaign.calculationBasis === 'VEHICLE_COUNT' && (
                                    <Button as={Link} to={`/admin/parking?tab=fees&month=${campaign.billingMonth}`} size="xs" colorScheme="brand">
                                      Tính và phát hành phí xe
                                    </Button>
                                  )}
                                  {campaign.calculationBasis === 'AREA' && (
                                    <Button size="xs" colorScheme="brand" onClick={() => setPreviewCampaign(campaign)}>
                                      Xem trước / Phát hành
                                    </Button>
                                  )}
                                  <Button
                                    size="xs"
                                    colorScheme="blue"
                                    isDisabled={changingStatus}
                                    onClick={() => handleTransitionStatus(campaign, 'CLOSED')}
                                  >
                                    Đóng đợt
                                  </Button>
                                  {campaign.billCount === 0 && (
                                    <Button
                                      size="xs"
                                      colorScheme="red"
                                      variant="outline"
                                      isDisabled={changingStatus}
                                      onClick={() => handleTransitionStatus(campaign, 'CANCELLED')}
                                    >
                                      Hủy
                                    </Button>
                                  )}
                                </>
                              )}
                            </HStack>
                          </Td>
                        </Tr>
                      ))}
                    </Tbody>
                  </Table>
                </TableContainer>
              )}

              {totalPages > 1 && (
                <Flex justify="flex-end" align="center" gap={2} mt={4}>
                  <Button size="sm" isDisabled={page === 0} onClick={() => loadCampaigns(page - 1)}>
                    Trước
                  </Button>
                  <Text fontSize="sm">
                    Trang {page + 1} / {totalPages}
                  </Text>
                  <Button size="sm" isDisabled={page + 1 >= totalPages} onClick={() => loadCampaigns(page + 1)}>
                    Sau
                  </Button>
                </Flex>
              )}
            </TabPanel>

            <TabPanel px={0} pt={4}>
              <Flex justify="flex-end" mb={4}>
                <Button
                  colorScheme="brand"
                  onClick={() => {
                    setEditingFeeType(null);
                    feeTypeModal.onOpen();
                  }}
                >
                  + Tạo loại phí
                </Button>
              </Flex>

              {loadingTypes ? (
                <Box py={10} textAlign="center">
                  <Spinner />
                </Box>
              ) : (
                <Box overflowX="auto">
                  <Table size="sm" variant="simple">
                    <Thead>
                      <Tr>
                        <Th>Mã</Th>
                        <Th>Tên loại phí</Th>
                        <Th>Nghĩa vụ</Th>
                        <Th>Cách tính</Th>
                        <Th>Trạng thái</Th>
                        <Th>Mô tả</Th>
                        <Th>Thao tác</Th>
                      </Tr>
                    </Thead>
                    <Tbody>
                      {feeTypes.map((ft) => (
                        <Tr key={ft.code}>
                          <Td fontWeight="600">{ft.code}</Td>
                          <Td>{ft.name}</Td>
                          <Td><EnumBadge value={ft.obligation} /></Td>
                          <Td>{ft.calculationBasis === 'AREA' ? 'Theo diện tích' : ft.calculationBasis === 'FIXED' ? 'Mức cố định' : ft.calculationBasis}</Td>
                          <Td>
                            <EnumBadge value={ft.active ? 'ACTIVE' : 'INACTIVE'} />
                          </Td>
                          <Td>{ft.description || '—'}</Td>
                          <Td>
                            <Button
                              size="xs"
                              onClick={() => {
                                setEditingFeeType(ft);
                                feeTypeModal.onOpen();
                              }}
                            >
                              Sửa
                            </Button>
                          </Td>
                        </Tr>
                      ))}
                    </Tbody>
                  </Table>
                </Box>
              )}
            </TabPanel>
          </TabPanels>
        </Tabs>
      </Card>

      <FeeTypeModal
        isOpen={feeTypeModal.isOpen}
        onClose={feeTypeModal.onClose}
        editingFeeType={editingFeeType}
        onSaved={loadFeeTypes}
      />

      {createMode && <CreateCampaignDialog batch={createMode === 'batch'} onClose={() => setCreateMode(null)}
        onSaved={(count) => {
          setCreateMode(null);
          loadCampaigns(0);
          toast({ title: `Đã tạo và mở ${count} đợt thu.`, status: 'success', isClosable: true });
        }} />}
      <FeeCampaignModal
        isOpen={campaignModal.isOpen}
        onClose={campaignModal.onClose}
        editingCampaign={editingCampaign}
        feeTypes={feeTypes}
        onSaved={() => loadCampaigns(page)}
      />

      <CampaignDetailModal
        isOpen={detailModal.isOpen}
        onClose={detailModal.onClose}
        campaignId={detailCampaignId}
      />

      <CampaignPreviewModal
        isOpen={Boolean(previewCampaign)}
        onClose={() => setPreviewCampaign(null)}
        campaign={previewCampaign}
        onIssued={() => loadCampaigns(page)}
      />
    </Box>
  );
}
