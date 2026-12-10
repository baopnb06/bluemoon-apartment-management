import { FormControl, FormLabel, Input, Text } from '@chakra-ui/react';
import { useState } from 'react';

const optionId = (option) => option.id ?? option.householdId;
const optionLabel = (option) => {
  const code = option.householdCode || option.code || `Hộ #${optionId(option)}`;
  return `${code}${option.apartmentNumber ? ` — Căn ${option.apartmentNumber}` : ''}`;
};

export default function SearchableHouseholdInput({ id, label, value, options = [], onChange, isDisabled = false, isRequired = false, helperText, placeholder = 'Tìm theo mã hộ hoặc căn hộ' }) {
  const [query, setQuery] = useState('');
  const listId = `${id}-options`;
  const selected = options.find((option) => String(optionId(option)) === String(value));

  return (
    <FormControl isDisabled={isDisabled} isRequired={isRequired}>
      {label && <FormLabel htmlFor={id}>{label}</FormLabel>}
      <Input id={id} list={listId} value={selected ? optionLabel(selected) : query} placeholder={placeholder} autoComplete="off"
        onChange={(event) => {
          const next = event.target.value;
          const match = options.find((option) => optionLabel(option).toLowerCase() === next.trim().toLowerCase());
          setQuery(match ? '' : next);
          onChange(match ? String(optionId(match)) : '');
        }} />
      <datalist id={listId}>{options.map((option) => <option key={optionId(option)} value={optionLabel(option)} />)}</datalist>
      {helperText && <Text fontSize="sm" color="gray.500" mt={1}>{helperText}</Text>}
    </FormControl>
  );
}
