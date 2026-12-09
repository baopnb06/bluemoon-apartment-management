import { Box, Tab, TabList, TabPanel, TabPanels, Tabs } from '@chakra-ui/react';
import Card from 'components/card/Card';
import ResidentProfilesPanel from './ResidentProfilesPanel';
import ResidenceEventsPanel from './ResidenceEventsPanel';
import ResidentRequestsPanel from './ResidentRequestsPanel';
import ResidentStatisticsPanel from './ResidentStatisticsPanel';

const tabs = [
  ['Hồ sơ nhân khẩu', ResidentProfilesPanel],
  ['Biến động cư trú', ResidenceEventsPanel],
  ['Yêu cầu & phản ánh', ResidentRequestsPanel],
  ['Thống kê', ResidentStatisticsPanel],
];

export default function AdminResidents() {
  return (
    <Box pt={{ base: '130px', md: '80px' }}>
      <Tabs variant="enclosed" colorScheme="brand" isLazy>
        <TabList flexWrap="wrap">
          {tabs.map(([label]) => <Tab key={label}>{label}</Tab>)}
        </TabList>
        <TabPanels>
          {tabs.map(([label, Panel]) => (
            <TabPanel key={label} px={0}>
              <Card p={{ base: 4, md: 6 }}><Panel /></Card>
            </TabPanel>
          ))}
        </TabPanels>
      </Tabs>
    </Box>
  );
}
