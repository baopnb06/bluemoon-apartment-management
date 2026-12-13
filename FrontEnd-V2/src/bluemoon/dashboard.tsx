import { useQuery } from '@tanstack/react-query'
import { Link } from '@tanstack/react-router'
import { ArrowRight, Banknote, Bell, Building2, CalendarClock, ChartNoAxesColumn, House, Plus, ReceiptText, Users, Wallet } from 'lucide-react'
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { Card } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { transport } from './api-core'
import { ErrorState, PageHeader } from './page-state'
import { formatDay, formatPeriod, formatVnd } from './utils/formatters'

const formatCount = new Intl.NumberFormat('vi-VN')

type ApartmentTotals = { totalElements: number; statusTotals: { vacant: number; occupied: number; rent: number } }
type ResidenceTotals = { asOfDate: string; activeHouseholds: number; distinctActiveResidents: number; temporaryStayCount: number; temporaryAbsenceCount: number }
type FeeTotals = { totalReceivable: string; verifiedCollected: string; mandatoryDebt: string; rows: Array<{ billingMonth: string; collected: string }> }
type BillingOverview = {
  invoices: Array<{ id: string; invoiceNumber: string; dueDate: string; totalAmount: string; status: string }>
  households: Array<{ householdId: string; apartmentNumber: string }>
  unreadNotificationCount: number
}
type DueBill = { id: string; apartmentNumber: string; householdCode: string; description: string; dueDate?: string; status: string; amountDue: string; campaignId?: string; feeTypeCode: string }

function useBusinessQuery<T>(path: string, params?: Record<string, string | number>) {
  return useQuery({
    queryKey: ['business', path, params],
    queryFn: async ({ signal }) => (await transport.get<T>(path, { params, signal })).data,
  })
}

function StatCard({ label, value, icon: Icon, pending, caption }: {
  label: string; value?: string | number; icon: typeof Building2; pending?: boolean; caption?: string
}) {
  return <Card className="bm-metric">
    <div className="flex items-start justify-between gap-2">
      <p className="text-sm font-medium text-muted-foreground">{label}</p>
      <span className="bm-metric-icon"><Icon className="size-4" aria-hidden="true" /></span>
    </div>
    {pending ? <Skeleton className="h-8 w-24" /> :
      <p className="text-[clamp(1.15rem,2vw,1.85rem)] leading-tight font-semibold tracking-tight tabular-nums">
        {typeof value === 'number' ? formatCount.format(value) : value ?? '—'}
      </p>}
    {caption && <p className="text-xs leading-relaxed text-muted-foreground">{caption}</p>}
  </Card>
}

function SectionTitle({ title, description }: { title: string; description?: string }) {
  return <div>
    <h2 className="text-base font-semibold">{title}</h2>
    {description && <p className="mt-1 text-xs leading-relaxed text-muted-foreground">{description}</p>}
  </div>
}

export function AdminDashboard() {
  const apartments = useBusinessQuery<ApartmentTotals>('/admin/apartments', { size: 1 })
  const residents = useBusinessQuery<ResidenceTotals>('/admin/resident-statistics')
  const fees = useBusinessQuery<FeeTotals>('/admin/fee-statistics')
  const requests = useBusinessQuery<{ totalElements: number }>('/admin/resident-requests', { size: 1, status: 'PENDING' })
  const unpaid = useBusinessQuery<DueBill[]>('/admin/bills', { status: 'UNPAID' })
  const feeTypes = useBusinessQuery<Array<{ code: string }>>('/admin/fee-types', { obligation: 'VOLUNTARY' })
  const queries = [apartments, residents, fees, requests, unpaid, feeTypes]
  const chartTotals = new Map<string, bigint>()
  for (const row of fees.data?.rows ?? []) {
    if (row.billingMonth) chartTotals.set(row.billingMonth, (chartTotals.get(row.billingMonth) ?? 0n) + BigInt(row.collected))
  }
  const periods = [...chartTotals].sort(([a], [b]) => a.localeCompare(b)).slice(-6)
  const chart = periods.map(([period, amount]) => ({ period: formatPeriod(period), amount: Number(amount), amountText: formatVnd(amount) }))
  const totals = apartments.data?.statusTotals
  const today = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Ho_Chi_Minh' }).format()
  const nextWeek = new Date(Date.parse(today + 'T00:00:00Z') + 7 * 86400000).toISOString().slice(0, 10)
  const voluntaryCodes = new Set(feeTypes.data?.map((item) => item.code))
  const due = feeTypes.data && unpaid.data ? unpaid.data.filter((bill) => bill.campaignId && !voluntaryCodes.has(bill.feeTypeCode) && bill.dueDate && bill.dueDate <= nextWeek && BigInt(bill.amountDue ?? 0) > 0n)
    .sort((a, b) => (a.dueDate ?? '').localeCompare(b.dueDate ?? '')).slice(0, 5) : []
  return <>
    <div className="flex flex-wrap items-start justify-between gap-3">
      <PageHeader title="Tổng quan" description="Theo dõi cư trú, thu phí và công nợ tại BlueMoon." />
      <Button asChild variant="outline"><Link to="/admin/fee-statistics"><ChartNoAxesColumn />Báo cáo tài chính</Link></Button>
    </div>
    <div className="space-y-5">
      {queries.some((query) => query.isError) && <ErrorState retry={() => { for (const query of queries) if (query.isError) void query.refetch() }} />}
      <div className="grid grid-cols-2 gap-3 xl:grid-cols-3 xl:gap-4">
        <StatCard label="Tổng số căn hộ" icon={Building2} value={apartments.data?.totalElements} pending={apartments.isPending} />
        <StatCard label="Hộ đang hoạt động" icon={House} value={residents.data?.activeHouseholds} pending={residents.isPending} />
        <StatCard label="Cư dân đang cư trú" icon={Users} value={residents.data?.distinctActiveResidents} pending={residents.isPending} />
        <StatCard label="Phải thu bắt buộc" icon={Wallet} value={fees.data && formatVnd(fees.data.totalReceivable)} pending={fees.isPending} />
        <StatCard label="Thực thu đã đối soát" icon={Banknote} value={fees.data && formatVnd(fees.data.verifiedCollected)} pending={fees.isPending} />
        <StatCard label="Công nợ bắt buộc" icon={ReceiptText} value={fees.data && formatVnd(fees.data.mandatoryDebt)} pending={fees.isPending} />
      </div>
      <div className="flex flex-wrap gap-2" aria-label="Thao tác nhanh">
        <Button asChild size="sm" variant="outline"><Link to="/admin/apartment" search={{ action: 'create' }}><Plus />Thêm căn hộ</Link></Button>
        <Button asChild size="sm" variant="outline"><Link to="/admin/residents" search={{ action: 'create' }}><Plus />Thêm nhân khẩu</Link></Button>
        <Button asChild size="sm" variant="outline"><Link to="/admin/bill" search={{ action: 'create' }}><Plus />Tạo khoản thu</Link></Button>
        <Button asChild size="sm" variant="outline"><Link to="/admin/bill" search={{ tab: 'invoices', action: 'create' }}><Plus />Tạo hóa đơn</Link></Button>
        <Button asChild size="sm" variant="outline"><Link to="/admin/bill" search={{ tab: 'payments' }}><Banknote />Ghi nhận thanh toán</Link></Button>
      </div>
      <div className="grid min-w-0 gap-4 xl:grid-cols-[minmax(0,1.7fr)_minmax(0,1fr)]">
        <Card className="bm-dashboard-panel min-w-0">
          <SectionTitle title="Thực thu theo kỳ" description="Số tiền đã đối soát, theo kỳ lập khoản thu." />
          {fees.isPending ? <Skeleton className="h-52 w-full" /> : chart.length ?
            <div className="h-56 min-w-0" role="img" aria-label={chart.map((item) => item.period + ' ' + item.amountText).join(', ')}>
              <ResponsiveContainer width="100%" height="100%" initialDimension={{ width: 420, height: 224 }}>
                <BarChart data={chart} margin={{ top: 10, bottom: 0, right: 0, left: -6 }}>
                  <CartesianGrid vertical={false} stroke="var(--border)" />
                  <XAxis dataKey="period" tickLine={false} axisLine={false} tick={{ fill: 'var(--muted-foreground)', fontSize: 11 }} />
                  <YAxis tickLine={false} axisLine={false} tick={{ fill: 'var(--muted-foreground)', fontSize: 11 }}
                    tickFormatter={(value: number) => new Intl.NumberFormat('vi-VN', { notation: 'compact' }).format(value)} />
                  <Tooltip cursor={{ fill: 'var(--muted)' }} formatter={(_value, _name, item) => [item.payload?.amountText, 'Thực thu']}
                    contentStyle={{ background: 'var(--card)', border: '1px solid var(--border)', borderRadius: 10, color: 'var(--foreground)' }} />
                  <Bar isAnimationActive={false} dataKey="amount" fill="var(--primary)" radius={[5, 5, 0, 0]} maxBarSize={46} />
                </BarChart>
              </ResponsiveContainer>
            </div> : <div className="bm-dashboard-empty"><ChartNoAxesColumn className="size-6" />{fees.isError ? 'Chưa tải được dữ liệu thu phí.' : 'Chưa có dữ liệu thu phí.'}</div>}
        </Card>
        <Card className="bm-dashboard-panel">
          <SectionTitle title="Tình trạng cư trú" description={residents.data && `Tính đến ${formatDay(residents.data.asOfDate)}`} />
          <dl className="divide-y text-sm">
            {[
              ['Căn đang ở', totals?.occupied], ['Căn cho thuê', totals?.rent], ['Căn trống', totals?.vacant],
              ['Đang tạm trú', residents.data?.temporaryStayCount], ['Đang tạm vắng', residents.data?.temporaryAbsenceCount],
            ].map(([label, value]) => <div key={label} className="flex items-center justify-between gap-2 py-2.5">
              <dt className="text-muted-foreground">{label}</dt><dd className="font-semibold tabular-nums">{value ?? '—'}</dd>
            </div>)}
          </dl>
          <Link to="/admin/residents" className="bm-link inline-flex items-center gap-2 text-sm font-medium">Xem nhân khẩu và cư trú <ArrowRight className="size-4" /></Link>
        </Card>
      </div>
      <div className="grid gap-4 xl:grid-cols-[minmax(0,1.7fr)_minmax(0,1fr)]">
        <Card className="bm-dashboard-panel">
          <SectionTitle title="Khoản thu cần theo dõi" description="Khoản bắt buộc đã quá hạn hoặc đến hạn trong 7 ngày." />
          {due.length ? <ul className="divide-y text-sm">{due.map((bill) => <li key={bill.id} className="flex flex-wrap justify-between gap-2 py-3">
            <span><strong className="block">{bill.apartmentNumber} · {bill.householdCode}</strong><span className="text-muted-foreground">{bill.description}</span></span>
            <span className="tabular-nums"><strong className="block">{formatVnd(bill.amountDue)}</strong>{formatDay(bill.dueDate)}</span>
          </li>)}</ul> : <p className="text-sm text-muted-foreground">{unpaid.isPending || feeTypes.isPending ? 'Đang tải khoản thu…' : unpaid.isError || feeTypes.isError ? 'Chưa tải được khoản thu.' : 'Chưa có khoản thu phù hợp.'}</p>}
        </Card>
        <Card className="bm-dashboard-panel">
          <SectionTitle title="Yêu cầu cư dân" />
          <div className="flex items-center gap-3"><span className="bm-metric-icon"><CalendarClock className="size-4" /></span>
            <p className="text-sm"><strong className="text-lg tabular-nums">{requests.data?.totalElements ?? '—'}</strong> <span className="text-muted-foreground">đang chờ xử lý</span></p>
          </div>
          <Link to="/admin/residents" search={{ tab: 'requests' }} className="bm-link inline-flex items-center gap-2 text-sm font-medium">Mở yêu cầu và phản ánh <ArrowRight className="size-4" /></Link>
        </Card>
      </div>
    </div>
  </>
}

export function ResidentDashboard() {
  const overview = useBusinessQuery<BillingOverview>('/user/billing/overview')
  const invoices = overview.data?.invoices.filter((invoice) => invoice.status === 'ISSUED') ?? []
  const due = invoices.reduce((sum, invoice) => sum + BigInt(invoice.totalAmount ?? 0), 0n)
  const next = [...invoices].filter((invoice) => invoice.dueDate).sort((a, b) => a.dueDate.localeCompare(b.dueDate))[0]
  return <div className="space-y-4">
    <div className="bm-resident-welcome">
      <PageHeader title="Trang chủ cư dân" description={overview.data?.households.length ? overview.data.households.map((item) => `Căn ${item.apartmentNumber}`).join(' · ') : 'Cổng dịch vụ cư dân BlueMoon'} />
      <p className="text-sm text-blue-100">Hóa đơn đã phát hành cần thanh toán</p>
      {overview.isPending ? <Skeleton className="mt-2 h-9 w-32 bg-white/20" /> : <p className="mt-2 text-3xl font-semibold tracking-tight tabular-nums">{overview.data ? formatVnd(due) : '—'}</p>}
      {next && <p className="mt-2 text-sm text-blue-100">Hạn gần nhất {formatDay(next.dueDate)}</p>}
      <Button asChild variant="secondary" className="mt-5"><Link to="/user/payment">Xem thanh toán <ArrowRight /></Link></Button>
    </div>
    {overview.isError && <ErrorState retry={() => { void overview.refetch() }} />}
    <div className="grid gap-3 sm:grid-cols-2">
      <StatCard label="Hóa đơn cần thanh toán" icon={ReceiptText} value={overview.data && invoices.length} pending={overview.isPending} />
      <StatCard label="Thông báo chưa đọc" icon={Bell} value={overview.data?.unreadNotificationCount} pending={overview.isPending} />
    </div>
    <div className="grid gap-3 sm:grid-cols-2">
      <Button asChild variant="outline" className="justify-between"><Link to="/user/requests">Yêu cầu và phản ánh <ArrowRight /></Link></Button>
      <Button asChild variant="outline" className="justify-between"><Link to="/user/profile-user">Thông tin cá nhân và căn hộ <ArrowRight /></Link></Button>
    </div>
  </div>
}
