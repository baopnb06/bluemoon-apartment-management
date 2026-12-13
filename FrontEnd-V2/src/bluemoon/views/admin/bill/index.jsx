import { Box, Tab, TabList, TabPanel, TabPanels, Tabs } from '@/bluemoon/ui';
import { useState } from 'react';
import { useSearchParams } from '@/bluemoon/navigation';
import BillTable from '@/bluemoon/views/admin/bill/BillTable';
import AdminInvoices from '@/bluemoon/views/admin/invoices/index';
import AdminFeePayments from '@/bluemoon/views/admin/bill/AdminFeePayments';

export default function Settings() {
  const [params] = useSearchParams();
  const tab = params.get('tab');
  const create = params.get('action') === 'create';
  const [activeTab, setActiveTab] = useState(() => tab === 'payments' ? 2 : tab === 'invoices' ? 1 : 0);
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
          <TabPanel px={0}><BillTable initialCreate={create && !tab} active={activeTab === 0} onViewInvoice={(id) => { setInvoiceToOpen(id); setActiveTab(1); }}
            onPayBill={(bill) => { setBillToPay(bill); setActiveTab(2); }} /></TabPanel>
          <TabPanel px={0}><AdminInvoices embedded initialCreate={create && tab === 'invoices'} active={activeTab === 1} focusInvoiceId={invoiceToOpen} onFocused={() => setInvoiceToOpen(null)} /></TabPanel>
          <TabPanel px={0}><AdminFeePayments active={activeTab === 2} initialBill={billToPay} onInitialized={() => setBillToPay(null)} /></TabPanel>
        </TabPanels>
      </Tabs>
    </Box>
  );
}
