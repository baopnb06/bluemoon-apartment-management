/* eslint-disable react-refresh/only-export-components -- route definitions and their components share this module */
import { Suspense, type ReactNode } from 'react'
import { createRootRoute, createRoute, createRouter, HeadContent, lazyRouteComponent, Link, Navigate, Outlet } from '@tanstack/react-router'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { BlueMoonLogo } from './brand'
import { PageHeader } from './page-state'
import { AdminLayout, ResidentLayout } from './layout'
import Login from './login'
import { homeFor, readSession } from './session'

function LoadingPage() {
  return <div className="grid gap-4" role="status" aria-label="Đang tải trang">
    <Skeleton className="h-8 w-44" /><Skeleton className="h-28 w-full" /><Skeleton className="h-40 w-full" />
  </div>
}

function RouteError({ reset }: { reset: () => void }) {
  return <main className="mx-auto max-w-lg p-8 text-center">
    <BlueMoonLogo />
    <h1 className="mt-6 text-xl font-semibold">Không mở được trang</h1>
    <p className="my-4 text-sm text-muted-foreground">Đã xảy ra lỗi khi hiển thị nội dung.</p>
    <Button variant="outline" onClick={reset}>Thử lại</Button>
  </main>
}

function NotFound() {
  return <main className="mx-auto max-w-lg p-8 text-center">
    <BlueMoonLogo />
    <h1 className="mt-6 text-xl font-semibold">Không tìm thấy trang</h1>
    <Button asChild className="mt-5"><Link to="/">Về trang chủ</Link></Button>
  </main>
}

const root = createRootRoute({
  component: () => <><HeadContent /><Suspense fallback={<div className="mx-auto max-w-4xl p-6"><LoadingPage /></div>}><Outlet /></Suspense></>,
  notFoundComponent: NotFound,
  errorComponent: RouteError,
})

function title(label: string) {
  return { meta: [{ title: `${label} · BlueMoon` }] }
}

function indexPage() {
  const session = readSession()
  return <Navigate to={session ? homeFor(session.role) : '/auth/sign-in'} replace />
}

const index = createRoute({ getParentRoute: () => root, path: '/', component: indexPage })
const admin = createRoute({ getParentRoute: () => root, path: 'admin', component: AdminLayout })
const resident = createRoute({ getParentRoute: () => root, path: 'user', component: ResidentLayout })
const auth = createRoute({ getParentRoute: () => root, path: 'auth', component: Outlet })
const adminIndex = createRoute({ getParentRoute: () => admin, path: '/', component: () => <Navigate to="/admin/data-tables" replace /> })
const residentIndex = createRoute({ getParentRoute: () => resident, path: '/', component: () => <Navigate to="/user/profile" replace /> })
const signIn = createRoute({ getParentRoute: () => auth, path: 'sign-in', component: Login, head: () => title('Đăng nhập') })
const dashboard = createRoute({ getParentRoute: () => admin, path: 'data-tables', component: lazyRouteComponent(() => import('./dashboard'), 'AdminDashboard'), head: () => title('Tổng quan') })
const residentDashboard = createRoute({ getParentRoute: () => resident, path: 'profile', component: lazyRouteComponent(() => import('./dashboard'), 'ResidentDashboard'), head: () => title('Trang chủ cư dân') })

type BusinessPage = (props: Record<string, unknown>) => ReactNode
type BusinessLoader = () => Promise<{ default: BusinessPage }>

function adminPage(path: string, label: string, importPage: BusinessLoader, heading = true) {
  const Page = lazyRouteComponent(importPage)
  return createRoute({
    getParentRoute: () => admin, path, head: () => title(label),
    component: () => <div className="bm-business">
      {heading && <PageHeader title={label} />}
      <Suspense fallback={<LoadingPage />}><Page /></Suspense>
    </div>,
  })
}

function residentPage(path: string, label: string, importPage: BusinessLoader, props?: Record<string, unknown>, heading = false) {
  const Page = lazyRouteComponent(importPage)
  return createRoute({
    getParentRoute: () => resident, path, head: () => title(label),
    component: () => <div className="bm-business bm-resident-business">
      {heading && <PageHeader title={label} />}
      <Suspense fallback={<LoadingPage />}><Page {...props} /></Suspense>
    </div>,
  })
}

function authPage(path: string, label: string, Page: (props: object) => ReactNode) {
  return createRoute({ getParentRoute: () => auth, path, component: () => <Page />, head: () => title(label) })
}

const qr = createRoute({
  getParentRoute: () => root, path: 'demo-payment/$token',
  component: lazyRouteComponent(() => import('./views/user/billing/DemoPaymentPage')),
  head: () => title('Xác nhận thanh toán mô phỏng'),
})

const routeTree = root.addChildren([
  index, qr,
  auth.addChildren([
    signIn,
    authPage('sign-up', 'Đăng ký', lazyRouteComponent(() => import('./views/auth/signUp/index'))),
    authPage('verify', 'Xác minh đăng ký', lazyRouteComponent(() => import('./views/auth/verify/index'))),
    authPage('forgot-password', 'Quên mật khẩu', lazyRouteComponent(() => import('./views/auth/forgotPassword/index'))),
    authPage('verify-forgot-password', 'Đặt lại mật khẩu', lazyRouteComponent(() => import('./views/auth/verifyForgot/index'))),
  ]),
  admin.addChildren([
    adminIndex, dashboard,
    adminPage('profile', 'Hồ sơ cá nhân', () => import('./views/admin/profile/index')),
    adminPage('apartment', 'Căn hộ', () => import('./views/admin/apartment/index')),
    adminPage('households', 'Hộ gia đình', () => import('./views/admin/households/index')),
    adminPage('residents', 'Nhân khẩu và cư trú', () => import('./views/admin/residents/index')),
    adminPage('resident', 'Tài khoản', () => import('./views/admin/user/index')),
    adminPage('bill', 'Khoản thu và hóa đơn', () => import('./views/admin/bill/index')),
    adminPage('fee-campaigns', 'Đợt thu và loại phí', () => import('./views/admin/feeCampaigns/index')),
    adminPage('utilities', 'Điện, nước và Internet', () => import('./views/admin/utilities/index')),
    adminPage('fee-statistics', 'Báo cáo tài chính', () => import('./views/admin/feeStatistics/index')),
    adminPage('vehicles', 'Phương tiện', () => import('./views/admin/vehicles/index')),
    adminPage('parking', 'Bãi đỗ xe', () => import('./views/admin/parking/index')),
    adminPage('notifications', 'Thông báo', () => import('./admin-notifications'), false),
  ]),
  resident.addChildren([
    residentIndex, residentDashboard,
    residentPage('profile-user', 'Hồ sơ cá nhân', () => import('./views/user/profile/index'), undefined, true),
    residentPage('payment', 'Thanh toán và hóa đơn', () => import('./views/user/billing/index'), { page: 'payment', initialTab: 0 }),
    residentPage('billing', 'Thông báo', () => import('./views/user/billing/index'), { page: 'notifications' }),
    residentPage('requests', 'Yêu cầu và phản ánh', () => import('./views/user/requests/index')),
  ]),
])

export const router = createRouter({ routeTree, defaultPreload: 'intent', scrollRestoration: true })
