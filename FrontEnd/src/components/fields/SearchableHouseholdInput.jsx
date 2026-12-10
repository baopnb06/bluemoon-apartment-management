import { FormControl, FormLabel, Input, Text } from '@chakra-ui/react';
import { useEffect, useMemo, useState } from 'react';

const optionId = (option) => option.id ?? option.householdId;
const optionLabel = (option) => {
  const code = option.householdCode || option.code || `Hộ #${optionId(option)}`;
  return `${code}${option.apartmentNumber ? ` — Căn ${option.apartmentNumber}` : ''}`;
};

export default function SearchableHouseholdInput({ id, label, value, options = [], onChange, isDisabled = false, isRequired = false, helperText, placeholder = 'Tìm theo mã hộ hoặc căn hộ' }) {
  const [query, setQuery] = useState('');
  const listId = `${id}-options`;
  const selected = useMemo(() => options.find((option) => String(optionId(option)) === String(value)), [options, value]);

  useEffect(() => { if (selected) setQuery(optionLabel(selected)); }, [selected]);

  return (
    <FormControl isDisabled={isDisabled} isRequired={isRequired}>
      {label && <FormLabel htmlFor={id}>{label}</FormLabel>}
      <Input id={id} list={listId} value={query} placeholder={placeholder} autoComplete="off"
        onChange={(event) => {
          const next = event.target.value;
          setQuery(next);
          const match = options.find((option) => optionLabel(option).toLowerCase() === next.trim().toLowerCase());
          onChange(match ? String(optionId(match)) : '');
        }} />
      <datalist id={listId}>{options.map((option) => <option key={optionId(option)} value={optionLabel(option)} />)}</datalist>
      {helperText && <Text fontSize="sm" color="gray.500" mt={1}>{helperText}</Text>}
    </FormControl>
  );
}
