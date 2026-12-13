import { readBusinessJson } from '@/bluemoon/json';
import { businessFetch } from '@/bluemoon/api-core';
/*!
  _   _  ___  ____  ___ ________  _   _   _   _ ___   
 | | | |/ _ \|  _ \|_ _|__  / _ \| \ | | | | | |_ _| 
 | |_| | | | | |_) || |  / / | | |  \| | | | | || | 
 |  _  | |_| |  _ < | | / /| |_| | |\  | | |_| || |
 |_| |_|\___/|_| \_\___/____\___/|_| \_|  \___/|___|
                                                                                                                                                                                                                                                                                                                                       
=========================================================
* Horizon UI - v1.1.0
=========================================================

* Product Page: http://www.horizon-ui.com/
* Copyright 2023 Horizon UI (http://www.horizon-ui.com/)

* Designed and Coded by Simmmple

=========================================================

* The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.

*/

import { useState } from 'react';
import { Button, Flex, FormControl, FormLabel, Heading, Input, Link, Stack, Text } from '@/bluemoon/ui';
import { Link as RouterLink, useLocation, useNavigate } from '@/bluemoon/navigation';
import DefaultAuth from '@/bluemoon/auth-frame';
import useOtpResend from '@/bluemoon/views/auth/useOtpResend';

const API_BASE_URL = import.meta.env.VITE_API_ORIGIN || '';

export default function VerifyRegistration() {
  const navigate = useNavigate();
  const { state } = useLocation();
  const [otp, setOtp] = useState('');
  const [error, setError] = useState('');
  const [action, setAction] = useState(null);
  const { seconds, startCooldown } = useOtpResend(state?.requestedAt);

  const verify = async (event) => {
    event.preventDefault();
    if (action) return;
    setError('');
    setAction('verify');
    try {
      const response = await businessFetch(`${API_BASE_URL}/api/auth/verify-otp`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        credentials: 'include',
        body: JSON.stringify({ otp }),
      });
      if (response.ok) {
        navigate('/auth/sign-in', { replace: true });
        return;
      }
      const result = await readBusinessJson(response).catch(() => ({}));
      if (result.code === 'REGISTRATION_SESSION_EXPIRED') {
        navigate('/auth/sign-up', { replace: true });
        return;
      }
      setError('Mã xác minh sai hoặc đã hết hạn. Kiểm tra lại mã hoặc yêu cầu mã mới.');
    } catch {
      setError('Không thể xác minh đăng ký. Vui lòng thử lại.');
    } finally {
      setAction(null);
    }
  };

  const resend = async () => {
    if (action || seconds > 0) return;
    setError('');
    setAction('resend');
    try {
      const response = await businessFetch(`${API_BASE_URL}/api/auth/resend-otp`, {
        method: 'POST',
        credentials: 'include',
      });
      if (!response.ok) {
        const result = await readBusinessJson(response).catch(() => ({}));
        if (result.code === 'REGISTRATION_SESSION_EXPIRED') {
          navigate('/auth/sign-up', { replace: true });
          return;
        }
        setError(response.status === 503 ? 'Dịch vụ gửi mã qua email tạm thời không khả dụng.'
          : 'Không yêu cầu được mã mới. Vui lòng thử lại.');
        return;
      }
      startCooldown();
    } catch {
      setError('Không yêu cầu được mã mới. Vui lòng thử lại.');
    } finally {
      setAction(null);
    }
  };

  return (
    <DefaultAuth>
      <Flex width="100%" maxW="420px" mx="auto" px="4" py="12" direction="column">
        <Heading size="lg" mb="3">Xác minh đăng ký</Heading>
        <Text mb="6">
          Nếu hồ sơ đủ điều kiện, hãy kiểm tra hộp thư đến và thư rác của email đã đăng ký. Mã có hiệu lực trong 5 phút.
          Liên hệ ban quản lý nếu cần bổ sung hoặc cập nhật email.
        </Text>
        <Stack as="form" spacing="4" onSubmit={verify}>
          <FormControl isRequired>
            <FormLabel>Mã xác minh</FormLabel>
            <Input value={otp} onChange={(event) => setOtp(event.target.value)}
              inputMode="numeric" autoComplete="one-time-code" pattern="[0-9]{6}" maxLength={6} />
          </FormControl>
          {error && <Text role="alert" color="red.500">{error}</Text>}
          <Button type="submit" colorScheme="brand" isLoading={action === 'verify'} isDisabled={Boolean(action)}>Xác minh và tạo tài khoản</Button>
          <Button type="button" variant="outline" onClick={resend} isLoading={action === 'resend'} isDisabled={Boolean(action) || seconds > 0}>
            {seconds > 0 ? `Gửi lại sau ${seconds} giây` : 'Gửi lại mã'}
          </Button>
        </Stack>
        <Link as={RouterLink} to="/auth/sign-up" mt="5" color="brand.500">Quay lại đăng ký</Link>
      </Flex>
    </DefaultAuth>
  );
}
