import React from 'react';
import { Icon } from '@chakra-ui/react';
import {
  MdBarChart,
  MdPerson,
  MdLock,
  MdOutlineShoppingCart,
  MdFeedback,
  MdHome,
  MdPayment,
  MdLocalParking,
  MdAttachMoney,
  MdReceiptLong,
  MdWaterDrop,
  MdElectricalServices,
  MdSell,
  MdPeople,
  MdNotifications,
  MdExplore,
  MdLocationCity,
  MdDirectionsCar,
  MdGroups,
  MdAssignmentInd,
} from 'react-icons/md';

// Admin, user Imports
import Profile from 'views/admin/profile';
import UserProfile from 'views/user/profile';
import Bill from "views/admin/bill";
// Auth Imports
import SignInCentered from 'views/auth/signIn';
import SignUpCentered from 'views/auth/signUp';
import VerifySignUpCentered from 'views/auth/verify';
import ForgotSignUpCentered from 'views/auth/forgotPassword';
import VerifyForgotSignUpCentered from 'views/auth/verifyForgot';
import AdminApartment from 'views/admin/apartment';
import AdminHouseholds from 'views/admin/households';
import AdminVehicles from 'views/admin/vehicles';
import AdminParking from 'views/admin/parking';
import AdminUtilities from 'views/admin/utilities';
import UserTable from 'views/admin/user';
import FeeCampaignManagement from 'views/admin/feeCampaigns';
import ResidentBillingPortal from 'views/user/billing';
import UserHomePage from 'views/user/homepage';
import AdminHomePage from 'views/admin/homepage';
import FeeStatistics from 'views/admin/feeStatistics';
import AdminResidents from 'views/admin/residents';
import ResidentRequestsPage from 'views/user/requests';
// Admin routes
export const adminRoutes = [
  {
    name: 'Tổng quan',
    layout: '/admin',
    path: '/data-tables',
    icon: (
      <Icon
        as={MdLocationCity}
        width="20px"
        height="20px"
        color="inherit"
      />
    ),
    component: <AdminHomePage />,
    secondary: true,
  },
  {
    name: 'Hồ sơ',
    layout: '/admin',
    path: '/profile',
    icon: <Icon as={MdPerson} width="20px" height="20px" color="inherit" />,
    component: <Profile />,
  },
  {
    name: 'Quản lý căn hộ',
    layout: '/admin',
    path: '/apartment',
    icon: <Icon as={MdHome} width="20px" height="20px" color="inherit" />,
    component: <AdminApartment />,
  },
  {
    name: 'Quản lý hộ gia đình',
    layout: '/admin',
    path: '/households',
    icon: <Icon as={MdGroups} width="20px" height="20px" color="inherit" />,
    component: <AdminHouseholds />,
  },
  {
    name: 'Nhân khẩu & cư trú',
    layout: '/admin',
    path: '/residents',
    icon: <Icon as={MdAssignmentInd} width="20px" height="20px" color="inherit" />,
    component: <AdminResidents />,
  },
  {
    name: 'Quản lý tài khoản',
    layout: '/admin',
    path: '/resident',
    icon: <Icon as={MdPeople} width="20px" height="20px" color="inherit" />,
    component: <UserTable />,
  },
  {
    name: 'Quản lý khoản thu',
    layout: '/admin',
    path: '/bill',
    icon: <Icon as={MdReceiptLong} width="20px" height="20px" color="inherit" />,
    component: <Bill />,
  },
  {
    name: 'Quản lý phương tiện',
    layout: '/admin',
    path: '/vehicles',
    icon: <Icon as={MdDirectionsCar} width="20px" height="20px" color="inherit" />,
    component: <AdminVehicles />,
  },
  {
    name: 'Quản lý bãi đỗ xe',
    layout: '/admin',
    path: '/parking',
    icon: <Icon as={MdLocalParking} width="20px" height="20px" color="inherit" />,
    component: <AdminParking />,
  },
  {
    name: 'Điện, nước & Internet',
    layout: '/admin',
    path: '/utilities',
    icon: <Icon as={MdElectricalServices} width="20px" height="20px" color="inherit" />,
    component: <AdminUtilities />,
  },
  {
    name: 'Đợt thu phí',
    layout: '/admin',
    path: '/fee-campaigns',
    icon: <Icon as={MdAttachMoney} width="20px" height="20px" color="inherit" />,
    component: <FeeCampaignManagement />,
  },
  {
    name: 'Báo cáo tài chính',
    layout: '/admin',
    path: '/fee-statistics',
    icon: <Icon as={MdBarChart} width="20px" height="20px" color="inherit" />,
    component: <FeeStatistics />,
  },
];

// User routes
export const userRoutes = [
    {
    name: 'Hồ sơ',
    layout: '/user',
    path: '/profile-user',
    icon: <Icon as={MdPerson} width="20px" height="20px" color="inherit" />,
    component: <UserProfile />,
  },
  {
    name: 'Trang chủ',
    layout: '/user',
    path: '/profile',
    icon: <Icon as={MdPerson} width="20px" height="20px" color="inherit" />,
    component: <UserHomePage />,
  },
  {
    name: 'Thanh toán & hóa đơn',
    layout: '/user',
    path: '/payment',
    icon: <Icon as={MdPayment} width="20px" height="20px" color="inherit" />,
    component: <ResidentBillingPortal key="resident-payment" page="payment" initialTab={0} />,
  },
  {
    name: 'Th\u00f4ng b\u00e1o',
    layout: '/user',
    path: '/billing',
    icon: <Icon as={MdNotifications} width="20px" height="20px" color="inherit" />,
    component: <ResidentBillingPortal key="resident-notifications" page="notifications" />,
  },
  {
    name: 'Yêu cầu & phản ánh',
    layout: '/user',
    path: '/requests',
    icon: <Icon as={MdFeedback} width="20px" height="20px" color="inherit" />,
    component: <ResidentRequestsPage />,
  },
];

// Auth routes
export const authRoutes = [
  {
    name: 'Đăng nhập',
    layout: '/auth',
    path: '/sign-in',
    icon: <Icon as={MdLock} width="20px" height="20px" color="inherit" />,
    component: <SignInCentered />,
  },
  {
    layout: '/auth',
    path: '/sign-up',
    component: <SignUpCentered />,
  },
  {
    layout: '/auth',
    path: '/verify',
    component: <VerifySignUpCentered />,
  },
  {
    layout: '/auth',
    path: '/forgot-password',
    component: <ForgotSignUpCentered />,
  },
  {
    layout: '/auth',
    path: '/verify-forgot-password',
    component: <VerifyForgotSignUpCentered />,
  },
];

// Combine all routes
const routes = [...adminRoutes, ...userRoutes, ...authRoutes];

export default routes;
