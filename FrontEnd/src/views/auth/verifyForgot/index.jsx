

import { Button, FormControl, FormHelperText, FormLabel, Heading, Input, Stack, Text, useToast } from '@chakra-ui/react';
import { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import DefaultAuth from 'layouts/auth/Default';
import illustration from 'assets/img/auth/auth.png';

const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;
const DELIVERY_NOTICE = 'If the account is eligible, a code will be sent to its registered email. Check your inbox and spam folder.';

export default function VerifyForgotPassword() {
  const { state } = useLocation();
  const navigate = useNavigate();
  const toast = useToast();
  const [otp, setOtp] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmation, setConfirmation] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const username = state?.username;
  if (!username) {
    return <Navigate to="/auth/forgot-password" replace />;
  }

  async function resetPassword(event) {
    event.preventDefault();
    setError('');
    if (newPassword !== confirmation) {
      setError('Passwords do not match.');
      return;
    }
    setBusy(true);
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
      setBusy(false);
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
        <Button type="submit" variant="brand" isLoading={busy}>Reset password</Button>
        <Link to="/auth/forgot-password">Request another code</Link>
      </Stack>
    </DefaultAuth>
  );
}
