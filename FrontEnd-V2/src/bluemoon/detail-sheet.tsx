import type { ReactNode } from 'react'
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle } from '@/components/ui/sheet'

export function DetailSheet({ title, description, open, onClose, children }: {
  title: string
  description: string
  open: boolean
  onClose: () => void
  children: ReactNode
}) {
  return <Sheet open={open} onOpenChange={(next) => { if (!next) onClose() }}>
    <SheetContent className="w-[min(100%,29rem)] gap-0 sm:max-w-none">
      <SheetHeader className="border-b p-5 pr-12">
        <SheetTitle>{title}</SheetTitle>
        <SheetDescription>{description}</SheetDescription>
      </SheetHeader>
      <div className="min-h-0 overflow-y-auto p-5">{children}</div>
    </SheetContent>
  </Sheet>
}
