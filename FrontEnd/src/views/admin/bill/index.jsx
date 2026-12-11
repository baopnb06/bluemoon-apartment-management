import { Box, Tab, TabList, TabPanel, TabPanels, Tabs } from '@chakra-ui/react';
import { useState } from 'react';
import BillTable from './BillTable';
import AdminInvoices from 'views/admin/invoices';
import AdminFeePayments from './AdminFeePayments';

export default function Settings() {
  const [activeTab, setActiveTab] = useState(0);
  const [invoiceToOpen, setInvoiceToOpen] = useState(null);
  const [billToPay, setBillToPay] = useState(null);
  return (
    <Box pt={{ base: '130px', md: '80px', xl: '80px' }}>
      <Tabs index={activeTab} onChange={setActiveTab} colorScheme="brand" variant="enclosed">
        <TabList>
          <Tab>Khoản thu</Tab>
          <Tab>Hóa đơn</Tab>
          <Tab>Thanh toán</Tab>
        </TabList>
        <TabPanels>
          <TabPanel px={0}><BillTable active={activeTab === 0} onViewInvoice={(id) => { setInvoiceToOpen(id); setActiveTab(1); }}
            onPayBill={(bill) => { setBillToPay(bill); setActiveTab(2); }} /></TabPanel>
          <TabPanel px={0}><AdminInvoices embedded active={activeTab === 1} focusInvoiceId={invoiceToOpen} onFocused={() => setInvoiceToOpen(null)} /></TabPanel>
          <TabPanel px={0}><AdminFeePayments active={activeTab === 2} initialBill={billToPay} onInitialized={() => setBillToPay(null)} /></TabPanel>
        </TabPanels>
      </Tabs>
    </Box>
  );
}
