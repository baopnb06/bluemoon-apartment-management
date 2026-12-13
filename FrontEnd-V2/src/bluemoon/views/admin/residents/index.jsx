import { Box, Tab, TabList, TabPanel, TabPanels, Tabs } from '@/bluemoon/ui';
import { useSearchParams } from '@/bluemoon/navigation';
import Card from '@/bluemoon/components/card/Card';
import ResidentProfilesPanel from '@/bluemoon/views/admin/residents/ResidentProfilesPanel';
import ResidenceEventsPanel from '@/bluemoon/views/admin/residents/ResidenceEventsPanel';
import ResidentRequestsPanel from '@/bluemoon/views/admin/residents/ResidentRequestsPanel';
import ResidentStatisticsPanel from '@/bluemoon/views/admin/residents/ResidentStatisticsPanel';

const tabs = [
  ['Hồ sơ nhân khẩu', ResidentProfilesPanel],
  ['Biến động cư trú', ResidenceEventsPanel],
  ['Yêu cầu & phản ánh', ResidentRequestsPanel],
  ['Thống kê', ResidentStatisticsPanel],
];

export default function AdminResidents() {
  const [params] = useSearchParams();
  return (
    <Box pt={{ base: '130px', md: '80px' }}>
      <Tabs key={params.get('tab') || 'profiles'} defaultIndex={params.get('tab') === 'requests' ? 2 : 0} variant="enclosed" colorScheme="brand" isLazy>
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
