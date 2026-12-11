import { Box } from '@chakra-ui/react';
import Card from 'components/card/Card';
import ApartmentRoomsPanel from './ApartmentRoomsPanel';

export default function AdminApartment() {
  return (
    <Box pt={{ base: '130px', md: '80px' }}>
      <Card p={{ base: 4, md: 6 }}>
        <ApartmentRoomsPanel />
      </Card>
    </Box>
  );
}
