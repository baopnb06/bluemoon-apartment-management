import { Button, SimpleGrid, Text, useColorModeValue, useToast } from '@chakra-ui/react';
import Card from 'components/card/Card.js';
import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import Information from 'views/admin/profile/components/Information';
import AccountEditModal from './ChangePassModal';

const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;
const messages = {
  error_wrong_old_password: 'The current password is incorrect.',
  error_invalid_password: 'The new password does not meet the requirements.',
  error_password_unchanged: 'Choose a different password.',
  error_invalid_profile: 'Enter a valid username and current password.',
  error_username_unavailable: 'That username is unavailable.',
  error_username_edit_forbidden: 'This account cannot change its username.',
};

export default function GeneralInformation(props) {
  const navigate = useNavigate();
  const toast = useToast();
  const [profile, setProfile] = useState(null);
  const [profileError, setProfileError] = useState('');
  const [action, setAction] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const cardShadow = useColorModeValue('0px 18px 40px rgba(112, 144, 176, 0.12)', 'unset');

  useEffect(() => {
    const controller = new AbortController();
    const token = localStorage.getItem('token');

    async function loadProfile() {
      try {
        const response = await fetch(`${API_BASE_URL}/api/user/profile`, {
          headers: { Authorization: `Bearer ${token}` },
          signal: controller.signal,
        });
        if (response.status === 401) {
          if (localStorage.getItem('token') === token) localStorage.removeItem('token');
          navigate('/auth/sign-in', { replace: true });
          return;
        }
        if (!response.ok) throw new Error();
        setProfile(await response.json());
      } catch {
        if (!controller.signal.aborted) setProfileError('Could not load your profile.');
      }
    }

    loadProfile();
    return () => controller.abort();
  }, [navigate]);

  function openEditor(nextAction) {
    setError('');
    setAction(nextAction);
  }

  async function save(fields) {
    setBusy(true);
    setError('');
    const usernameChange = action === 'username';
    const path = usernameChange ? 'profile' : 'change-password';
    const token = localStorage.getItem('token');
    try {
      const response = await fetch(`${API_BASE_URL}/api/user/${path}`, {
        method: usernameChange ? 'PUT' : 'POST',
        headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
        body: JSON.stringify(fields),
      });
      if (response.status === 401) {
        if (localStorage.getItem('token') === token) localStorage.removeItem('token');
        navigate('/auth/sign-in', { replace: true });
        return;
      }
      const data = await response.json().catch(() => null);
      if (!response.ok) {
        setError(messages[data?.error] || 'Could not save the change. Try again.');
        return;
      }
      setAction(null);
      if (data?.message !== 'unchanged') {
        if (localStorage.getItem('token') === token) localStorage.removeItem('token');
        toast({
          title: usernameChange ? 'Username changed. Sign in again.' : 'Password changed. Sign in again.',
          status: 'success',
          isClosable: true,
        });
        navigate('/auth/sign-in', { replace: true });
      }
    } catch {
      setError('Could not connect. Try again.');
    } finally {
      setBusy(false);
    }
  }

  const resident = profile?.resident;
  return (
    <Card mb={{ base: '0px', '2xl': '20px' }} {...props}>
      <Text color={textColor} fontWeight="bold" fontSize="2xl" mb="4">Thông tin tài khoản</Text>
      {profileError && <Text role="alert" color="red.500">{profileError}</Text>}
      {!profile && !profileError && <Text role="status">Loading profile…</Text>}
      {profile && (
        <SimpleGrid columns={{ base: 1, sm: 2 }} gap="4" minW={0}>
          <Information boxShadow={cardShadow} title="Tên đăng nhập" value={profile.username} minW={0} />
          {resident && <>
            <Information boxShadow={cardShadow} title="Họ và tên" value={resident.fullName ?? '—'} />
            <Information boxShadow={cardShadow} title="Email" value={resident.email ?? '—'} />
            <Information boxShadow={cardShadow} title="Điện thoại" value={resident.phone ?? '—'} />
            <Information boxShadow={cardShadow} title="Tuổi" value={resident.age ?? '—'} />
          </>}
          {profile.canChangeUsername &&
            <Button variant="darkBrand" onClick={() => openEditor('username')}>Đổi tên đăng nhập</Button>}
          <Button variant="darkBrand" onClick={() => openEditor('password')}>Đổi mật khẩu</Button>
        </SimpleGrid>
      )}
      {action && <AccountEditModal action={action} username={profile.username} error={error}
        busy={busy} onClose={() => setAction(null)} onSubmit={save} />}
    </Card>
  );
}
