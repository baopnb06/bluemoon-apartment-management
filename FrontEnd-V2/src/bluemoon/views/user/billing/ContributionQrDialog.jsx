import { useRef, useState } from 'react';
import {
  Alert, AlertIcon, Button, FormControl, FormLabel, Input, Modal, ModalBody, ModalCloseButton,
  ModalContent, ModalFooter, ModalHeader, ModalOverlay, Select, Stack,
} from '@/bluemoon/ui';
import { requestKey } from '@/bluemoon/utils/requestKey';
import { extractApiError, requestContributionQr } from '@/bluemoon/views/user/billing/residentBillingApi';
import { useDemoQrStatus } from '@/bluemoon/views/user/billing/InvoiceQrModal';
import VietQrModal from '@/bluemoon/views/user/billing/VietQrModal';

export default function ContributionQrDialog({ campaign, households, selectedHouseholdId, onClose, onSettled }) {
  const [householdId, setHouseholdId] = useState(selectedHouseholdId || (households.length === 1 ? households[0].householdId : ''));
  const [amount, setAmount] = useState('');
  const [qr, setQr] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [generated, setGenerated] = useState(false);
  const inFlight = useRef(false);
  const pending = useRef(null);
  useDemoQrStatus(qr, setQr, setError, onSettled);

  async function generate(event) {
    event?.preventDefault();
    if (inFlight.current) return;
    if (!householdId || !/^[1-9][0-9]{0,14}$/.test(amount)) {
      setError('Chọn hộ gia đình và nhập số tiền VND nguyên dương, tối đa 15 chữ số.');
      return;
    }
    inFlight.current = true;
    setBusy(true);
    setError('');
    try {
      const identity = `${householdId}:${amount}`;
      if (pending.current?.identity !== identity) pending.current = { identity, key: requestKey() };
      setQr(await requestContributionQr({ campaignId: campaign.id, householdId, amount, requestKey: pending.current.key }));
      setGenerated(true);
    } catch (failure) {
      setError(extractApiError(failure, 'Không thể tạo mã QR đóng góp.'));
    } finally {
      inFlight.current = false;
      setBusy(false);
    }
  }

  if (generated) return <VietQrModal qr={qr} error={error} onRetry={generate} retrying={busy} onClose={busy ? () => {} : onClose} />;

  return <Modal isOpen onClose={onClose} closeOnEsc={!busy} closeOnOverlayClick={!busy}>
    <ModalOverlay />
    <ModalContent as="form" onSubmit={generate}>
      <ModalHeader>Đóng góp cho {campaign.name}</ModalHeader>
      <ModalCloseButton isDisabled={busy} />
      <ModalBody>
        <Stack spacing={4}>
          {error && <Alert status="error"><AlertIcon />{error}</Alert>}
          <FormControl isRequired isDisabled={busy || households.length === 1}>
            <FormLabel>Hộ gia đình</FormLabel>
            <Select placeholder="Chọn hộ gia đình" value={householdId} onChange={(event) => setHouseholdId(event.target.value)}>
              {households.map((household) => <option key={household.householdId} value={household.householdId}>
                {household.apartmentNumber}
              </option>)}
            </Select>
          </FormControl>
          <FormControl isRequired isDisabled={busy}>
            <FormLabel>Số tiền đóng góp (VND)</FormLabel>
            <Input inputMode="numeric" pattern="[1-9][0-9]{0,14}" value={amount} onChange={(event) => setAmount(event.target.value)} />
          </FormControl>
        </Stack>
      </ModalBody>
      <ModalFooter gap={2}>
        <Button type="button" onClick={onClose} isDisabled={busy}>Đóng</Button>
        <Button type="submit" colorScheme="blue" isLoading={busy} isDisabled={!householdId}>Tạo QR Demo</Button>
      </ModalFooter>
    </ModalContent>
  </Modal>;
}
