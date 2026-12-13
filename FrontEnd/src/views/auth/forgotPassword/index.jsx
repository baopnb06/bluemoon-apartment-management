

import { Button, FormControl, FormLabel, Heading, Input, Stack, Text } from '@chakra-ui/react';
import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import DefaultAuth from 'layouts/auth/Default';
import illustration from 'assets/img/auth/auth.png';

const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;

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
      const response = await fetch(`${API_BASE_URL}/api/auth/forgot-password`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ username }),
      });
      if (!response.ok) {
        setError(response.status === 503 ? 'Email code delivery is temporarily unavailable. Try again later.'
          : 'Could not request a code. Check your username and try again.');
        return;
      }
      navigate('/auth/verify-forgot-password', { state: { username, requestedAt: Date.now() } });
    } catch {
      setError('Could not connect. Try again.');
    } finally {
      setBusy(false);
    }
  }

  return (
    <DefaultAuth illustrationBackground={illustration}>
      <Stack as="form" onSubmit={requestCode} spacing="5" mx="auto" w="full" maxW="420px" px="5">
        <Heading size="lg">Forgot password</Heading>
        <Text>Enter your username to request a code at your registered email.</Text>
        <FormControl isRequired isInvalid={Boolean(error)}>
          <FormLabel>Username</FormLabel>
          <Input autoComplete="username" value={username} maxLength={255} onChange={e => setUsername(e.target.value)} />
        </FormControl>
        {error && <Text role="alert" color="red.500">{error}</Text>}
        <Button type="submit" variant="brand" isLoading={busy}>Request code</Button>
        <Link to="/auth/sign-in">Back to sign in</Link>
      </Stack>
    </DefaultAuth>
  );
}
