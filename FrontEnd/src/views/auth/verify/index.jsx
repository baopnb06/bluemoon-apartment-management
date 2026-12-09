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

import { useEffect, useState } from 'react';
import { Button, Flex, FormControl, FormLabel, Heading, Input, Link, Stack, Text } from '@chakra-ui/react';
import { Link as RouterLink, useLocation, useNavigate } from 'react-router-dom';
import illustration from 'assets/img/auth/auth.png';
import DefaultAuth from 'layouts/auth/Default';

const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;
const RESEND_DELAY = 60_000;

export default function VerifyRegistration() {
  const navigate = useNavigate();
  const { state } = useLocation();
  const [otp, setOtp] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [requestedAt, setRequestedAt] = useState(state?.requestedAt ?? 0);
  const [now, setNow] = useState(Date.now);
  const secondsUntilResend = Math.max(0, Math.ceil((requestedAt + RESEND_DELAY - now) / 1000));

  useEffect(() => {
    if (secondsUntilResend === 0) return undefined;
    const timer = setTimeout(() => setNow(Date.now()), 1000);
    return () => clearTimeout(timer);
  }, [secondsUntilResend]);

  const verify = async (event) => {
    event.preventDefault();
    setError('');
    setBusy(true);
    try {
      const response = await fetch(`${API_BASE_URL}/api/auth/verify-otp`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        credentials: 'include',
        body: JSON.stringify({ otp }),
      });
      if (response.ok) {
        navigate('/auth/sign-in', { replace: true });
        return;
      }
      const result = await response.json().catch(() => ({}));
      if (result.code === 'REGISTRATION_SESSION_EXPIRED') {
        navigate('/auth/sign-up', { replace: true });
        return;
      }
      setError('Could not verify registration. Check the code or contact building management.');
    } catch {
      setError('Could not verify registration. Try again.');
    } finally {
      setBusy(false);
    }
  };

  const resend = async () => {
    setError('');
    setBusy(true);
    try {
      const response = await fetch(`${API_BASE_URL}/api/auth/resend-otp`, {
        method: 'POST',
        credentials: 'include',
      });
      if (!response.ok) {
        const result = await response.json().catch(() => ({}));
        if (result.code === 'REGISTRATION_SESSION_EXPIRED') {
          navigate('/auth/sign-up', { replace: true });
          return;
        }
        setError(response.status === 503 ? 'Email code delivery is temporarily unavailable. Try again later.'
          : 'Could not request a new code. Try again.');
        return;
      }
      const timestamp = Date.now();
      setRequestedAt(timestamp);
      setNow(timestamp);
    } catch {
      setError('Could not request a new code. Try again.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <DefaultAuth illustrationBackground={illustration} image={illustration}>
      <Flex width="100%" maxW="420px" mx="auto" px="4" py="12" direction="column">
        <Heading size="lg" mb="3">Verify your registration</Heading>
        <Text mb="6">
          If your profile is eligible, check your registered inbox and spam folder. Codes expire after five minutes.
          Contact building management if you need to add or update your email.
        </Text>
        <Stack as="form" spacing="4" onSubmit={verify}>
          <FormControl isRequired>
            <FormLabel>Verification code</FormLabel>
            <Input value={otp} onChange={(event) => setOtp(event.target.value)}
              inputMode="numeric" autoComplete="one-time-code" pattern="[0-9]{6}" maxLength={6} />
          </FormControl>
          {error && <Text role="alert" color="red.500">{error}</Text>}
          <Button type="submit" colorScheme="brand" isDisabled={busy}>Verify and create account</Button>
          <Button type="button" variant="outline" onClick={resend} isDisabled={busy || secondsUntilResend > 0}>
            {secondsUntilResend > 0 ? `Resend code in ${secondsUntilResend}s` : 'Resend code'}
          </Button>
        </Stack>
        <Link as={RouterLink} to="/auth/sign-up" mt="5" color="brand.500">Back to registration</Link>
      </Flex>
    </DefaultAuth>
  );
}
