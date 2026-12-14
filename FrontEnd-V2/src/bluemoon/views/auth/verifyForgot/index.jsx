import { readBusinessJson } from '@/bluemoon/json';
import { setSession } from '@/bluemoon/session';
import { businessFetch } from '@/bluemoon/api-core';


import { Button, FormControl, FormHelperText, FormLabel, Heading, Input, Stack, Text, useToast } from '@/bluemoon/ui';
import { PasswordInput } from '@/components/password-input';
import { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from '@/bluemoon/navigation';
import DefaultAuth from '@/bluemoon/auth-frame';
import useOtpResend from '@/bluemoon/views/auth/useOtpResend';

const API_BASE_URL = import.meta.env.VITE_API_ORIGIN || '';
const DELIVERY_NOTICE = 'Đã nhận yêu cầu. Nếu tài khoản đủ điều kiện, hãy kiểm tra hộp thư đến và thư rác của email đã đăng ký.';

export default function VerifyForgotPassword() {
  const { state } = useLocation();
  const navigate = useNavigate();
  const toast = useToast();
  const [otp, setOtp] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmation, setConfirmation] = useState('');
  const [error, setError] = useState('');
  const [action, setAction] = useState(null);
  const { seconds, startCooldown } = useOtpResend(state?.requestedAt);

  const username = state?.username;
  if (!username) {
    return <Navigate to="/auth/forgot-password" replace />;
  }

  async function resetPassword(event) {
    event.preventDefault();
    if (action) return;
    setError('');
    if (newPassword !== confirmation) {
      setError('Mật khẩu xác nhận không khớp.');
      return;
    }
    setAction('verify');
    try {
      const response = await businessFetch(`${API_BASE_URL}/api/auth/reset-password`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ username, otp, newPassword }),
      });
      if (!response.ok) {
        const data = await readBusinessJson(response).catch(() => null);
        setError(data?.message || 'Không thể đặt lại mật khẩu. Vui lòng thử lại.');
        return;
      }
      setSession(null);
      toast({ title: 'Đã đổi mật khẩu. Hãy đăng nhập lại.', status: 'success', isClosable: true });
      navigate('/auth/sign-in', { replace: true });
    } catch {
      setError('Không thể kết nối. Vui lòng thử lại.');
    } finally {
      setAction(null);
    }
  }

  async function resendCode() {
    if (action || seconds > 0) return;
    setError('');
    setAction('resend');
    try {
      const response = await businessFetch(`${API_BASE_URL}/api/auth/forgot-password`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ username }),
      });
      if (response.ok) startCooldown();
      else setError(response.status === 503 ? 'Dịch vụ gửi mã qua email tạm thời không khả dụng. Vui lòng thử lại sau.'
        : 'Không yêu cầu được mã mới. Vui lòng thử lại.');
    } catch {
      setError('Không thể kết nối. Vui lòng thử lại.');
    } finally {
      setAction(null);
    }
  }

  return (
    <DefaultAuth>
      <Stack as="form" onSubmit={resetPassword} spacing="5" mx="auto" w="full" maxW="420px" px="5">
        <Heading size="lg">Đặt lại mật khẩu</Heading>
        <Text>{DELIVERY_NOTICE}</Text>
        <FormControl isRequired>
          <FormLabel>Mã xác minh</FormLabel>
          <Input inputMode="numeric" autoComplete="one-time-code" pattern="[0-9]{6}" maxLength={6}
            value={otp} onChange={e => setOtp(e.target.value)} />
        </FormControl>
        <FormControl isRequired>
          <FormLabel htmlFor="recovery-password">Mật khẩu mới</FormLabel>
          <PasswordInput id="recovery-password" required autoComplete="new-password" minLength={8} maxLength={16}
            value={newPassword} onChange={e => setNewPassword(e.target.value)} />
          <FormHelperText>Dùng 8–16 ký tự, gồm chữ hoa, chữ thường, số và ký tự đặc biệt. Tránh dấu cách và chuỗi ký tự liên tiếp.</FormHelperText>
        </FormControl>
        <FormControl isRequired>
          <FormLabel htmlFor="recovery-password-confirmation">Xác nhận mật khẩu mới</FormLabel>
          <PasswordInput id="recovery-password-confirmation" required autoComplete="new-password" minLength={8} maxLength={16}
            value={confirmation} onChange={e => setConfirmation(e.target.value)} />
        </FormControl>
        {error && <Text role="alert" color="red.500">{error}</Text>}
        <Button type="submit" variant="brand" isLoading={action === 'verify'} isDisabled={Boolean(action)}>Đặt lại mật khẩu</Button>
        <Button type="button" variant="outline" onClick={resendCode} isLoading={action === 'resend'} isDisabled={Boolean(action) || seconds > 0}>
          {seconds > 0 ? `Gửi lại sau ${seconds} giây` : 'Gửi lại mã'}
        </Button>
        <Link to="/auth/forgot-password">Đổi tên đăng nhập nhận mã</Link>
      </Stack>
    </DefaultAuth>
  );
}
