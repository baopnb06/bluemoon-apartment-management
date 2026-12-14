import { readBusinessJson } from '@/bluemoon/json';
import { setSession } from '@/bluemoon/session';
import { businessFetch } from '@/bluemoon/api-core';
import { Button, SimpleGrid, Text, useColorModeValue, useToast } from '@/bluemoon/ui';
import Card from '@/bluemoon/components/card/Card';
import { useEffect, useState } from 'react';
import { useNavigate } from '@/bluemoon/navigation';
import Information from '@/bluemoon/views/admin/profile/components/Information';
import AccountEditModal from '@/bluemoon/views/user/profile/components/ChangePassModal';

const API_BASE_URL = import.meta.env.VITE_API_ORIGIN || '';
const messages = {
  error_wrong_old_password: 'Mật khẩu hiện tại không đúng.',
  error_invalid_password: 'Mật khẩu mới chưa đáp ứng yêu cầu.',
  error_password_unchanged: 'Hãy chọn mật khẩu khác.',
  error_invalid_profile: 'Kiểm tra tên đăng nhập và mật khẩu hiện tại.',
  error_username_unavailable: 'Tên đăng nhập đã được sử dụng.',
  error_username_edit_forbidden: 'Tài khoản này không có quyền đổi tên đăng nhập.',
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
        const response = await businessFetch(`${API_BASE_URL}/api/user/profile`, {
          headers: { Authorization: `Bearer ${token}` },
          signal: controller.signal,
        });
        if (response.status === 401) {
          if (localStorage.getItem('token') === token) setSession(null);
          navigate('/auth/sign-in', { replace: true });
          return;
        }
        if (!response.ok) throw new Error();
        setProfile(await readBusinessJson(response));
      } catch {
        if (!controller.signal.aborted) setProfileError('Không tải được hồ sơ.');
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
      const response = await businessFetch(`${API_BASE_URL}/api/user/${path}`, {
        method: usernameChange ? 'PUT' : 'POST',
        headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
        body: JSON.stringify(fields),
      });
      if (response.status === 401) {
        if (localStorage.getItem('token') === token) setSession(null);
        navigate('/auth/sign-in', { replace: true });
        return;
      }
      const data = await readBusinessJson(response).catch(() => null);
      if (!response.ok) {
        setError(messages[data?.error] || 'Không lưu được thay đổi. Vui lòng thử lại.');
        return;
      }
      setAction(null);
      if (data?.message !== 'unchanged') {
        if (localStorage.getItem('token') === token) setSession(null);
        toast({
          title: usernameChange ? 'Đã đổi tên đăng nhập. Hãy đăng nhập lại.' : 'Đã đổi mật khẩu. Hãy đăng nhập lại.',
          status: 'success',
          isClosable: true,
        });
        navigate('/auth/sign-in', { replace: true });
      }
    } catch {
      setError('Không kết nối được. Vui lòng thử lại.');
    } finally {
      setBusy(false);
    }
  }

  const resident = profile?.resident;
  return (
    <Card mb={{ base: '0px', '2xl': '20px' }} {...props}>
      <Text color={textColor} fontWeight="bold" fontSize="2xl" mb="4">Thông tin tài khoản</Text>
      {profileError && <Text role="alert" color="red.500">{profileError}</Text>}
      {!profile && !profileError && <Text role="status">Đang tải hồ sơ…</Text>}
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
