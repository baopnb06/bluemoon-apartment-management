import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link } from '@tanstack/react-router'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Skeleton } from '@/components/ui/skeleton'
import { toast } from 'sonner'
import { errorMessage, transport } from './api-core'
import { ErrorState, PageHeader } from './page-state'
import { DetailSheet } from './detail-sheet'
import NotificationModal from './views/admin/user/NotifModal'
import { formatDay } from './utils/formatters'

type Notice = { id: string; title?: string; message: string; createdAt: string; read: boolean; linkHeader?: string; linkAPI?: string }
type Feed = { unreadNotifications: Notice[]; readNotifications: Notice[]; unreadCount: number }
const key = ['business', '/notifications/check']
const adminLinks = new Set(['/admin/apartment','/admin/households','/admin/residents','/admin/resident','/admin/bill','/admin/fee-campaigns','/admin/fee-statistics','/admin/parking','/admin/vehicles','/admin/utilities'])

export default function AdminNotifications() {
  const client = useQueryClient()
  const [composerOpen, setComposerOpen] = useState(false)
  const [selected, setSelected] = useState<Notice | null>(null)
  const notices = useQuery({ queryKey: key, queryFn: async ({ signal }) => (await transport.get<Feed>('/notifications/check', { signal })).data })
  const action = useMutation({
    mutationFn: ({ id, type }: { id?: string; type: 'all' | 'read' | 'delete' }) => {
      if (type === 'all') return transport.post('/notifications/mark-as-read')
      if (type === 'delete') return transport.delete(`/notifications/delete/${id}`)
      return transport.put(`/notifications/mark-as-read/${id}`)
    },
    onSuccess: () => client.invalidateQueries({ queryKey: key }),
    onError: (error) => toast.error(errorMessage(error)),
  })
  const items = [...(notices.data?.unreadNotifications ?? []), ...(notices.data?.readNotifications ?? [])]
  return <>
    <PageHeader title="Thông báo" description="Xem thông báo của tài khoản quản trị." />
    <Card className="bm-dashboard-panel">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <Badge variant="outline">{notices.data?.unreadCount ?? '—'} chưa đọc</Badge>
        <div className="flex flex-wrap gap-2">
          <Button variant="outline" size="sm" onClick={() => setComposerOpen(true)}>Gửi thông báo</Button>
          <Button size="sm" disabled={!notices.data?.unreadCount || action.isPending} onClick={() => action.mutate({ type: 'all' })}>Đánh dấu đã đọc tất cả</Button>
        </div>
      </div>
      {notices.isPending && <Skeleton className="h-20 w-full" />}
      {notices.isError && <ErrorState retry={() => { void notices.refetch() }} />}
      {notices.isSuccess && (items.length ? <ul className="divide-y">{items.map((notice) =>
        <li key={notice.id} className="flex flex-wrap items-start justify-between gap-3 py-4">
          <div className="min-w-0 flex-1 basis-56">
            <p className="mb-1 flex flex-wrap items-center gap-2 text-sm font-medium">{notice.title || 'Thông báo'}{!notice.read && <Badge>Mới</Badge>}</p>
            <p className="whitespace-pre-wrap text-sm wrap-anywhere">{notice.message}</p>
            <p className="mt-1 text-xs text-muted-foreground">{formatDay(notice.createdAt)}</p>
            {notice.linkAPI && adminLinks.has(notice.linkAPI) && <Link to={notice.linkAPI} className="bm-link text-sm">{notice.linkHeader || 'Mở nội dung'}</Link>}
          </div>
          <div className="flex gap-2">
            <Button size="sm" variant="ghost" onClick={() => setSelected(notice)}>Chi tiết</Button>
            {!notice.read && <Button size="sm" variant="outline" disabled={action.isPending} onClick={() => action.mutate({ id: notice.id, type: 'read' })}>Đánh dấu đã đọc</Button>}
            <Button size="sm" variant="ghost" disabled={action.isPending} onClick={() => action.mutate({ id: notice.id, type: 'delete' })}>Xóa</Button>
          </div>
        </li>
      )}</ul> : <p className="py-6 text-center text-sm text-muted-foreground">Chưa có thông báo.</p>)}
    </Card>
    <DetailSheet open={Boolean(selected)} onClose={() => setSelected(null)}
      title={selected?.title || 'Chi tiết thông báo'}
      description={selected ? formatDay(selected.createdAt) : 'Thông báo'}>
      <p className="whitespace-pre-wrap text-sm wrap-anywhere">{selected?.message}</p>
    </DetailSheet>
    <NotificationModal isOpen={composerOpen} onClose={() => setComposerOpen(false)} initialAccountIds={[]} />
  </>
}
