import { Box, Tab, TabList, TabPanel, TabPanels, Tabs } from '@/bluemoon/ui';
import { useSearchParams } from '@/bluemoon/navigation';
import Lots from '@/bluemoon/views/admin/parking/Lots';
import Rentals from '@/bluemoon/views/admin/parking/Rentals';
import ParkingFees from '@/bluemoon/views/admin/parking/ParkingFees';

export default function AdminParking() {
  const [params] = useSearchParams();
  const linkedMonth = params.get('month');
  return <Box pt={{ base: '130px', md: '80px' }}>
    <Tabs isLazy variant="soft-rounded" colorScheme="blue" defaultIndex={params.get('tab') === 'fees' ? 2 : 0}>
      <TabList><Tab>Vị trí đỗ xe</Tab><Tab>Hợp đồng thuê</Tab><Tab>Phí gửi xe tháng</Tab></TabList>
      <TabPanels>
        <TabPanel px={0}><Lots /></TabPanel>
        <TabPanel px={0}><Rentals /></TabPanel>
        <TabPanel px={0}><ParkingFees initialMonth={linkedMonth} /></TabPanel>
      </TabPanels>
    </Tabs>
  </Box>;
}
