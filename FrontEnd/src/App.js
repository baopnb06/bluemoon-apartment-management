import './assets/css/App.css';
import { Routes, Route, Navigate, useLocation } from 'react-router-dom';
import AuthLayout from './layouts/auth';
import AdminLayout from './layouts/admin';
import UserLayout from './layouts/user';
import RTLLayout from './layouts/rtl';
import { ChakraProvider } from '@chakra-ui/react';
import initialTheme from './theme/theme';
import { useState } from 'react';
import AuthGuard from './authguard/AuthGuard';
import DemoPaymentPage from './views/user/billing/DemoPaymentPage';

export default function Main() {
  const [currentTheme, setCurrentTheme] = useState(initialTheme);
  const location = useLocation();

  return (
    <ChakraProvider theme={currentTheme}>
      <Routes>
        <Route path="auth/*" element={<AuthLayout />} />
        <Route path="demo-payment/:token" element={<DemoPaymentPage />} />

        {/* Bọc admin và user bằng AuthGuard đúng cách */}
        <Route key={location.pathname}
          path="admin/*"
          element={
            <AuthGuard requiredRole="ROLE_ADMIN">
              <AdminLayout theme={currentTheme} setTheme={setCurrentTheme} />
            </AuthGuard>
          }
        />
        <Route 
          path="user/*"
          element={
            <AuthGuard>
              <UserLayout theme={currentTheme} setTheme={setCurrentTheme} />
            </AuthGuard>
          }
        />

        <Route 
          path="rtl/*"
          element={<RTLLayout theme={currentTheme} setTheme={setCurrentTheme} />}
        />

        <Route path="/" element={<Navigate to="/auth/sign-in" replace />} />
      </Routes>
    </ChakraProvider>
  );
}
