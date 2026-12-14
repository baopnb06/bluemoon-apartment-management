import { businessFetch } from '@/bluemoon/api-core';


import { Button, FormControl, FormLabel, Heading, Input, Stack, Text } from '@/bluemoon/ui';
import { useState } from 'react';
import { Link, useNavigate } from '@/bluemoon/navigation';
import DefaultAuth from '@/bluemoon/auth-frame';

const API_BASE_URL = import.meta.env.VITE_API_ORIGIN || '';

export default function ForgotPassword() {
  const navigate = useNavigate();
  const [username, setUsername] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function requestCode(event) {
    event.preventDefault();
    if (busy) return;
    setError('');
    setBusy(true);
    try {
      const response = await businessFetch(`${API_BASE_URL}/api/auth/forgot-password`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ username }),
      });
      if (!response.ok) {
        setError(response.status === 503 ? 'Dịch vụ gửi mã qua email tạm thời không khả dụng. Vui lòng thử lại sau.'
          : 'Không yêu cầu được mã. Hãy kiểm tra tên đăng nhập và thử lại.');
        return;
      }
      navigate('/auth/verify-forgot-password', { state: { username, requestedAt: Date.now() } });
    } catch {
      setError('Không thể kết nối. Vui lòng thử lại.');
    } finally {
      setBusy(false);
    }
  }

  return (
    <DefaultAuth>
      <Stack as="form" onSubmit={requestCode} spacing="5" mx="auto" w="full" maxW="420px" px="5">
        <Heading size="lg">Quên mật khẩu</Heading>
        <Text>Nhập tên đăng nhập để yêu cầu mã gửi đến email đã đăng ký.</Text>
        <FormControl isRequired isInvalid={Boolean(error)}>
          <FormLabel>Tên đăng nhập</FormLabel>
          <Input autoComplete="username" value={username} maxLength={255} onChange={e => setUsername(e.target.value)} />
        </FormControl>
        {error && <Text role="alert" color="red.500">{error}</Text>}
        <Button type="submit" variant="brand" isLoading={busy}>Yêu cầu mã xác minh</Button>
        <Link to="/auth/sign-in">Quay lại đăng nhập</Link>
      </Stack>
    </DefaultAuth>
  );
}
