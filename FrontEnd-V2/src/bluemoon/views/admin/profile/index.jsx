import { Box } from '@/bluemoon/ui';
import General from '@/bluemoon/views/user/profile/components/General';

export default function Overview() {
  return <Box pt={{ base: '130px', md: '80px' }} maxW="980px">
    <General />
  </Box>;
}
