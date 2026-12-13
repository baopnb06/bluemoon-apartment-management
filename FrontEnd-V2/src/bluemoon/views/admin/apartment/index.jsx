import { Box } from '@/bluemoon/ui';
import Card from '@/bluemoon/components/card/Card';
import ApartmentRoomsPanel from '@/bluemoon/views/admin/apartment/ApartmentRoomsPanel';

export default function AdminApartment() {
  return (
    <Box pt={{ base: '130px', md: '80px' }}>
      <Card p={{ base: 4, md: 6 }}>
        <ApartmentRoomsPanel />
      </Card>
    </Box>
  );
}
