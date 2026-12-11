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
} from '@chakra-ui/react';
import { Link as RouterLink, useNavigate } from 'react-router-dom';
import illustration from 'assets/img/auth/auth.png';
import DefaultAuth from 'layouts/auth/Default';

const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;

export default function SignUp() {
  const navigate = useNavigate();
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [errors, setErrors] = useState([]);
  const [submitting, setSubmitting] = useState(false);

  const signUp = async (event) => {
    event.preventDefault();
    setErrors([]);
    setSubmitting(true);

    try {
      const headers = { 'Content-Type': 'application/json' };
      const response = await fetch(`${API_BASE_URL}/api/auth/register`, {
        method: 'POST',
        headers,
        credentials: 'include',
        body: JSON.stringify({ name: name.trim(), email: email.trim(), password }),
      });
      if (!response.ok) {
        const result = await response.json().catch(() => ({}));
        setErrors(result.errors ? Object.values(result.errors) : ['Could not start registration. Try again.']);
        return;
      }

      const delivery = await fetch(`${API_BASE_URL}/api/auth/resend-otp`, {
        method: 'POST',
        credentials: 'include',
      });
      if (!delivery.ok) {
        setErrors([delivery.status === 503 ? 'Email code delivery is temporarily unavailable. Try again later.'
          : 'Could not request a verification code. Try again.']);
        return;
      }

      navigate('/auth/verify', { state: { requestedAt: Date.now() } });
    } catch {
      setErrors(['Could not start registration. Try again.']);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <DefaultAuth illustrationBackground={illustration} image={illustration}>
      <Flex width="100%" maxW="420px" mx="auto" px="4" py="12" direction="column">
        <Heading size="lg" mb="3">Create a resident account</Heading>
        <Text mb="6">
          Use the email address registered with building management. Contact management to add or update it.
        </Text>
        <Stack as="form" spacing="4" onSubmit={signUp}>
          <FormControl isRequired>
            <FormLabel>Username</FormLabel>
            <Input value={name} onChange={(event) => setName(event.target.value)}
              autoComplete="username" maxLength={255} />
          </FormControl>
          <FormControl isRequired>
            <FormLabel>Registered email</FormLabel>
            <Input type="email" value={email} onChange={(event) => setEmail(event.target.value)}
              autoComplete="email" maxLength={255} />
          </FormControl>
          <FormControl isRequired>
            <FormLabel>Password</FormLabel>
            <Input type="password" value={password} onChange={(event) => setPassword(event.target.value)}
              autoComplete="new-password" minLength={8} maxLength={16} />
            <Text fontSize="sm" mt="2">Use 8–16 characters, including uppercase, lowercase, a number and a symbol.</Text>
          </FormControl>
          {errors.length > 0 && (
            <Stack role="alert" spacing="1" color="red.500">
              {errors.map((error) => <Text key={error}>{error}</Text>)}
            </Stack>
          )}
          <Button type="submit" colorScheme="brand" isLoading={submitting}>Request verification code</Button>
        </Stack>
        <Link as={RouterLink} to="/auth/sign-in" mt="5" color="brand.500">Back to sign in</Link>
      </Flex>
    </DefaultAuth>
  );
}
