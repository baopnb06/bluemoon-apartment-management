import { Box, Text } from '@chakra-ui/react';
import SearchableSelect, { householdOptions } from './SearchableSelect';

export default function SearchableHouseholdInput({
  id, label, value = '', options = [], onChange, isDisabled = false, isRequired = false, helperText,
  placeholder = 'Tìm theo mã hộ hoặc căn hộ',
}) {
  return <Box minW={0}>
    <SearchableSelect id={id} label={label} value={value ?? ''} options={householdOptions(options)}
      onChange={onChange} isDisabled={isDisabled} isRequired={isRequired} placeholder={placeholder} />
    {helperText && <Text fontSize="sm" color="gray.500" mt={1}>{helperText}</Text>}
  </Box>;
}
