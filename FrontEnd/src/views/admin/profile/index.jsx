import { Box } from '@chakra-ui/react';
import General from 'views/user/profile/components/General';

export default function Overview() {
  return <Box pt={{ base: '130px', md: '80px' }} maxW="980px">
    <General />
  </Box>;
}
