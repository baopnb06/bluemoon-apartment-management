import { Box, Tab, TabList, TabPanel, TabPanels, Tabs } from '@chakra-ui/react';
import BillTable from './BillTable';
import AdminInvoices from 'views/admin/invoices';
import AdminFeePayments from './AdminFeePayments';

export default function Settings() {
  return (
    <Box pt={{ base: '130px', md: '80px', xl: '80px' }}>
      <Tabs colorScheme="brand" variant="enclosed">
        <TabList>
          <Tab>Khoản thu (Bill)</Tab>
          <Tab>Hóa đơn (Invoice)</Tab>
          <Tab>Thanh toán</Tab>
        </TabList>
        <TabPanels>
          <TabPanel px={0}><BillTable /></TabPanel>
          <TabPanel px={0}><AdminInvoices embedded /></TabPanel>
          <TabPanel px={0}><AdminFeePayments /></TabPanel>
        </TabPanels>
      </Tabs>
    </Box>
  );
}
