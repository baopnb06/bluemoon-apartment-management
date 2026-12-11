

import { Button, FormControl, FormHelperText, FormLabel, Heading, Input, Stack, Text, useToast } from '@chakra-ui/react';
import { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import DefaultAuth from 'layouts/auth/Default';
import illustration from 'assets/img/auth/auth.png';
import useOtpResend from '../useOtpResend';

const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;
const DELIVERY_NOTICE = 'Request received. If the account is eligible, check its registered inbox and spam folder.';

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
      setError('Passwords do not match.');
      return;
    }
    setAction('verify');
    try {
      const response = await fetch(`${API_BASE_URL}/api/auth/reset-password`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ username, otp, newPassword }),
      });
      if (!response.ok) {
        const data = await response.json().catch(() => null);
        setError(data?.message || 'Could not reset the password. Try again.');
        return;
      }
      localStorage.removeItem('token');
      toast({ title: 'Password changed. Sign in again.', status: 'success', isClosable: true });
      navigate('/auth/sign-in', { replace: true });
    } catch {
      setError('Could not connect. Try again.');
    } finally {
      setAction(null);
    }
  }

  async function resendCode() {
    if (action || seconds > 0) return;
    setError('');
    setAction('resend');
    try {
      const response = await fetch(`${API_BASE_URL}/api/auth/forgot-password`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ username }),
      });
      if (response.ok) startCooldown();
      else setError(response.status === 503 ? 'Email code delivery is temporarily unavailable. Try again later.'
        : 'Could not request a new code. Try again.');
    } catch {
      setError('Could not connect. Try again.');
    } finally {
      setAction(null);
    }
  }

  return (
    <DefaultAuth illustrationBackground={illustration}>
      <Stack as="form" onSubmit={resetPassword} spacing="5" mx="auto" w="full" maxW="420px" px="5">
        <Heading size="lg">Reset password</Heading>
        <Text>{DELIVERY_NOTICE}</Text>
        <FormControl isRequired>
          <FormLabel>Verification code</FormLabel>
          <Input inputMode="numeric" autoComplete="one-time-code" pattern="[0-9]{6}" maxLength={6}
            value={otp} onChange={e => setOtp(e.target.value)} />
        </FormControl>
        <FormControl isRequired>
          <FormLabel>New password</FormLabel>
          <Input type="password" autoComplete="new-password" minLength={8} maxLength={16}
            value={newPassword} onChange={e => setNewPassword(e.target.value)} />
          <FormHelperText>Use 8–16 characters with uppercase, lowercase, a number and a symbol. Avoid spaces and long sequences.</FormHelperText>
        </FormControl>
        <FormControl isRequired>
          <FormLabel>Confirm new password</FormLabel>
          <Input type="password" autoComplete="new-password" minLength={8} maxLength={16}
            value={confirmation} onChange={e => setConfirmation(e.target.value)} />
        </FormControl>
        {error && <Text role="alert" color="red.500">{error}</Text>}
        <Button type="submit" variant="brand" isLoading={action === 'verify'} isDisabled={Boolean(action)}>Reset password</Button>
        <Button type="button" variant="outline" onClick={resendCode} isLoading={action === 'resend'} isDisabled={Boolean(action) || seconds > 0}>
          {seconds > 0 ? `Resend code in ${seconds}s` : 'Resend code'}
        </Button>
        <Link to="/auth/forgot-password">Change username</Link>
      </Stack>
    </DefaultAuth>
  );
}
