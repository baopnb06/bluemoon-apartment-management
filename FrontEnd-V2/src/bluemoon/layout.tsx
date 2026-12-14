import { useEffect, useState } from 'react'
import { Link, Navigate, Outlet, useLocation, useNavigate } from '@tanstack/react-router'
import { useQuery } from '@tanstack/react-query'
import { Avatar, AvatarFallback } from '@/components/ui/avatar'
import { Button } from '@/components/ui/button'
import { CommandDialog, CommandEmpty, CommandGroup, CommandInput, CommandItem, CommandList } from '@/components/ui/command'
import { DropdownMenu, DropdownMenuContent, DropdownMenuItem, DropdownMenuLabel, DropdownMenuSeparator, DropdownMenuTrigger } from '@/components/ui/dropdown-menu'
import { Sidebar, SidebarContent, SidebarFooter, SidebarGroup, SidebarGroupContent, SidebarGroupLabel, SidebarHeader, SidebarInset, SidebarMenu, SidebarMenuButton, SidebarMenuItem, SidebarProvider, SidebarTrigger, useSidebar } from '@/components/ui/sidebar'
import { Bell, Building2, Car, ChevronRight, CircleParking, ClipboardList, Droplets, FileBarChart, House, LayoutDashboard, LogOut, Moon, ReceiptText, Search, Sun, UserRound, UsersRound, Wallet, X } from 'lucide-react'
import { useTheme } from '@/context/theme-provider'
import { getCookie } from '@/lib/cookies'
import { BlueMoonLogo } from './brand'
import { transport } from './api-core'
import { homeFor, readSession, setSession, subscribeSession, type Session } from './session'

const adminGroups = [
  { title: 'Tổng quan', items: [
    { href: '/admin/data-tables', label: 'Tổng quan', icon: LayoutDashboard },
  ] },
  { title: 'Quản lý dân cư', items: [
    { href: '/admin/apartment', label: 'Căn hộ', icon: Building2 },
    { href: '/admin/households', label: 'Hộ gia đình', icon: House },
    { href: '/admin/residents', label: 'Nhân khẩu và cư trú', icon: ClipboardList },
    { href: '/admin/resident', label: 'Tài khoản', icon: UsersRound },
  ] },
  { title: 'Quản lý tài chính', items: [
    { href: '/admin/fee-campaigns', label: 'Đợt thu và loại phí', icon: Wallet },
    { href: '/admin/bill', label: 'Khoản thu và hóa đơn', icon: ReceiptText },
    { href: '/admin/utilities', label: 'Điện, nước và Internet', icon: Droplets },
    { href: '/admin/fee-statistics', label: 'Báo cáo tài chính', icon: FileBarChart },
  ] },
  { title: 'Phương tiện', items: [
    { href: '/admin/vehicles', label: 'Phương tiện', icon: Car },
    { href: '/admin/parking', label: 'Bãi đỗ xe', icon: CircleParking },
  ] },
  { title: 'Vận hành', items: [
    { href: '/admin/notifications', label: 'Thông báo', icon: Bell },
  ] },
]
const adminProfile = { href: '/admin/profile', label: 'Hồ sơ cá nhân', icon: UserRound }

const residentItems = [
  { href: '/user/profile', label: 'Trang chủ', icon: House },
  { href: '/user/payment', label: 'Thanh toán', icon: Wallet },
  { href: '/user/billing', label: 'Thông báo', icon: Bell },
  { href: '/user/profile-user', label: 'Cá nhân', icon: UserRound },
]
const residentRequests = { href: '/user/requests', label: 'Yêu cầu và phản ánh', icon: ClipboardList }

function useActiveSession() {
  const [session, set] = useState(readSession)
  const expires = session?.exp
  useEffect(() => {
    const refresh = () => set(readSession())
    const unsubscribe = subscribeSession(refresh)
    const interval = window.setInterval(refresh, 15_000)
    const remaining = expires ? expires * 1000 - Date.now() : 0
    const timer = remaining > 0 && remaining < 15_000 ? window.setTimeout(refresh, remaining) : undefined
    return () => {
      unsubscribe()
      window.clearInterval(interval)
      window.clearTimeout(timer)
    }
  }, [expires])
  return session
}

function ThemeToggle() {
  const { resolvedTheme, setTheme } = useTheme()
  const dark = resolvedTheme === 'dark'
  return <Button variant="ghost" size="icon" aria-label={dark ? 'Bật giao diện sáng' : 'Bật giao diện tối'}
    onClick={() => setTheme(dark ? 'light' : 'dark')}>{dark ? <Sun /> : <Moon />}</Button>
}

function UserMenu({ session }: { session: Session }) {
  const navigate = useNavigate()
  const admin = session.role === 'ROLE_ADMIN'
  return <DropdownMenu>
    <DropdownMenuTrigger asChild>
      <Button size="icon" variant="ghost" className="rounded-full" aria-label="Menu tài khoản">
        <Avatar className="size-8"><AvatarFallback className="bg-blue-100 text-xs font-semibold text-blue-800 dark:bg-blue-950 dark:text-blue-200">
          {Array.from(session.sub).slice(0, 2).join('').toUpperCase()}
        </AvatarFallback></Avatar>
      </Button>
    </DropdownMenuTrigger>
    <DropdownMenuContent align="end" className="min-w-44">
      <DropdownMenuLabel className="max-w-60 truncate">{session.sub}</DropdownMenuLabel>
      <DropdownMenuSeparator />
      <DropdownMenuItem asChild><Link to={admin ? adminProfile.href : '/user/profile-user'}><UserRound />Hồ sơ cá nhân</Link></DropdownMenuItem>
      {!admin && <DropdownMenuItem asChild><Link to={residentRequests.href}><ClipboardList />{residentRequests.label}</Link></DropdownMenuItem>}
      <DropdownMenuItem onSelect={() => { setSession(null); void navigate({ to: '/auth/sign-in', replace: true }) }}><LogOut />Đăng xuất</DropdownMenuItem>
    </DropdownMenuContent>
  </DropdownMenu>
}

function QuickNavigation() {
  const [open, setOpen] = useState(false)
  const navigate = useNavigate()
  const groups = [
    ...adminGroups,
    { title: 'Tài khoản cá nhân', items: [adminProfile] },
  ]
  useEffect(() => {
    const listener = (event: KeyboardEvent) => {
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault()
        setOpen((previous) => !previous)
      }
    }
    window.addEventListener('keydown', listener)
    return () => window.removeEventListener('keydown', listener)
  }, [])
  return <>
    <Button variant="outline" className="h-8 gap-2 px-2.5 text-xs text-muted-foreground sm:min-w-40 sm:justify-start" onClick={() => setOpen(true)} aria-label="Tìm trang">
      <Search className="size-4" /><span className="hidden sm:inline">Tìm trang…</span><kbd className="ml-auto hidden text-[10px] md:inline">Ctrl K</kbd>
    </Button>
    <CommandDialog open={open} onOpenChange={setOpen} title="Tìm trang" description="Mở trang theo tên">
      <CommandInput placeholder="Nhập tên trang…" />
      <CommandList>
        <CommandEmpty>Không tìm thấy trang phù hợp.</CommandEmpty>
        {groups.map((group) => <CommandGroup key={group.title} heading={group.title}>
          {group.items.map(({ href, label, icon: Icon }) => <CommandItem key={href} value={label} onSelect={() => {
            setOpen(false)
            void navigate({ to: href })
          }}><Icon />{label}</CommandItem>)}
        </CommandGroup>)}
      </CommandList>
    </CommandDialog>
  </>
}

function AdminSidebar() {
  const { isMobile, setOpenMobile } = useSidebar()
  const path = useLocation({ select: (location) => location.pathname })
  return <Sidebar collapsible="icon" className="bm-sidebar">
    <SidebarHeader className="h-16 flex-row items-center justify-between border-b border-sidebar-border px-4 group-data-[collapsible=icon]:px-2">
      <Link to="/admin/data-tables" onClick={() => setOpenMobile(false)} aria-label="BlueMoon, tổng quan" className="flex items-center">
        <span className="group-data-[collapsible=icon]:hidden"><BlueMoonLogo /></span>
        <span className="hidden group-data-[collapsible=icon]:block"><BlueMoonLogo compact /></span>
      </Link>
      {isMobile && <Button size="icon" variant="ghost" aria-label="??ng thanh ?i?u h??ng" onClick={() => setOpenMobile(false)}><X /></Button>}
    </SidebarHeader>
    <SidebarContent className="gap-0 p-2">
      {adminGroups.map(({ title, items }) => <SidebarGroup key={title} className="px-1 py-2.5 group-data-[collapsible=icon]:px-0">
        <SidebarGroupLabel className="h-6 px-2 text-[10px] font-semibold tracking-widest text-slate-400 uppercase">{title}</SidebarGroupLabel>
        <SidebarGroupContent>
          <SidebarMenu>{items.map(({ href, label, icon: Icon }) => <SidebarMenuItem key={href}>
            <SidebarMenuButton asChild isActive={path === href} tooltip={label} className="bm-sidebar-link">
              <Link to={href} onClick={() => setOpenMobile(false)}><Icon /><span>{label}</span></Link>
            </SidebarMenuButton>
          </SidebarMenuItem>)}</SidebarMenu>
        </SidebarGroupContent>
      </SidebarGroup>)}
    </SidebarContent>
    <SidebarFooter className="border-t border-sidebar-border p-3">
      <SidebarMenu><SidebarMenuItem>
        <SidebarMenuButton asChild isActive={path === adminProfile.href} tooltip={adminProfile.label} className="bm-sidebar-link">
          <Link to={adminProfile.href} onClick={() => setOpenMobile(false)}><UserRound /><span>{adminProfile.label}</span></Link>
        </SidebarMenuButton>
      </SidebarMenuItem></SidebarMenu>
    </SidebarFooter>
  </Sidebar>
}

function AdminHeader({ session }: { session: Session }) {
  const path = useLocation({ select: (location) => location.pathname })
  const group = adminGroups.find((item) => item.items.some((child) => child.href === path))
  const current = group?.items.find((item) => item.href === path)?.label ?? adminProfile.label
  const notices = useQuery({
    queryKey: ['business', '/notifications/check'],
    queryFn: async ({ signal }) => (await transport.get<{ unreadCount: number }>('/notifications/check', { signal })).data,
    refetchInterval: 180_000,
  })
  return <header className="bm-header">
    <div className="flex min-w-0 items-center gap-2">
      <SidebarTrigger aria-label="Bật hoặc tắt thanh điều hướng" />
      <span className="hidden truncate text-xs text-muted-foreground lg:inline">{group?.title ?? 'Tổng quan'}</span>
      <ChevronRight className="hidden size-3 shrink-0 text-muted-foreground lg:inline" />
      <span className="truncate text-xs font-semibold sm:text-sm" aria-current="page">{current}</span>
    </div>
    <div className="flex shrink-0 items-center gap-1 sm:gap-2">
      <QuickNavigation /><ThemeToggle />
      <Button asChild variant="ghost" size="icon">
        <Link to="/admin/notifications" aria-label="Thông báo" className="relative">
          <Bell />{Boolean(notices.data?.unreadCount) && <span className="absolute top-1.5 right-1.5 size-2 rounded-full bg-blue-500" />}
        </Link>
      </Button>
      <UserMenu session={session} />
    </div>
  </header>
}

export function AdminLayout() {
  const session = useActiveSession()
  if (!session) return <Navigate to="/auth/sign-in" replace />
  if (session.role !== 'ROLE_ADMIN') return <Navigate to={homeFor(session.role)} replace />
  return <SidebarProvider defaultOpen={getCookie('sidebar_state') !== 'false'} className="bm-admin-shell">
    <a className="bm-skip" href="#main-content">Đến nội dung chính</a>
    <AdminSidebar />
    <SidebarInset className="min-w-0 overflow-x-clip bg-background">
      <AdminHeader session={session} />
      <main id="main-content" tabIndex={-1} className="bm-admin-content"><Outlet /></main>
    </SidebarInset>
  </SidebarProvider>
}

export function ResidentLayout() {
  const session = useActiveSession()
  const path = useLocation({ select: (location) => location.pathname })
  if (!session) return <Navigate to="/auth/sign-in" replace />
  if (session.role !== 'ROLE_USER') return <Navigate to={homeFor(session.role)} replace />
  return <div className="bm-resident-shell">
    <a className="bm-skip" href="#main-content">Đến nội dung chính</a>
    <header className="bm-resident-header">
      <div className="bm-resident-header-inner">
        <Link to="/user/profile" aria-label="BlueMoon, trang chủ cư dân"><BlueMoonLogo /></Link>
        <nav className="bm-resident-desktop" aria-label="Điều hướng cư dân">
          {[...residentItems, residentRequests].map(({ href, label }) =>
            <Link key={href} to={href} aria-current={path === href ? 'page' : undefined}>{label}</Link>)}
        </nav>
        <div className="flex items-center gap-2"><ThemeToggle /><UserMenu session={session} /></div>
      </div>
    </header>
    <main id="main-content" tabIndex={-1} className="bm-resident-content"><Outlet /></main>
    <nav className="bm-resident-mobile" aria-label="Điều hướng cư dân">
      {residentItems.map(({ href, label, icon: Icon }) =>
        <Link key={href} to={href} aria-current={path === href ? 'page' : undefined}><Icon className="size-5" />{label}</Link>)}
    </nav>
  </div>
}
