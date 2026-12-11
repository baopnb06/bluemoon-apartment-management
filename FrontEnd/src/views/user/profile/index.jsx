import { Box, Grid } from '@chakra-ui/react';
import General from './components/General';
import ApartmentList from './components/ApartmentList';

export default function Overview() {
  return <Box pt={{ base: '130px', md: '80px' }}>
    <Grid templateColumns={{ base: 'minmax(0, 1fr)', xl: 'minmax(0, 1fr) minmax(0, 1fr)' }} gap={5}>
      <General />
      <ApartmentList />
    </Grid>
  </Box>;
}
