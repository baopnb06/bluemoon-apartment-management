import { Card as Surface } from '@/components/ui/card';
import { Box } from '@/bluemoon/ui';

export default function Card(props) {
  return <Box as={Surface} {...props} className={`bm-surface ${props.className || ''}`} />;
}
