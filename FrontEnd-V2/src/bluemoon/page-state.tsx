import { CircleAlert } from 'lucide-react'
import { Button } from '@/components/ui/button'

export function PageHeader({ title, description }: { title: string; description?: string }) {
  return <div className="mb-6">
    <h1 className="text-[1.7rem] leading-tight font-semibold tracking-tight sm:text-[2rem]">{title}</h1>
    {description && <p className="mt-1.5 text-sm leading-relaxed text-muted-foreground">{description}</p>}
  </div>
}

export function ErrorState({ retry }: { retry: () => void }) {
  return <div role="alert" className="bm-alert bm-tone-error justify-between">
    <span className="flex items-center gap-2"><CircleAlert className="size-4 shrink-0" />Có dữ liệu chưa tải được.</span>
    <Button size="sm" variant="outline" onClick={retry}>Thử lại</Button>
  </div>
}

