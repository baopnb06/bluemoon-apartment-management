import { readFileSync, appendFileSync, writeFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { pathToFileURL } from 'node:url'

const getJson = file => JSON.parse(readFileSync(file, 'utf8').replace(/^\uFEFF/, ''))
const config = getJson(process.env.BLUEMOON_QA_CONFIG)
const state = getJson(resolve(process.env.BLUEMOON_QA_CONFIG, '../fixture-state.json'))
const { chromium } = await import(pathToFileURL(resolve(process.env.BLUEMOON_QA_PLAYWRIGHT)).href)
const base = 'http://127.0.0.1:3301'
const backend = 'http://127.0.0.1:19090'
const out = resolve('docs/testing/final-system-qa/evidence')
const cases = resolve(out, 'frontend/browser-workflows.jsonl')
const traffic = resolve(out, 'performance/browser-traffic.jsonl')
const selected = process.env.BLUEMOON_QA_BROWSER_RESUME?.split(',') || []
const browser = await chromium.launch({
  executablePath: process.env.BLUEMOON_CHROME_PATH,
  headless: true,
})
if (!selected.length) {
  writeFileSync(cases, '')
  writeFileSync(traffic, '')
}
const redact = str => str.replace(/(demo-payments?\/)[A-Za-z0-9_-]+/g, '$1[redacted]')
const snap = async (page, name, extra = {}) => {
  const rel = 'screenshots/' + name + '.png'
  await page.screenshot({ path: resolve(out, rel), animations: 'disabled', ...extra })
  return 'evidence/' + rel
}
let io
function record(item) { appendFileSync(traffic, JSON.stringify({ test: io, ...item }) + '\n') }
async function context(width, height) {
  const ctx = await browser.newContext({ viewport: { width, height }, locale: 'vi-VN',
    permissions: ['clipboard-read', 'clipboard-write'] })
  const watch = page => {
    page.on('response', response => {
      if (!response.url().includes('/api/')) return
      const request = response.request()
      record({ method: request.method(), url: redact(new URL(response.url()).pathname),
        status: response.status(), msToHeaders: Math.round(request.timing().responseStart) })
    })
    page.on('requestfailed', req => {
      if (req.url().includes('/api/')) record({ failed: redact(new URL(req.url()).pathname), failure: req.failure()?.errorText })
    })
    page.on('pageerror', error => record({ pageError: redact(String(error.message).slice(0, 500)) }))
    page.on('console', message => {
      if (['warning','error'].includes(message.type())) record({ console: message.type(), text: redact(message.text().slice(0, 300)) })
    })
  }
  ctx.on('page', watch)
  const page = await ctx.newPage()
  page.setDefaultTimeout(4500)
  return { ctx, page }
}
async function go(page, path) {
  await page.goto(base + path, { waitUntil: 'domcontentloaded' })
}
async function login(page, who, navigate = true) {
  if (navigate) await go(page, '/auth/sign-in')
  await page.locator('#username').fill(who === 'admin' ? config.ADMIN_USERNAME : 'qa_resident_' + who)
  await page.locator('#password').fill(who === 'admin' ? config.ADMIN_PASSWORD : config.QA_RESIDENT_PASSWORD)
  const response = page.waitForResponse(r => r.url().endsWith('/api/auth/login') && r.request().method() === 'POST')
  await page.locator('button[type=submit]').click()
  const result = await response
  verify(result.ok(), 'Login HTTP ' + result.status())
  await page.waitForURL(u => !u.pathname.startsWith('/auth/'))
}
function verify(ok, actual, defect = '') {
  if (!ok) throw Object.assign(new Error(actual), { defect })
}
async function test(id, title, expected, run, ...dependencies) {
  if (selected.length && !selected.includes(id)) return
  io = id
  let result
  if (dependencies.some(value => !value)) result = { status: 'BLOCKED', actual: 'Prior fixture or workflow step unavailable' }
  else {
    try { result = { status: 'PASS', ...await run() } }
    catch (error) { result = { status: 'FAIL', actual: redact(error.message.split('\n')[0]), defect: error.defect || '' } }
  }
  console.log(id, result.status, result.actual)
  appendFileSync(cases, JSON.stringify({ id, title, expected, ...result }) + '\n')
}
async function bodyMetrics(page) {
  return page.evaluate(() => ({
    width: innerWidth, scrollWidth: document.documentElement.scrollWidth, height: innerHeight,
    headings: Array.from(document.querySelectorAll('h1')).map(node => node.innerText),
  }))
}
async function waitText(page, text) {
  await page.getByText(text).filter({ visible: true }).first().waitFor({ state: 'visible' })
}
const compact = value => value.length > 20 ? value.slice(0, 12) + '…' + value.slice(-6) : value
function invoiceRow(page, name) { return page.getByRole('row').filter({ hasText: compact(name) }) }
async function details(page, name) {
  const target = name ? invoiceRow(page, name).getByRole('button', { name: /^Xem \(/ }) :
    page.getByRole('button', { name: /^Xem \(/ }).first()
  await target.click()
  const dialog = page.getByRole('dialog')
  await dialog.getByRole('row').nth(1).waitFor()
  return dialog
}
async function apiSession(name, password) {
  const result = await fetch(backend + '/api/auth/login', { method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ name, password }) })
  verify(result.ok, 'Fixture login HTTP ' + result.status)
  return result.text()
}
async function api(token, method, path, data) {
  const result = await fetch(backend + path, { method, headers: { Authorization: 'Bearer ' + token,
    'Content-Type': 'application/json' }, body: data === undefined ? undefined : JSON.stringify(data) })
  const txt = await result.text()
  return { status: result.status, body: txt ? JSON.parse(txt) : null }
}
const admin = await context(1440, 900)
const user = await context(1440, 900)
const phone = await context(390, 844)
let adminReady, userReady, paymentUrl, paid, voluntaryReady, seenInvoice
let token
if (selected.length) {
  await login(user.page, '1')
  await login(phone.page, '1')
  userReady = true
  paid = state.invoiceA?.status === 'ISSUED'
}

await test('QA-21-UI-02', 'Vietnamese accessible names for password visibility', 'Show and hide password announce correctly accented Vietnamese', async () => {
  await go(admin.page, '/auth/sign-in')
  const toggle = admin.page.locator('form button[type=button]').first()
  await toggle.waitFor()
  const show = await toggle.locator('.sr-only').textContent()
  await toggle.click()
  const hide = await toggle.locator('.sr-only').textContent()
  const ok = show === 'Hiện mật khẩu' && hide === 'Ẩn mật khẩu'
  return { status: ok ? 'PASS' : 'FAIL', defect: ok ? '' : 'BUG-UI-002', actual: JSON.stringify({ show, hide }),
    evidence: [await snap(admin.page, 'v2-login-password-toggle')] }
})

await test('QA-24-UI-01', 'Production preview login and administrator dashboard', 'Login serves real API data from built FrontEnd-V2', async () => {
  await go(admin.page, '/auth/sign-in')
  const loginImage = await snap(admin.page, 'v2-login-1440')
  await login(admin.page, 'admin')
  await admin.page.waitForURL('**/admin/data-tables')
  await admin.page.getByRole('heading', { level: 1 }).first().waitFor()
  adminReady = true
  return { actual: 'Admin authenticated through production preview', evidence: [loginImage, await snap(admin.page, 'v2-admin-dashboard-1440')] }
})
for (const [w, h] of [[1920,1080],[1440,900],[1024,768],[390,844]]) {
  await test('QA-21-UI-' + w, 'Dashboard at ' + w + '×' + h, 'Dashboard renders with no page-level horizontal overflow', async () => {
    await admin.page.setViewportSize({ width: w, height: h })
    await admin.page.getByRole('heading', { level: 1 }).first().waitFor()
    const metrics = await bodyMetrics(admin.page)
    const file = await snap(admin.page, 'v2-dashboard-' + w)
    return { status: metrics.scrollWidth <= metrics.width ? 'PASS' : 'FAIL',
      actual: 'Viewport ' + metrics.width + 'px; document scroll width ' + metrics.scrollWidth + 'px',
      evidence: [file] }
  }, adminReady)
}
await admin.page.setViewportSize({ width: 1440, height: 900 })
for (const [i, path] of ['profile','apartment','households','residents','resident','bill','fee-campaigns','utilities','fee-statistics','vehicles','parking','notifications'].entries()) {
  await test('QA-25-UI-' + String(i + 1).padStart(2,'0'), 'Redesign navigation /admin/' + path, 'Admin route renders loaded page and does not redirect or show router failure', async () => {
    await go(admin.page, '/admin/' + path)
    const heading = admin.page.getByRole('heading', { level: 1 }).first()
    await heading.waitFor()
    const title = await heading.innerText()
    verify(new URL(admin.page.url()).pathname === '/admin/' + path && title.length > 0, 'Route did not finish')
    return { actual: title, evidence: ['apartment','bill','fee-statistics','parking'].includes(path) ? [await snap(admin.page, 'v2-admin-' + path)] : [] }
  }, adminReady)
}
await test('QA-20-UI-01', 'Resident sign-in and resident route guard', 'Resident reaches own portal and is redirected away from administrator route', async () => {
  await login(user.page, '1')
  userReady = true
  await go(user.page, '/admin/apartment')
  await user.page.waitForURL('**/user/profile')
  return { actual: 'Resident redirected to /user/profile', evidence: [await snap(user.page, 'v2-resident-home')] }
}, !!state.residents?.[0])
for (const [i,path] of ['profile-user','billing','requests'].entries()) {
  await test('QA-20-UI-0' + (i + 2), 'Resident navigation /user/' + path, 'The linked resident view renders its main heading', async () => {
    await go(user.page, '/user/' + path)
    const label = { 'profile-user': 'Hồ sơ cá nhân', billing: 'Danh sách thông báo của bạn',
      requests: 'Gửi yêu cầu / phản ánh' }[path]
    await waitText(user.page, label)
    return { actual: label, evidence: [await snap(user.page, 'v2-resident-' + path)] }
  }, userReady)
}
await test('QA-14-UI-01', 'Issued invoice visible and line items open', 'Invoice label and detail dialog show all expected line items with the stored total', async () => {
  await go(user.page, '/user/payment')
  const one = invoiceRow(user.page, state.invoiceA.invoiceNumber)
  await one.getByRole('button', { name: /^Xem \(/ }).waitFor({ timeout: 8000 })
  seenInvoice = true
  const dialog = await details(user.page, state.invoiceA.invoiceNumber)
  const count = (await dialog.getByRole('row').count()) - 1
  verify(count === state.invoiceA.bills.length, 'Invoice line count mismatch', 'BUG-INV-001')
  const text = await dialog.innerText()
  const expectedAmount = new Intl.NumberFormat('vi-VN').format(Number(state.invoiceA.totalAmount))
  verify(text.includes(expectedAmount), 'Invoice amount did not render', 'BUG-INV-001')
  const screenshot = await snap(user.page, 'v2-invoice-detail')
  await user.page.keyboard.press('Escape')
  return { actual: count + ' lines rendered with total ' + expectedAmount + ' VND', evidence: [screenshot] }
}, userReady && state.invoiceA?.status === 'ISSUED')
await test('QA-14-UI-02', 'No duplicate invoice card and table', 'Only the table or card renders at each viewport and one detail action is visible', async () => {
  const reports = []
  const screenshots = []
  for (const [width, height] of [[1920,1080],[1440,900],[1024,768],[390,844]]) {
    await user.page.setViewportSize({ width, height })
    const table = await user.page.locator('.bm-billing-table:visible').count()
    const cards = await user.page.locator('.bm-billing-cards:visible').count()
    reports.push({ width, table, cards, ...(await bodyMetrics(user.page)) })
    screenshots.push(await snap(user.page, 'v2-invoices-' + width))
  }
  await user.page.setViewportSize({ width: 1440, height: 900 })
  const good = reports.every(x => x.table + x.cards === 1 && x.scrollWidth <= x.width)
  return { status: good ? 'PASS' : 'FAIL', defect: good ? '' : 'BUG-UI-001',
    actual: JSON.stringify(reports), evidence: screenshots }
}, seenInvoice)
await test('QA-15-UI-01', 'Generate invoice QR and validate target and amount', 'QR is generated for the issued invoice and opens the local confirmation URL', async () => {
  const [reply] = await Promise.all([
    user.page.waitForResponse(r => r.url().endsWith('/invoices/' + state.invoiceA.id + '/qr')),
    invoiceRow(user.page, state.invoiceA.invoiceNumber).getByRole('button', { name: 'Thanh toán QR' }).click(),
  ])
  const qr = await reply.json()
  verify(reply.ok() && qr.mode === 'DEMO' && Number(qr.amount) === Number(state.invoiceA.totalAmount),
    'QR mode or amount mismatch')
  const url = new URL(qr.paymentUrl)
  verify(url.origin === base && /^\/demo-payment\/[A-Za-z0-9_-]{43}$/.test(url.pathname), 'Invalid QR confirmation target')
  const link = user.page.getByRole('link', { name: 'Mở thanh toán mô phỏng' })
  await link.waitFor()
  verify((await link.getAttribute('href')) === url.href, 'UI link differs from API')
  paymentUrl = url.href
  token = url.pathname.split('/').at(-1)
  return { actual: 'Loopback confirmation URL, amount ' + qr.amount + ' VND and image rendered',
    evidence: [await snap(user.page, 'v2-qr-modal', { mask: [user.page.getByAltText('Mã QR mở thanh toán mô phỏng')] })] }
}, seenInvoice)
await test('QA-02-UI-01', 'QR confirmation restricted to invoice owner', 'Another authenticated household is denied preview and cannot see the confirmation action', async () => {
  const other = await context(390,844)
  try {
    await login(other.page, '2')
    const response = other.page.waitForResponse(x => x.url().endsWith('/demo-payments/' + token))
    await other.page.goto(paymentUrl, { waitUntil: 'domcontentloaded' })
    const result = await response
    verify([403,404].includes(result.status()), 'Cross-household QR preview HTTP ' + result.status(), 'BUG-SEC-001')
    verify(!(await other.page.getByRole('button', { name: 'Xác nhận chuyển tiền' }).isVisible()), 'Other household could confirm', 'BUG-SEC-001')
    return { actual: 'Another household received HTTP ' + result.status(), evidence: [await snap(other.page, 'v2-qr-other-household')] }
  } finally { await other.ctx.close() }
}, !!paymentUrl)
await test('QA-15-UI-02', 'Authenticate on mobile and confirm QR simulation', 'Sign-in redirect returns to the correct QR screen and confirmation records the receipt', async () => {
  await phone.page.goto(paymentUrl, { waitUntil: 'domcontentloaded' })
  await phone.page.waitForURL('**/auth/sign-in*')
  await login(phone.page, '1', false)
  const button = phone.page.getByRole('button', { name: 'Xác nhận chuyển tiền' })
  await button.waitFor()
  const before = await snap(phone.page, 'v2-qr-phone-confirmation')
  const response = phone.page.waitForResponse(r => r.url().endsWith('/demo-payments/' + token) && r.request().method() === 'POST')
  await button.click()
  const success = await response
  verify(success.ok(), 'QR confirmation HTTP ' + success.status())
  await waitText(phone.page, 'Kết quả thanh toán')
  paid = true
  return { actual: 'Resident authenticated in a separate 390 px context and received the simulated receipt',
    evidence: [before, await snap(phone.page, 'v2-qr-phone-receipt')] }
}, !!paymentUrl)
await test('QA-15-UI-03', 'QR polling updates desktop payment state', 'Desktop polling closes QR modal and displays the paid invoice', async () => {
  const row = invoiceRow(user.page, state.invoiceA.invoiceNumber)
  await row.getByText('Đã thanh toán', { exact: true }).waitFor({ timeout: 17000 })
  verify(!(await row.getByRole('button', { name: 'Thanh toán QR' }).isVisible()), 'Paid invoice still offered QR')
  return { actual: 'Open desktop page displayed paid invoice after polling', evidence: [await snap(user.page, 'v2-invoice-paid')] }
}, paid)
await test('QA-15-UI-04', 'Repeat QR confirmation and compare persisted payment', 'Replay is rejected or returns the same receipt without an additional payment', async () => {
  const auth = await apiSession('qa_resident_1', config.QA_RESIDENT_PASSWORD)
  const replay = await api(auth, 'POST', '/api/user/billing/demo-payments/' + token)
  verify([200,409,410].includes(replay.status), 'Unexpected replay HTTP ' + replay.status)
  const history = await api(auth, 'GET', '/api/user/billing/payments')
  const count = history.body.filter(p => String(p.invoiceId) === String(state.invoiceA.id)).length
  verify(count === 1, 'Expected exactly one confirmed payment, found ' + count, 'BUG-PAY-001')
  return { actual: 'Repeat confirmation HTTP ' + replay.status + '; exactly one payment for invoice' }
}, paid)
await test('QA-16-UI-01', 'Discover open voluntary campaigns on resident mobile', 'The three open foundational funds display contribution actions without enrollment', async () => {
  await go(phone.page, '/user/payment')
  await phone.page.getByRole('tab', { name: /^Đóng góp tự nguyện/ }).click()
  for (const fund of state.funds) await waitText(phone.page, 'QA ' + fund.type)
  const count = await phone.page.getByRole('button', { name: 'Đóng góp qua QR Demo' }).count()
  verify(count === 3, 'Expected three contribution actions, found ' + count)
  voluntaryReady = true
  return { actual: 'All three funds and contribution actions visible', evidence: [await snap(phone.page, 'v2-mobile-funds')] }
}, paid && state.funds?.length === 3)
await test('QA-16-UI-02', 'Submit voluntary amount and confirm QR contribution', 'Resident enters 25,000 VND and receives simulated contribution receipt', async () => {
  await phone.page.getByRole('button', { name: 'Đóng góp qua QR Demo' }).first().click()
  const dialog = phone.page.getByRole('dialog')
  await dialog.locator('input').fill('25000')
  await dialog.getByRole('button', { name: /tạo mã|tạo QR|tiếp tục/i }).click()
  const link = phone.page.getByRole('link', { name: 'Mở thanh toán mô phỏng' })
  await link.waitFor()
  await phone.page.goto(await link.getAttribute('href'))
  await phone.page.getByRole('button', { name: 'Xác nhận đóng góp mô phỏng' }).click()
  await waitText(phone.page, 'Đã ghi nhận đóng góp')
  return { actual: 'Voluntary contribution receipt rendered', evidence: [await snap(phone.page, 'v2-voluntary-receipt')] }
}, voluntaryReady)
await test('QA-14-UI-03', 'Invoice issuance while resident billing is open', 'Newly issued invoice becomes visible in the open view, then compare explicit refresh', async () => {
  await go(user.page, '/user/payment')
  await user.page.getByRole('tab', { name: /^Hóa đơn/ }).waitFor()
  const auth = await apiSession(config.ADMIN_USERNAME, config.ADMIN_PASSWORD)
  const draft = await api(auth, 'POST', '/api/admin/invoices', {
    householdId: state.households[0].id, apartmentId: state.apts[0].id, billIds: [state.adHoc[0].id],
    idempotencyKey: 'qa-late-issue',
  })
  verify(draft.status === 200, 'Could not create independent issuance fixture, HTTP ' + draft.status)
  const issued = await api(auth, 'POST', '/api/admin/invoices/' + draft.body.id + '/issue')
  verify(issued.status === 200, 'Could not issue independent fixture, HTTP ' + issued.status)
  const row = invoiceRow(user.page, draft.body.invoiceNumber)
  let automatic
  try { await row.waitFor({ timeout: 7000 }); automatic = true } catch { automatic = false }
  const before = await snap(user.page, 'v2-billing-after-issue-before-refresh')
  await user.page.getByRole('button', { name: 'Làm mới' }).click()
  await row.waitFor()
  return { status: automatic ? 'PASS' : 'FAIL', defect: automatic ? '' : 'BUG-INV-002',
    actual: (automatic ? 'Invoice appeared automatically' : 'Invoice was absent in the open view for 7 seconds after issue') +
      '; explicit refresh displayed ' + issued.body.invoiceNumber,
    evidence: [before, await snap(user.page, 'v2-billing-after-manual-refresh')] }
}, paid && !!state.adHoc?.[0] && state.foundationBills?.length === 7)
await test('QA-21-UI-01', 'Resident invoice close by keyboard and session logout', 'Escape dismisses the detail dialog and direct navigation after logout returns to login', async () => {
  await go(user.page, '/user/payment')
  await details(user.page)
  await user.page.keyboard.press('Escape')
  await user.page.getByRole('dialog').waitFor({ state: 'hidden' })
  const menu = user.page.locator('button[aria-haspopup=menu]').last()
  await menu.click()
  await user.page.getByRole('menuitem', { name: 'Đăng xuất' }).click()
  await user.page.waitForURL('**/auth/sign-in')
  await go(user.page, '/user/payment')
  await user.page.waitForURL('**/auth/sign-in*')
  return { actual: 'Dialog closed by Escape and protected billing redirected after logout' }
}, seenInvoice)
await browser.close()
