import React from 'react';
import { FormControl, FormLabel, Select } from '@chakra-ui/react';

/** Shared household selector. The native select keeps the current selection
 * editable: opening it always exposes the other household options. */
export default function SearchableHouseholdInput({
  id,
  label,
  value = '',
  options = [],
  placeholder = 'Tất cả hộ gia đình',
  onChange,
  ...controlProps
}) {
  return (
    <FormControl {...controlProps}>
      {label && <FormLabel htmlFor={id}>{label}</FormLabel>}
      <Select id={id} value={value == null ? '' : String(value)} onChange={(event) => onChange(event.target.value)}>
        <option value="">{placeholder}</option>
        {options.map((household) => (
          <option key={household.id} value={String(household.id)}>
            {household.householdCode || `Hộ #${household.id}`}
            {household.apartmentNumber ? ` — Căn ${household.apartmentNumber}` : ''}
          </option>
        ))}
      </Select>
    </FormControl>
  );
}
