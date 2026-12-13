import { useMutation } from '@tanstack/react-query'
import { Navigate, Link, useSearch } from '@tanstack/react-router'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { ArrowRight, LoaderCircle } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { PasswordInput } from '@/components/password-input'
import { transport, errorMessage } from './api-core'
import { homeFor, readSession, setSession } from './session'
import AuthFrame from './auth-frame'

const schema = z.object({
  name: z.string().trim().min(1, 'Nhập tên đăng nhập.'),
  password: z.string().min(1, 'Nhập mật khẩu.'),
})

export default function Login() {
  const { demoToken } = useSearch({ strict: false }) as { demoToken?: string }
  const demo = typeof demoToken === 'string' && /^[A-Za-z0-9_-]{43}$/.test(demoToken) ? demoToken : null
  const form = useForm<z.infer<typeof schema>>({ resolver: zodResolver(schema) })
  const mutation = useMutation({
    mutationFn: async (values: z.infer<typeof schema>) => {
      const { data } = await transport.post<string | { token: string }>('/auth/login', values)
      const token = typeof data === 'string' ? data : data.token
      if (!readSession(token)) throw new Error('Phiên đăng nhập không hợp lệ.')
      setSession(token)
      return token
    },
  })
  const session = readSession()
  if (session) {
    if (session.role === 'ROLE_USER' && demo) return <Navigate to="/demo-payment/$token" params={{ token: demo }} replace />
    return <Navigate to={homeFor(session.role)} replace />
  }
  return <AuthFrame>
    <h1 className="text-[2rem] leading-tight font-semibold tracking-tight">Đăng nhập</h1>
    <p className="mt-2 mb-8 text-sm leading-relaxed text-muted-foreground">Nhập thông tin tài khoản để truy cập BlueMoon.</p>
    <form noValidate className="grid gap-5" onSubmit={form.handleSubmit((values) => mutation.mutate(values))}>
      <div className="grid gap-2">
        <Label htmlFor="username">Tên đăng nhập</Label>
        <Input id="username" className="h-11" autoComplete="username" maxLength={255}
          aria-invalid={Boolean(form.formState.errors.name)} {...form.register('name')} />
        {form.formState.errors.name && <p role="alert" className="text-sm text-destructive">{form.formState.errors.name.message}</p>}
      </div>
      <div className="grid gap-2">
        <div className="flex items-center justify-between gap-2">
          <Label htmlFor="password">Mật khẩu</Label>
          <Link to="/auth/forgot-password" className="bm-link text-sm">Quên mật khẩu?</Link>
        </div>
        <PasswordInput id="password" autoComplete="current-password" visibilityLabels={{ hide: '?n m?t kh?u', show: 'Hi?n m?t kh?u' }}
          className="[&_input]:h-11 [&_input]:pr-10" aria-invalid={Boolean(form.formState.errors.password)} {...form.register('password')} />
        {form.formState.errors.password && <p role="alert" className="text-sm text-destructive">{form.formState.errors.password.message}</p>}
      </div>
      {mutation.isError && <p role="alert" className="bm-alert bm-tone-error">
        {mutation.error && 'status' in mutation.error && mutation.error.status === 401
          ? 'Tên đăng nhập hoặc mật khẩu không đúng.'
          : errorMessage(mutation.error, 'Không thể đăng nhập. Vui lòng thử lại.')}
      </p>}
      <Button type="submit" size="lg" disabled={mutation.isPending} className="mt-1 h-11">
        {mutation.isPending ? <LoaderCircle className="animate-spin" /> : <ArrowRight />}
        {mutation.isPending ? 'Đang đăng nhập…' : 'Đăng nhập'}
      </Button>
    </form>
    <p className="mt-8 border-t pt-6 text-sm text-muted-foreground">
      Cư dân chưa có tài khoản? <Link className="bm-link font-semibold" to="/auth/sign-up">Đăng ký</Link>
    </p>
  </AuthFrame>
}
