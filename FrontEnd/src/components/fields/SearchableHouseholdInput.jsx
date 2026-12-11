import React from 'react';
import { FormControl, FormLabel, Select, Text } from '@chakra-ui/react';

const optionId = (option) => option.id ?? option.householdId;
const optionLabel = (option) => {
  const code = option.householdCode || option.code || `Hộ #${optionId(option)}`;
  return `${code}${option.apartmentNumber ? ` — Căn ${option.apartmentNumber}` : ''}`;
};

export default function SearchableHouseholdInput({
  id,
  label,
  value = '',
  options = [],
  onChange,
  isDisabled = false,
  isRequired = false,
  helperText,
  placeholder = 'Tất cả hộ gia đình',
}) {
  return (
    <FormControl isDisabled={isDisabled} isRequired={isRequired}>
      {label && <FormLabel htmlFor={id}>{label}</FormLabel>}
      <Select id={id} value={value == null ? '' : String(value)} placeholder={placeholder}
        onChange={(event) => onChange(event.target.value)}>
        {options.map((option) => (
          <option key={optionId(option)} value={String(optionId(option))}>
            {optionLabel(option)}
          </option>
        ))}
      </Select>
      {helperText && <Text fontSize="sm" color="gray.500" mt={1}>{helperText}</Text>}
    </FormControl>
  );
}
