import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Avatar, AvatarFallback } from '@/components/ui/avatar';
import { Modal, ModalContent, ModalHeader, ModalCloseButton, ModalBody, ModalFooter,
  Alert, Button, Checkbox, FormControl, FormLabel, Input, Textarea } from '@/bluemoon/ui';
import { errorMessage, transport } from '@/bluemoon/api-core';
import { toast } from 'sonner';

export default function NotificationModal({ isOpen, onClose, initialAccountIds }) {
  if (!isOpen) return null;
  return <NotificationComposer onClose={onClose} initialAccountIds={initialAccountIds} />;
}

function NotificationComposer({ onClose, initialAccountIds }) {
  const client = useQueryClient();
  const [selected, setSelected] = useState(initialAccountIds.map(String));
  const [filter, setFilter] = useState('');
  const [message, setMessage] = useState('');
  const recipients = useQuery({
    queryKey: ['business', '/residents/admin/filter', 'notification-recipients'],
    queryFn: async ({ signal }) => (await transport.get('/residents/admin/filter', { signal })).data
      .filter((resident) => resident.userId != null && resident.name?.toLowerCase() !== 'admin'),
  });
  const send = useMutation({
    mutationFn: () => transport.post('/admin/send-noti', {
      residentIds: (recipients.data ?? []).filter((resident) => selected.includes(String(resident.userId))).map((resident) => resident.id),
      message: message.trim(),
    }),
    onSuccess: ({ data }) => {
      void client.invalidateQueries({ queryKey: ['business', '/notifications/check'] });
      toast.success(data.message || 'Đã gửi thông báo.');
      onClose();
    },
  });
  const needle = filter.trim().toLocaleLowerCase('vi-VN');
  const matches = (recipients.data ?? []).filter((resident) => [resident.name, resident.fullName]
    .some((value) => value?.toLocaleLowerCase('vi-VN').includes(needle)));
  const chosen = (recipients.data ?? []).filter((resident) => selected.includes(String(resident.userId))).length;
  const all = matches.length > 0 && matches.every((resident) => selected.includes(String(resident.userId)));
  function toggleMatches() {
    const ids = matches.map((resident) => String(resident.userId));
    setSelected((values) => all ? values.filter((id) => !ids.includes(id)) : [...new Set([...values, ...ids])]);
  }
  return <Modal isOpen onClose={onClose} size="lg" closeOnEsc={!send.isPending} closeOnOverlayClick={!send.isPending}>
    <ModalContent as="form" onSubmit={(event) => { event.preventDefault(); if (chosen && message.trim()) send.mutate(); }}>
      <ModalHeader>Gửi thông báo</ModalHeader><ModalCloseButton isDisabled={send.isPending} />
      <ModalBody>
        <div className="grid gap-4">
          <FormControl isRequired><FormLabel>Nội dung thông báo</FormLabel>
            <Textarea value={message} onChange={(event) => setMessage(event.target.value)} disabled={send.isPending} />
          </FormControl>
          <FormControl><FormLabel>Tìm người nhận</FormLabel>
            <Input value={filter} onChange={(event) => setFilter(event.target.value)} placeholder="Tên hoặc tên đăng nhập" disabled={send.isPending} />
          </FormControl>
          <div className="flex flex-wrap items-center justify-between gap-2">
            <p className="text-sm text-muted-foreground">Đã chọn {chosen} người nhận</p>
            <Button variant="outline" size="sm" isDisabled={!matches.length || send.isPending} onClick={toggleMatches}>
              {all ? 'Bỏ chọn kết quả' : 'Chọn tất cả kết quả'}
            </Button>
          </div>
          {recipients.isPending && <p role="status">Đang tải người nhận…</p>}
          {recipients.isError && <Alert status="error">{errorMessage(recipients.error, 'Không tải được người nhận.')}</Alert>}
          {recipients.isSuccess && !matches.length && <p>Không tìm thấy người nhận phù hợp.</p>}
          {matches.length > 0 && <ul className="max-h-52 divide-y overflow-y-auto rounded-lg border">
            {matches.map((resident) => {
              const id = String(resident.userId);
              const name = resident.fullName || resident.name;
              return <li key={id} className="p-2">
                <Checkbox isChecked={selected.includes(id)} isDisabled={send.isPending}
                  onChange={(event) => setSelected((values) => event.target.checked ? [...values, id] : values.filter((value) => value !== id))}>
                  <Avatar className="size-8"><AvatarFallback>{Array.from(name).slice(0, 2).join('').toUpperCase()}</AvatarFallback></Avatar>
                  <span><strong className="block">{name}</strong><span className="text-xs text-muted-foreground">{resident.name}</span></span>
                </Checkbox>
              </li>;
            })}
          </ul>}
          {send.isError && <Alert status="error">{errorMessage(send.error, 'Không gửi được thông báo.')}</Alert>}
        </div>
      </ModalBody>
      <ModalFooter>
        <Button variant="ghost" onClick={onClose} isDisabled={send.isPending}>Hủy</Button>
        <Button type="submit" isDisabled={!chosen || !message.trim()} isLoading={send.isPending}>Gửi thông báo</Button>
      </ModalFooter>
    </ModalContent>
  </Modal>;
}
