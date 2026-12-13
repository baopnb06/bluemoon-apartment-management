import { Building2, Moon } from 'lucide-react'

export function BlueMoonLogo({ compact = false }: { compact?: boolean }) {
  return <span className="inline-flex shrink-0 items-center gap-2.5 whitespace-nowrap">
    <span className="relative grid size-9 place-items-center rounded-xl bg-blue-600 text-white" aria-hidden="true">
      <Moon className="absolute top-1.5 left-1.5 size-5 fill-blue-300 stroke-blue-300" />
      <Building2 className="absolute right-1.5 bottom-1.5 size-[17px] stroke-[2.2]" />
    </span>
    {!compact && <span className="text-[19px] font-semibold tracking-tight">BlueMoon</span>}
  </span>
}
