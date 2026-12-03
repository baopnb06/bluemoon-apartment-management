import { Box, Tab, TabList, TabPanel, TabPanels, Tabs } from '@chakra-ui/react';
import Lots from './Lots';
import Rentals from './Rentals';

export default function AdminParking() {
  return <Box pt={{ base: '130px', md: '80px' }}>
    <Tabs isLazy variant="soft-rounded" colorScheme="blue">
      <TabList><Tab>Vị trí đỗ xe</Tab><Tab>Hợp đồng thuê</Tab></TabList>
      <TabPanels>
        <TabPanel px={0}><Lots /></TabPanel>
        <TabPanel px={0}><Rentals /></TabPanel>
      </TabPanels>
    </Tabs>
  </Box>;
}
