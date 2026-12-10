import {
  Flex,
  Box,
  Table,
  Tbody,
  Td,
  Text,
  Th,
  Thead,
  Icon,
  Tr,
  Input,
  useColorModeValue,
  Button,
  useDisclosure,
  Checkbox,
  Modal,
  ModalOverlay,
  ModalContent,
  ModalHeader,
  ModalFooter,
  ModalBody,
  ModalCloseButton,
  Spinner,
} from '@chakra-ui/react';
import * as React from 'react';
import { 
  FiPlus, 
  FiFilter, 
  FiCheckSquare, 
  FiXSquare, 
  FiUserCheck, 
  FiTrash2, 
  FiBell, 
  FiDownload 
} from 'react-icons/fi';
import { useToast } from '@chakra-ui/react';
import {
  createColumnHelper,
  flexRender,
  getCoreRowModel,
  getSortedRowModel,
  useReactTable,
} from '@tanstack/react-table';
import axios from 'axios';
// Custom components
import Card from 'components/card/Card';
import Menu from 'components/menu/TableMenu';
import { IconButton } from '@chakra-ui/react';
import { MdCancel, MdCheckCircle } from 'react-icons/md';
import UserModal from './UserModal';
import UserFilterModal from './FilterModal';
import NotificationModal from './NotifModal';
import columnsIcon from './IconButton';
import { EnumBadge } from 'utils/formatters';

const columnHelper = createColumnHelper();
const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;

const activateAccount = async (globalId, toast) => {
  try {
      const token = localStorage.getItem('token');
      if (!token) {
          console.log('Authentication failed: No token found!');
          return false;
      }

      const response = await axios.post(
          `${API_BASE_URL}/api/admin/users/activate/${globalId}`,
          {},
          {
              headers: {
                  Authorization: `Bearer ${token}`,
                  'Content-Type': 'application/json',
              },
          },
      );

      if (response.status === 200) {
          toast({
              title: 'Account activated!',
              description: `Account with ID: ${globalId} has been successfully activated.`,
              status: 'success',
              duration: 2000,
              isClosable: true,
          });
          return true;
      }
      return false;
  } catch (error) {
      console.error('Error activating account.');
      toast({
          title: 'Activation failed!',
          description: 'An error occurred while activating the account.',
          status: 'error',
          duration: 2000,
          isClosable: true,
      });
      return false;
  }
};

const deactivateAccount = async (globalId, toast) => {
  try {
      const token = localStorage.getItem('token');
      if (!token) {
          console.log('Authentication failed: No token found!');
          return false;
      }

      const response = await axios.post(
          `${API_BASE_URL}/api/admin/users/deactivate/${globalId}`,
          {},
          {
              headers: {
                  Authorization: `Bearer ${token}`,
                  'Content-Type': 'application/json',
              },
          },
      );

      if (response.status === 200) {
          toast({
              title: 'Account deactivated!',
              description: `Account with ID: ${globalId} has been successfully deactivated.`,
              status: 'success',
              duration: 2000,
              isClosable: true,
          });
          return true;
      }
      return false;
  } catch (error) {
      console.error('Error deactivating account.');
      toast({
          title: 'Deactivation failed!',
          description: 'An error occurred while deactivating the account.',
          status: 'error',
          duration: 2000,
          isClosable: true,
      });
      return false;
  }
};

const batchActivateAccounts = async (ids, toast, refreshData, tableData) => {
  try {
      const token = localStorage.getItem('token');
      if (!token) {
          console.log('Authentication failed: No token found!');
          return false;
      }

      const filteredIds = ids.filter(id => {
          const user = tableData.find(user => user.id === id);
          return user?.canEdit;
      });

      if (filteredIds.length === 0) {
          toast({
              title: 'No valid users selected!',
              description: 'You cannot activate the selected accounts.',
              status: 'warning',
              duration: 2000,
              isClosable: true,
          });
          return false;
      }

      const response = await axios.post(
          `${API_BASE_URL}/api/admin/users/batch/activate`,
          { ids: filteredIds },
          {
              headers: {
                  Authorization: `Bearer ${token}`,
                  'Content-Type': 'application/json',
              },
          },
      );

      if (response.status === 200) {
          toast({
              title: 'Accounts activated!',
              description: `${filteredIds.length} accounts have been successfully activated.`,
              status: 'success',
              duration: 2000,
              isClosable: true,
          });
          refreshData();
          return true;
      }
  } catch (error) {
      console.error('Error batch activating accounts.');
      toast({
          title: 'Batch activation failed!',
          description: 'An error occurred while activating the accounts.',
          status: 'error',
          duration: 2000,
          isClosable: true,
      });
      return false;
  }
};

const batchDeactivateAccounts = async (ids, toast, refreshData, tableData) => {
  try {
      const token = localStorage.getItem('token');
      if (!token) {
          console.log('Authentication failed: No token found!');
          return false;
      }

      const filteredIds = ids.filter(id => {
          const user = tableData.find(user => user.id === id);
          return user?.canEdit;
      });

      if (filteredIds.length === 0) {
          toast({
              title: 'No valid users selected!',
              description: 'You cannot deactivate the selected accounts.',
              status: 'warning',
              duration: 2000,
              isClosable: true,
          });
          return false;
      }

      const response = await axios.post(
          `${API_BASE_URL}/api/admin/users/batch/deactivate`,
          { ids: filteredIds },
          {
              headers: {
                  Authorization: `Bearer ${token}`,
                  'Content-Type': 'application/json',
              },
          },
      );

      if (response.status === 200) {
          toast({
              title: 'Accounts deactivated!',
              description: `${filteredIds.length} accounts have been successfully deactivated.`,
              status: 'success',
              duration: 2000,
              isClosable: true,
          });
          refreshData();
          return true;
      }
  } catch (error) {
      console.error('Error batch deactivating accounts.');
      toast({
          title: 'Batch deactivation failed!',
          description: 'An error occurred while deactivating the accounts.',
          status: 'error',
          duration: 2000,
          isClosable: true,
      });
      return false;
  }
};

const batchNotifyAccounts = async (ids, message, toast) => {
  try {
      const token = localStorage.getItem('token');
      if (!token) {
          console.log('Authentication failed: No token found!');
          return false;
      }

      const response = await axios.post(
          `${API_BASE_URL}/api/admin/users/batch/notify`,
          { ids, message },
          {
              headers: {
                  Authorization: `Bearer ${token}`,
                  'Content-Type': 'application/json',
              },
          },
      );

      if (response.status === 200) {
          toast({
              title: 'Notifications sent!',
              description: `${ids.length} users have been successfully notified.`,
              status: 'success',
              duration: 2000,
              isClosable: true,
          });
          return true;
      }
  } catch (error) {
      console.error('Error sending batch notifications.');
      toast({
          title: 'Batch notification failed!',
          description: 'An error occurred while sending notifications.',
          status: 'error',
          duration: 2000,
          isClosable: true,
      });
      return false;
  }
};

const exportToExcel = async (toast) => {
  try {
      const token = localStorage.getItem('token');
      if (!token) {
          console.log('Authentication failed: No token found!');
          return;
      }

      const response = await axios.get(`${API_BASE_URL}/api/export/users`, {
          headers: {
              Authorization: `Bearer ${token}`,
          },
          responseType: 'blob',
      });

      const url = window.URL.createObjectURL(new Blob([response.data]));
      const link = document.createElement('a');
      link.href = url;
      link.setAttribute('download', 'users.xlsx');
      document.body.appendChild(link);
      link.click();
      document.body.removeChild(link);

      toast({
          title: 'Export successful!',
          description: 'Users have been exported to Excel.',
          status: 'success',
          duration: 2000,
          isClosable: true,
      });
  } catch (error) {
      console.error('Error exporting to Excel.');
      toast({
          title: 'Export failed!',
          description: 'An error occurred while exporting to Excel.',
          status: 'error',
          duration: 2000,
          isClosable: true,
      });
  }
};

const toggleStatus = (id, accessor, setOriginalData, setData, tableData, toast) => {
  const user = tableData.find(user => user.id === id);
  if (user && !user.canEdit) {
      toast({
          title: 'Action blocked!',
          description: 'You cannot modify this account.',
          status: 'warning',
          duration: 2000,
          isClosable: true,
      });
      return;
  }

  setOriginalData((prevData) =>
      prevData.map((item) =>
          item.id === id ? { ...item, [accessor]: !item[accessor] } : item,
      ),
  );

  setData((prevData) =>
      prevData.map((item) =>
          item.id === id ? { ...item, [accessor]: !item[accessor] } : item,
      ),
  );
};

const generateColumns = (
  columnsConfig,
  textColor,
  setData,
  setOriginalData,
  toggleStatus,
  toast,
  handleEdit,
  handleView,
  formData,
  selectedRows,
  setSelectedRows,
  tableData,
) => {
  return [
      columnHelper.display({
          id: 'select',
          header: () => (
              <Text fontSize={{ sm: '10px', lg: '12px' }} color="gray.400">
                  Select
              </Text>
          ),
          cell: ({ row }) => {
              const isAdmin = !row.original.canEdit;
              // Defensive check to ensure selectedRows is an array
              const safeSelectedRows = Array.isArray(selectedRows) ? selectedRows : [];
              return (
                  <Checkbox
                      isChecked={safeSelectedRows.includes(row.original.id)}
                      onChange={() => {
                          if (isAdmin) {
                              toast({
                                  title: 'Selection blocked!',
                                  description: 'You cannot modify this account.',
                                  status: 'warning',
                                  duration: 2000,
                                  isClosable: true,
                              });
                              return;
                          }
                          setSelectedRows((prev) => {
                              // Ensure prev is an array
                              const safePrev = Array.isArray(prev) ? prev : [];
                              return safePrev.includes(row.original.id)
                                  ? safePrev.filter((id) => id !== row.original.id)
                                  : [...safePrev, row.original.id];
                          });
                      }}
                      isDisabled={isAdmin}
                  />
              );
          },
      }),
      ...columnsConfig.map(({ Header, accessor }) =>
          columnHelper.accessor(accessor, {
              id: accessor,
              header: () => (
                  <Text fontSize={{ sm: '10px', lg: '12px' }} color="gray.400">
                      {Header}
                  </Text>
              ),
              cell: (info) => {
                  const row = info.row.original;
                  const cellValue = info.getValue();
                  const isAdmin = !row.canEdit;

                  if (typeof cellValue === 'boolean') {
                      return (
                          <Flex
                              align="center"
                              cursor={isAdmin ? 'not-allowed' : 'pointer'}
                              onClick={async () => {
                                  if (isAdmin) {
                                      toast({
                                          title: 'Action blocked!',
                                          description: 'You cannot modify this account.',
                                          status: 'warning',
                                          duration: 2000,
                                          isClosable: true,
                                      });
                                      return;
                                  }
                                  const succeeded = cellValue
                                      ? await deactivateAccount(row.id, toast)
                                      : await activateAccount(row.id, toast);
                                  if (succeeded) {
                                      toggleStatus(row.id, accessor, setOriginalData, setData, tableData, toast);
                                  }
                              }}
                          >
                              <IconButton
                                  aria-label={cellValue ? 'Activated' : 'Unactivated'}
                                  icon={
                                      <Icon
                                          w="24px"
                                          h="24px"
                                          me="5px"
                                          color={cellValue ? 'green.500' : 'red.500'}
                                          as={cellValue ? MdCheckCircle : MdCancel}
                                      />
                                  }
                                  size="sm"
                                  variant="ghost"
                                  mr="8px"
                                  isDisabled={isAdmin}
                              />
                              <Text color={textColor} fontSize="sm" fontWeight="700">
                                  {cellValue ? 'Đang hoạt động' : 'Ngừng hoạt động'}
                              </Text>
                          </Flex>
                      );
                  }

                  if (accessor === 'role' || accessor === 'status') return <EnumBadge value={cellValue} />;

                  return (
                      <Text color={textColor} fontSize="sm" fontWeight="700">
                          {cellValue}
                      </Text>
                  );
              },
          }),
      ),
      ...columnsIcon({ handleEdit, handleView }),
  ];
};

export default function ColumnTable({ tableData, columnsConfig, refreshData }) {
  const [sorting, setSorting] = React.useState([]);
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const borderColor = useColorModeValue('gray.200', 'whiteAlpha.100');
  const toast = useToast();
  const [data, setData] = React.useState([]);
  const [originalData, setOriginalData] = React.useState([]);
  const [error, setError] = React.useState([]);
  const [currentPage, setCurrentPage] = React.useState(1);
  const [isVisible, setIsVisible] = React.useState(true);
  const [isLoading, setIsLoading] = React.useState(true);
  const rowsPerPage = 5;
  const [idEdit, setIdEdit] = React.useState(0);
  const [mode, setMode] = React.useState('');
  const { isOpen, onOpen, onClose } = useDisclosure();
  const { isOpen: isFilterOpen, onOpen: onFilterOpen, onClose: onFilterClose } = useDisclosure();
  const [newUser, setNewUser] = React.useState({
      name: '',
      password: '',
      role: '',
      fullName: '',
      age: '',
      phone: '',
      email: '',
      status: '',
      apartmentNumbers: '',
  });
  const [selectedRows, setSelectedRows] = React.useState([]);
  const [isAllSelected, setIsAllSelected] = React.useState(false);
  const {
      isOpen: isActivateModalOpen,
      onOpen: onActivateModalOpen,
      onClose: onActivateModalClose,
  } = useDisclosure();
  const {
      isOpen: isDeactivateModalOpen,
      onOpen: onDeactivateModalOpen,
      onClose: onDeactivateModalClose,
  } = useDisclosure();
  const {
      isOpen: isNotifyModalOpen,
      onOpen: onNotifyModalOpen,
      onClose: onNotifyModalClose,
  } = useDisclosure();
  const {
      isOpen: isNotificationModalOpen,
      onOpen: onNotificationModalOpen,
      onClose: onNotificationModalClose,
  } = useDisclosure();
  const [searchTerm, setSearchTerm] = React.useState('');

  // Debounce search term to prevent excessive filtering
  const debounce = (func, wait) => {
      let timeout;
      return (...args) => {
          clearTimeout(timeout);
          timeout = setTimeout(() => func(...args), wait);
      };
  };

  React.useEffect(() => {
      setIsLoading(true);
      setOriginalData(tableData);
      setData(tableData);
      setIsLoading(false);
  }, [tableData]);

  const handleFilterSuccess = (newData) => {
      const ids = new Set(newData.map(row => row.userId));
      const accounts = tableData.filter(account => ids.has(account.id));
      setOriginalData(accounts);
      setData(accounts);
      setCurrentPage(1);
      setIsLoading(false);
  };

  const submitUserData = async (
      url,
      method,
      formData,
      expectedResponse,
      successTitle,
  ) => {
      setError([]);

      const token = localStorage.getItem('token');

      try {
          const response = await fetch(url, {
              method,
              headers: {
                  'Content-Type': 'application/json',
                  Authorization: `Bearer ${token}`,
              },
              body: JSON.stringify(formData),
          });

          const rawData = await response.text();

          if (response.status === 200) {
              toast({
                  title: successTitle,
                  status: 'success',
                  duration: 2000,
                  isClosable: true,
              });
              refreshData();
              onClose();
              return true;
          }

          let data;
          try {
              data = JSON.parse(rawData);
          } catch (jsonError) {
              data = { message: rawData };
          }

          if (!response.ok) {
              const errorMessages =
                  data && typeof data === 'object'
                      ? Object.values(data)
                      : ['Operation failed'];
              setError(errorMessages);
              return false;
          }
          return false;
      } catch (err) {
          console.error('Fetch Error:', err);
          let errorMessage = 'Error in server, please try later.';
          if (
              err.message.includes('Failed to fetch') ||
              err.message.includes('NetworkError')
          ) {
              errorMessage = 'Error in server, please try later.';
          } else {
              errorMessage = err.message;
          }

          if (errorMessage.includes(' | ')) {
              setError(errorMessage.split(' | '));
          } else {
              setError([errorMessage]);
          }
          return false;
      }
  };

  const handleSubmit = async (formData) => {
      const formattedData = {
          ...formData,
          ...(mode === 'edit' && !newUser.canManageAdmins ? { role: undefined } : {}),
          apartmentNumbers: formData.apartmentNumbers
              ? formData.apartmentNumbers
                  .split(',')
                  .map((num) => num.trim())
                  .filter((num) => num)
              : null,
      };
      if (mode === 'create') {
          return await submitUserData(
              `${API_BASE_URL}/api/admin/users/add`,
              'POST',
              formattedData,
              'User created successfully',
              'Creation Successful!',
          );
      } else if (mode === 'edit') {
          return await submitUserData(
              `${API_BASE_URL}/api/admin/users/edit/${idEdit}`,
              'POST',
              formattedData,
              'User updated successfully',
              'Updating Successful!',
          );
      }
      return false;
  };

  const handleView = async (id) => {
      try {
          const token = localStorage.getItem('token');
          const response = await fetch(
              `${API_BASE_URL}/api/admin/users/resident-info/${id}`,
              {
                  method: 'GET',
                  headers: {
                      Authorization: `Bearer ${token}`,
                      'Content-Type': 'application/json',
                  },
              },
          );
          if (!response.ok) throw new Error('Could not load account');
          const data = await response.json();
          setNewUser({ ...data, status: data.status });
          setMode('view');
          onOpen();
      } catch (error) {
          console.error('Error viewing user:', error);
          toast({
              title: 'Failed!',
              description: 'An error occurred while viewing the user.',
              status: 'error',
              duration: 2000,
              isClosable: true,
          });
      }
  };

  const handleEdit = async (id) => {
      try {
          const token = localStorage.getItem('token');
          const response = await fetch(
              `${API_BASE_URL}/api/admin/users/edit/${id}`,
              {
                  method: 'GET',
                  headers: {
                      Authorization: `Bearer ${token}`,
                      'Content-Type': 'application/json',
                  },
              },
          );
          if (!response.ok) throw new Error('Could not load account');
          const rawData = await response.json();
          const data = rawData.resident;
          if (!data.canEdit) {
              toast({
                  title: 'Action blocked!',
                  description: 'Cannot edit admin account.',
                  status: 'warning',
                  duration: 2000,
                  isClosable: true,
              });
              return;
          }
          setNewUser({ ...data, status: data.status });
          setMode('edit');
          setIdEdit(id);
          onOpen();
      } catch (error) {
          console.error('Error editing user:', error);
          toast({
              title: 'Failed!',
              description: 'An error occurred while editing the user.',
              status: 'error',
              duration: 2000,
              isClosable: true,
          });
      }
  };

  // Debounced search handler
  const debouncedSetSearch = React.useCallback(
      debounce((value) => {
          setSearchTerm(value);
          setCurrentPage(1);
      }, 300),
      [],
  );

  React.useEffect(() => {
      setIsLoading(true);
      if (Array.isArray(tableData)) {
          setOriginalData(tableData);
          setData(tableData);
          setIsLoading(false);
      } else {
          console.warn('tableData is not an array, skipping update');
          setIsLoading(false);
      }
  }, [tableData]);

  const toggleStatusHandler = (id, accessor) =>
      toggleStatus(id, accessor, setOriginalData, setData, tableData, toast);

  const handleToggleSelectAll = () => {
      if (isAllSelected) {
          setSelectedRows([]);
          setIsAllSelected(false);
      } else {
          const validRows = data.filter(row => row.canEdit).map(row => row.id);
          setSelectedRows(validRows);
          setIsAllSelected(true);
          if (data.some(row => !row.canEdit)) {
              toast({
                  title: 'Selection limited!',
                  description: 'Admin account cannot be selected.',
                  status: 'warning',
                  duration: 2000,
                  isClosable: true,
              });
          }
      }
  };

  const handleBatchActivate = async () => {
      if (selectedRows.length === 0) {
          toast({
              title: 'No users selected!',
              description: 'Please select at least one user to activate.',
              status: 'warning',
              duration: 2000,
              isClosable: true,
          });
          return;
      }
      onActivateModalOpen();
  };

  const confirmBatchActivate = async () => {
      const success = await batchActivateAccounts(selectedRows, toast, refreshData, tableData);
      if (success) {
          setSelectedRows([]);
          onActivateModalClose();
      }
  };

  const handleBatchDeactivate = async () => {
      if (selectedRows.length === 0) {
          toast({
              title: 'No users selected!',
              description: 'Please select at least one user to deactivate.',
              status: 'warning',
              duration: 2000,
              isClosable: true,
          });
          return;
      }
      onDeactivateModalOpen();
  };

  const confirmBatchDeactivate = async () => {
      const success = await batchDeactivateAccounts(selectedRows, toast, refreshData, tableData);
      if (success) {
          setSelectedRows([]);
          onDeactivateModalClose();
      }
  };

  const handleBatchNotify = async () => {
      if (selectedRows.length === 0) {
          toast({
              title: 'No users selected!',
              description: 'Please select at least one user to notify.',
              status: 'warning',
              duration: 2000,
              isClosable: true,
          });
          return;
      }
      onNotifyModalOpen();
  };

  const handleConfirmNotify = () => {
      // Save selected user IDs to localStorage
      localStorage.setItem('ids', JSON.stringify(selectedRows));
      // Close the confirmation modal and open NotificationModal
      onNotifyModalClose();
      onNotificationModalOpen();
  };

  const columns = generateColumns(
      columnsConfig,
      textColor,
      setData,
      setOriginalData,
      toggleStatusHandler,
      toast,
      handleEdit,
      handleView,
      newUser,
      selectedRows,
      setSelectedRows,
      tableData,
  );

  const filteredData = React.useMemo(() => {
      if (searchTerm.trim() === '') {
          return originalData;
      }
      return originalData.filter((item) =>
          Object.values(item).some((value) =>
              String(value).toLowerCase().includes(searchTerm.toLowerCase()),
          ),
      );
  }, [searchTerm, originalData]);

  const table = useReactTable({
      data: filteredData,
      columns,
      state: { sorting },
      onSortingChange: setSorting,
      getCoreRowModel: getCoreRowModel(),
      getSortedRowModel: getSortedRowModel(),
  });

  const totalPages = Math.ceil(table.getRowModel().rows.length / rowsPerPage);
  const paginatedRows = table
      .getRowModel()
      .rows.slice((currentPage - 1) * rowsPerPage, currentPage * rowsPerPage);

  return (
      <Card
          flexDirection="column"
          w="100%"
          px="0px"
          overflowX={{ sm: 'scroll', lg: 'hidden' }}
      >
          <Flex px="25px" mb="8px" justifyContent="space-between" align="center">
              <Text
                  color={textColor}
                  fontSize="22px"
                  fontWeight="700"
                  lineHeight="100%"
              >
                  User Account Table
              </Text>
          </Flex>

          <Flex px="25px" mb="12px" justifyContent="space-between" align="center">
              <Flex align="center" gap="8px" flexWrap="wrap">
                  <Button
                      leftIcon={<FiPlus />}
                      variant="darkBrand"
                      color="white"
                      _hover={{ bg: 'brand.800', color: 'white' }}
                      _disabled={{ bg: 'brand.900', color: 'white', opacity: 0.55, cursor: 'not-allowed' }}
                      fontSize="sm"
                      fontWeight="500"
                      borderRadius="10px"
                      px="15px"
                      py="5px"
                      onClick={() => {
                          onOpen();
                          setMode('create');
                          setNewUser({
                              name: '',
                              password: '',
                              role: '',
                              fullName: '',
                              age: '',
                              phone: '',
                              email: '',
                              status: '',
                              apartmentNumbers: '',
                          });
                      }}
                  >
                      Tạo tài khoản
                  </Button>
                  <Button
                      leftIcon={isAllSelected ? <FiXSquare /> : <FiCheckSquare />}
                      variant="darkBrand"
                      color="white"
                      _hover={{ bg: 'brand.800', color: 'white' }}
                      _disabled={{ bg: 'brand.900', color: 'white', opacity: 0.55, cursor: 'not-allowed' }}
                      fontSize="sm"
                      fontWeight="500"
                      borderRadius="10px"
                      px="15px"
                      py="5px"
                      onClick={handleToggleSelectAll}
                  >
                      {isAllSelected ? 'Bỏ chọn tất cả' : 'Chọn tất cả'}
                  </Button>
                  <Button
                      leftIcon={<FiUserCheck />}
                      variant="darkBrand"
                      color="white"
                      _hover={{ bg: 'brand.800', color: 'white' }}
                      _disabled={{ bg: 'brand.900', color: 'white', opacity: 0.55, cursor: 'not-allowed' }}
                      fontSize="sm"
                      fontWeight="500"
                      borderRadius="10px"
                      px="15px"
                      py="5px"
                        isDisabled={selectedRows.length === 0}
                      onClick={handleBatchActivate}
                  >
                      Kích hoạt
                  </Button>
                  <Button
                      leftIcon={<FiTrash2 />}
                      variant="darkBrand"
                      color="white"
                      _hover={{ bg: 'brand.800', color: 'white' }}
                      _disabled={{ bg: 'brand.900', color: 'white', opacity: 0.55, cursor: 'not-allowed' }}
                      fontSize="sm"
                      fontWeight="500"
                      borderRadius="10px"
                      px="15px"
                      py="5px"
                        isDisabled={selectedRows.length === 0}
                      onClick={handleBatchDeactivate}
                  >
                      Ngừng hoạt động
                  </Button>
              </Flex>
              <Box w={{ base: '100%', md: '300px' }}>
                  <Input
                      placeholder="Tìm theo tên đăng nhập..."
                      onChange={(e) => debouncedSetSearch(e.target.value)}
                      size="sm"
                      bg="whiteAlpha.800"
                      borderRadius="8px"
                      _placeholder={{ color: 'gray.500' }}
                  />
              </Box>
          </Flex>

          {isVisible && (
              <>
                  {isLoading || !tableData || tableData.length === 0 ? (
                      <Flex justify="center" align="center" py="20px">
                          <Spinner
                              thickness="4px"
                              speed="0.65s"
                              emptyColor="gray.200"
                              color="blue.500"
                              size="xl"
                          />
                      </Flex>
                  ) : (
                      <>
                          <Box overflowX="auto" w="100%"><Table variant="simple" color="gray.500" mb="24px" mt="12px" minW="900px">
                              <Thead>
                                  {table.getHeaderGroups().map((headerGroup) => (
                                      <Tr key={headerGroup.id}>
                                          {headerGroup.headers.map((header) => (
                                              <Th
                                                  key={header.id}
                                                  pe="10px"
                                                  borderColor={borderColor}
                                                  cursor="pointer"
                                                  onClick={header.column.getToggleSortingHandler()}
                                              >
                                                  <Flex
                                                      justifyContent="space-between"
                                                      align="center"
                                                      fontSize={{ sm: '10px', lg: '12px' }}
                                                      color="gray.400"
                                                  >
                                                      {flexRender(
                                                          header.column.columnDef.header,
                                                          header.getContext(),
                                                      )}
                                                  </Flex>
                                              </Th>
                                          ))}
                                      </Tr>
                                  ))}
                              </Thead>
                              <Tbody>
                                  {paginatedRows.map((row) => (
                                      <Tr key={row.id}>
                                          {row.getVisibleCells().map((cell) => (
                                              <Td
                                                  key={cell.id}
                                                  fontSize={{ sm: '14px' }}
                                                  minW={{ sm: '150px', md: '200px', lg: 'auto' }}
                                                  borderColor={borderColor}
                                              >
                                                  {flexRender(
                                                      cell.column.columnDef.cell,
                                                      cell.getContext(),
                                                  )}
                                              </Td>
                                          ))}
                                      </Tr>
                                  ))}
                              </Tbody>
                          </Table></Box>
                          <Flex justifyContent="center" mt={4} mb={4}>
                              <Button
                                  onClick={() => setCurrentPage((prev) => Math.max(prev - 1, 1))}
                                  isDisabled={currentPage === 1}
                                  mr={2}
                                  size="sm"
                                  variant="outline"
                              >
                                  Trước
                              </Button>
                              {[...Array(totalPages)].map((_, index) => (
                                  <Button
                                      key={index + 1}
                                      onClick={() => setCurrentPage(index + 1)}
                                      variant={currentPage === index + 1 ? 'solid' : 'outline'}
                                      mx={1}
                                      size="sm"
                                  >
                                      {index + 1}
                                  </Button>
                              ))}
                              <Button
                                  onClick={() =>
                                      setCurrentPage((prev) => Math.min(prev + 1, totalPages))
                                  }
                                  isDisabled={currentPage === totalPages}
                                  ml={2}
                                  size="sm"
                                  variant="outline"
                              >
                                  Sau
                              </Button>
                          </Flex>
                      </>
                  )}
              </>
          )}

          <UserModal
              isOpen={isOpen}
              onClose={onClose}
              userData={newUser}
              canManageAdmins={mode === 'create' ? tableData.some(account => account.canManageAdmins) : !!newUser.canManageAdmins}
              mode={mode}
              onSubmit={handleSubmit}
              error={error}
          />

          <UserFilterModal
              isOpen={isFilterOpen}
              onClose={onFilterClose}
              onFilterSuccess={handleFilterSuccess}
          />

          <Modal isOpen={isActivateModalOpen} onClose={onActivateModalClose}>
              <ModalOverlay />
              <ModalContent>
                      <ModalHeader>Xác nhận kích hoạt</ModalHeader>
                  <ModalCloseButton />
                  <ModalBody>
                      Kích hoạt {selectedRows.length} tài khoản đã chọn?
                  </ModalBody>
                  <ModalFooter>
                      <Button variant="ghost" mr={3} onClick={onActivateModalClose}>
                          Hủy
                      </Button>
                      <Button
                          bg="gray.700"
                          color="white"
                          onClick={confirmBatchActivate}
                      >
                          Kích hoạt
                      </Button>
                  </ModalFooter>
              </ModalContent>
          </Modal>

          <Modal isOpen={isDeactivateModalOpen} onClose={onDeactivateModalClose}>
              <ModalOverlay />
              <ModalContent>
                      <ModalHeader>Xác nhận ngừng hoạt động</ModalHeader>
                  <ModalCloseButton />
                  <ModalBody>
                      Ngừng hoạt động {selectedRows.length} tài khoản đã chọn?
                  </ModalBody>
                  <ModalFooter>
                      <Button variant="ghost" mr={3} onClick={onDeactivateModalClose}>
                          Hủy
                      </Button>
                      <Button
                          bg="gray.700"
                          color="white"
                          onClick={confirmBatchDeactivate}
                      >
                          Ngừng hoạt động
                      </Button>
                  </ModalFooter>
              </ModalContent>
          </Modal>

          <Modal isOpen={isNotifyModalOpen} onClose={onNotifyModalClose}>
              <ModalOverlay />
              <ModalContent>
                      <ModalHeader>Xác nhận gửi thông báo</ModalHeader>
                  <ModalCloseButton />
                  <ModalBody>
                      Gửi thông báo cho {selectedRows.length} tài khoản đã chọn?
                  </ModalBody>
                  <ModalFooter>
                      <Button variant="ghost" mr={3} onClick={onNotifyModalClose}>
                          Cancel
                      </Button>
                      <Button
                          bg="gray.700"
                          color="white"
                          onClick={handleConfirmNotify}
                      >
                          Notify
                      </Button>
                  </ModalFooter>
              </ModalContent>
          </Modal>

          <NotificationModal
              isOpen={isNotificationModalOpen}
              onClose={() => {
                  onNotificationModalClose();
                  setSelectedRows([]);
              }}
              tableData={tableData}
          />
      </Card>
  );
}
