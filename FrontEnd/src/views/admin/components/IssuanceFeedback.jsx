import {
  Alert, AlertIcon, AlertDialog, AlertDialogBody, AlertDialogContent, AlertDialogFooter,
  AlertDialogHeader, AlertDialogOverlay, Button, ListItem, Stack, Text, UnorderedList,
} from '@chakra-ui/react';
import { useRef } from 'react';

export function ConfirmIssuance({ children, isOpen, busy, onClose, onConfirm }) {
  const cancel = useRef(null);
  return (
    <AlertDialog isOpen={isOpen} leastDestructiveRef={cancel} onClose={onClose}
      closeOnEsc={!busy} closeOnOverlayClick={!busy}>
      <AlertDialogOverlay>
        <AlertDialogContent>
          <AlertDialogHeader>Xác nhận phát hành khoản thu</AlertDialogHeader>
          <AlertDialogBody>{children}</AlertDialogBody>
          <AlertDialogFooter>
            <Button ref={cancel} onClick={onClose} isDisabled={busy}>Hủy</Button>
            <Button ml={3} colorScheme="blue" isLoading={busy} onClick={onConfirm}>Xác nhận phát hành</Button>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialogOverlay>
    </AlertDialog>
  );
}

export function IssuanceFeedback({ result }) {
  if (!result) return null;
  const status = result.error ? 'error' : result.rejected || result.unknown ? 'warning' : 'info';
  return (
    <Alert status={status} alignItems="flex-start" my={4} role="status">
      <AlertIcon />
      <Stack spacing={2}>
        {result.error ? <Text>{result.error}</Text> : (
          <Text>
            Phát hành thành công: {result.created} · Đã tồn tại: {result.existing} · Bị từ chối: {result.rejected}
            {result.unknown ? ` · Chưa xác minh: ${result.unknown}` : ''}
          </Text>
        )}
        {Boolean(result.details?.length) && (
          <UnorderedList>{result.details.map((detail, index) => <ListItem key={index}>{detail}</ListItem>)}</UnorderedList>
        )}
      </Stack>
    </Alert>
  );
}
