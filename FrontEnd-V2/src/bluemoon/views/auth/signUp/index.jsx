import { readBusinessJson } from '@/bluemoon/json';
import { businessFetch } from '@/bluemoon/api-core';
import { PasswordInput } from '@/components/password-input';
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
import {
  Button, Flex, FormControl, FormLabel, Heading, Input, Link, Stack, Text,
} from '@/bluemoon/ui';
import { Link as RouterLink, useNavigate } from '@/bluemoon/navigation';
import DefaultAuth from '@/bluemoon/auth-frame';
import { codes, emailValue, validEmail, validPassword } from '@/bluemoon/utils/businessInput';

const API_BASE_URL = import.meta.env.VITE_API_ORIGIN || '';

export default function SignUp() {
  const navigate = useNavigate();
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [errors, setErrors] = useState([]);
  const [submitting, setSubmitting] = useState(false);

  const signUp = async (event) => {
    event.preventDefault();
    if (submitting) return;
    const validation = [];
    const username = name.trim();
    const normalizedEmail = emailValue(email);
    if (!codes.username.test(username)) validation.push('Tên đăng nhập chỉ gồm chữ, số, dấu chấm, gạch ngang hoặc gạch dưới.');
    if (!normalizedEmail || !validEmail(normalizedEmail)) validation.push('Nhập email đã đăng ký với ban quản lý.');
    if (!validPassword(password)) validation.push('Kiểm tra các yêu cầu của mật khẩu.');
    setErrors(validation);
    if (validation.length) return;
    setSubmitting(true);

    try {
      const headers = { 'Content-Type': 'application/json' };
      const response = await businessFetch(`${API_BASE_URL}/api/auth/register`, {
        method: 'POST',
        headers,
        credentials: 'include',
        body: JSON.stringify({ name: username, email: normalizedEmail, password }),
      });
      if (!response.ok) {
        const result = await readBusinessJson(response).catch(() => ({}));
        setErrors(result.errors ? Object.values(result.errors) : ['Không thể đăng ký. Vui lòng thử lại.']);
        return;
      }

      const delivery = await businessFetch(`${API_BASE_URL}/api/auth/resend-otp`, {
        method: 'POST',
        credentials: 'include',
      });
      if (!delivery.ok) {
        setErrors([delivery.status === 503 ? 'Dịch vụ gửi mã qua email tạm thời không khả dụng.'
          : 'Không gửi được yêu cầu cấp mã xác minh. Vui lòng thử lại.']);
        return;
      }

      navigate('/auth/verify', { state: { requestedAt: Date.now() } });
    } catch {
      setErrors(['Không thể đăng ký. Vui lòng thử lại.']);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <DefaultAuth>
      <Flex width="100%" maxW="420px" mx="auto" px="4" py="12" direction="column">
        <Heading size="lg" mb="3">Đăng ký tài khoản cư dân</Heading>
        <Text mb="6">
          Dùng email đã đăng ký với ban quản lý. Liên hệ ban quản lý nếu cần bổ sung hoặc cập nhật email.
        </Text>
        <Stack as="form" spacing="4" onSubmit={signUp}>
          <FormControl isRequired>
            <FormLabel>Tên đăng nhập</FormLabel>
            <Input value={name} onChange={(event) => setName(event.target.value)}
              autoComplete="username" maxLength={255} />
          </FormControl>
          <FormControl isRequired>
            <FormLabel>Email đã đăng ký</FormLabel>
            <Input inputMode="email" value={email} onChange={(event) => setEmail(event.target.value)}
              autoComplete="email" maxLength={255} />
          </FormControl>
          <FormControl isRequired>
            <FormLabel htmlFor="registration-password">Mật khẩu</FormLabel>
            <PasswordInput id="registration-password" required value={password} onChange={(event) => setPassword(event.target.value)}
              autoComplete="new-password" minLength={8} maxLength={16} />
            <Text fontSize="sm" mt="2">Dùng 8–16 ký tự, có chữ hoa, chữ thường, số và ký tự đặc biệt.</Text>
          </FormControl>
          {errors.length > 0 && (
            <Stack role="alert" spacing="1" color="red.500">
              {errors.map((error) => <Text key={error}>{error}</Text>)}
            </Stack>
          )}
          <Button type="submit" colorScheme="brand" isLoading={submitting}>Yêu cầu mã xác minh</Button>
        </Stack>
        <Link as={RouterLink} to="/auth/sign-in" mt="5" color="brand.500">Quay lại đăng nhập</Link>
      </Flex>
    </DefaultAuth>
  );
}
