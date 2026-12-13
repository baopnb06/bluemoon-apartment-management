import {
  Button, Box, CloseButton, FormControl, FormErrorMessage, FormLabel, Input, InputGroup,
  InputRightElement, Portal, Text, usePopper,
} from '@/bluemoon/ui';
import { useId, useState } from 'react';

export default function SearchableSelect({
  id: inputId, label, value, onChange, options, isRequired, isDisabled, loading, error, fieldError, onSearch,
  placeholder = 'Nhập để tìm', compact = false,
}) {
  const generatedId = useId();
  const id = inputId ?? generatedId;
  const [query, setQuery] = useState('');
  const [open, setOpen] = useState(false);
  const [index, setIndex] = useState(-1);
  const { referenceRef, getPopperProps } = usePopper({
    enabled: compact && open, placement: 'bottom-start', strategy: 'fixed', matchWidth: true,
  });
  const selected = options.find((item) => String(item.id) === String(value));
  const needle = query.trim().toLocaleLowerCase('vi-VN');
  const matches = options.filter((item) => onSearch ||
    [item.label, item.detail, item.search].some((text) => String(text ?? '').toLocaleLowerCase('vi-VN').includes(needle)));

  function select(item) {
    setQuery('');
    setOpen(false);
    setIndex(-1);
    onChange(String(item.id));
  }

  function clear() {
    setQuery('');
    onSearch?.('');
    onChange('');
  }

  const input = <Input id={id} role="combobox" autoComplete="off" aria-expanded={open} ref={compact ? referenceRef : undefined} size={compact ? 'sm' : undefined}
      aria-label={compact ? label : undefined} pr={compact && value ? 8 : undefined}
      aria-controls={open ? `${id}-list` : undefined} aria-autocomplete="list"
      aria-activedescendant={open && !loading && !error && index >= 0 && index < matches.length ? `${id}-${index}` : undefined}
      value={open ? query : selected?.label || query} placeholder={placeholder}
      onFocus={() => { setQuery(''); setOpen(true); }}
      onBlur={() => { setOpen(false); setIndex(-1); }}
      onChange={(event) => {
        setQuery(event.target.value);
        setOpen(true);
        setIndex(-1);
        if (value) onChange('');
        onSearch?.(event.target.value);
      }}
      onKeyDown={(event) => {
        if (event.key === 'Escape' && open) { event.stopPropagation(); setOpen(false); }
        if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
          event.preventDefault();
          setOpen(true);
          setIndex((current) => Math.max(0, Math.min(matches.length - 1, current + (event.key === 'ArrowDown' ? 1 : -1))));
        }
        if (event.key === 'Enter' && open) {
          event.preventDefault();
          if (!loading && !error && matches[index]) select(matches[index]);
        }
      }} />;

  const list = <Box id={`${id}-list`} role="listbox" pos={compact ? undefined : 'absolute'} w="full" zIndex="dropdown"
      bg="chakra-body-bg" borderWidth="1px" borderRadius="md" shadow="md" maxH="12rem" overflowY="auto">
      {(loading || error || !matches.length) && <Text role="status" p={2} fontSize="sm">
        {error || (loading ? 'Đang tải…' : 'Không có kết quả phù hợp.')}
      </Text>}
      {!loading && !error && matches.map((item, i) => <Box key={item.id} id={`${id}-${i}`} role="option"
        aria-selected={String(item.id) === String(value)} px={3} py={2} cursor="pointer"
        bg={index === i ? 'blackAlpha.100' : undefined} _hover={{ bg: 'blackAlpha.100' }}
        onMouseDown={(event) => event.preventDefault()} onClick={() => select(item)}>
        <Text fontWeight="semibold">{item.label}</Text>
        {item.detail && <Text fontSize="sm">{item.detail}</Text>}
      </Box>)}
    </Box>;

  return <FormControl id={id} isRequired={isRequired} isDisabled={isDisabled} isInvalid={Boolean(fieldError)} position="relative">
    {compact ? <InputGroup size="sm">
      {input}
      {value && <InputRightElement><CloseButton size="sm" aria-label={`Bỏ lựa chọn ${label.toLowerCase()}`} onClick={clear} /></InputRightElement>}
    </InputGroup> : <>
      <FormLabel htmlFor={id}>{label}</FormLabel>
      {input}
      {value && <Button size="xs" variant="ghost" type="button" onClick={clear}>Bỏ lựa chọn</Button>}
    </>}
    {fieldError && <FormErrorMessage whiteSpace="normal">{fieldError}</FormErrorMessage>}
    {open && (compact ? <Portal><Box {...getPopperProps()} zIndex="popover" data-bm-picker="">{list}</Box></Portal> : list)}
  </FormControl>;
}

export const residentOptions = (residents) => residents.map((resident) => ({
  id: resident.id, label: resident.fullName || 'Nhân khẩu',
  detail: [resident.phone, resident.email].filter(Boolean).join(' · '),
}));

export const householdOptions = (households) => households.map((household) => {
  const id = household.householdId ?? household.id;
  const code = household.householdCode || household.code || `Hộ #${id}`;
  return { id, label: [household.apartmentNumber, code].filter(Boolean).join(' — ') };
});
