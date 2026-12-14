import { readFileSync, writeFileSync, appendFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { pathToFileURL } from 'node:url'

const config = JSON.parse(readFileSync(process.env.BLUEMOON_QA_CONFIG, 'utf8').replace(/^\uFEFF/, ''))
const { chromium } = await import(pathToFileURL(resolve(process.env.BLUEMOON_QA_PLAYWRIGHT)).href)
const browser = await chromium.launch({ executablePath: process.env.BLUEMOON_CHROME_PATH, headless: true })
const directory = resolve('docs/testing/final-system-qa/evidence')
const ledger = resolve(directory, 'frontend/browser-comparison.jsonl')
const selected = process.env.BLUEMOON_QA_COMPARE_RESUME === 'true'
if (!selected) writeFileSync(ledger, '')
const base = ['http://127.0.0.1:3300', 'http://127.0.0.1:3301']
async function fresh() {
  const context = await browser.newContext({ viewport: { width: 1440, height: 900 }, permissions: ['clipboard-read','clipboard-write'] })
  await context.route(/^https?:\/\//, route => new URL(route.request().url()).hostname === '127.0.0.1'
    ? route.continue() : route.abort())
  return context
}
const legacy = await (await fresh()).newPage()
const modern = await (await fresh()).newPage()
const resident = await (await fresh()).newPage()
for (const page of [legacy, modern, resident]) page.setDefaultTimeout(5500)
async function test(id, title, expected, run, ready = true) {
  if (selected && !id.startsWith('QA-25-UI-V1-') && id !== 'QA-19-UI-01') return
  let result
  if (!ready) result = { status: 'BLOCKED', actual: 'Required earlier sign-in failed' }
  else {
    try { result = { status: 'PASS', ...await run() } }
    catch (error) { result = { status: 'FAIL', actual: error.message.split('\n')[0] } }
  }
  console.log(id, result.status, result.actual)
  appendFileSync(ledger, JSON.stringify({ id, title, expected, ...result }) + '\n')
}
function verify(ok, reason) { if (!ok) throw new Error(reason) }
async function screenshot(page, name) {
  const path = 'screenshots/' + name + '.png'
  await page.screenshot({ path: resolve(directory, path), animations: 'disabled' })
  return 'evidence/' + path
}
async function clickResponse(page, button, pathname) {
  const [response] = await Promise.all([
    page.waitForResponse(r => new URL(r.url()).pathname === pathname && r.request().method() === 'POST'),
    button.click(),
  ])
  return response
}
async function login(page, version, admin = true) {
  await page.goto(base[version] + '/auth/sign-in', { waitUntil: 'commit', timeout: 16000 })
  await page.locator('input[autocomplete=username]').waitFor({ timeout: 16000 })
  await page.locator('input[autocomplete=username]').fill(admin ? config.ADMIN_USERNAME : 'qa_resident_1')
  await page.locator('input[autocomplete=current-password]').fill(admin ? config.ADMIN_PASSWORD : config.QA_RESIDENT_PASSWORD)
  const r = await clickResponse(page, page.getByRole('button', { name: 'Đăng nhập', exact: true }), '/api/auth/login')
  verify(r.ok(), 'Login HTTP ' + r.status())
  await page.waitForURL(u => u.pathname.startsWith(admin ? '/admin' : '/user'))
}
let legacyUp = false, modernUp = false, residentUp = false
await test('QA-25-UI-V1-01', 'Original production build administrator login', 'Original app authenticates and renders administrator shell', async () => {
  await login(legacy, 0)
  legacyUp = true
  return { actual: 'Original admin logged in and loaded ' + new URL(legacy.url()).pathname, evidence: [await screenshot(legacy, 'v1-admin-home')] }
})
for (const [i, [route, endpoint]] of [
  ['apartment','/api/admin/apartments'], ['households','/api/admin/households'],
  ['residents','/api/admin/residents'], ['resident','/api/admin/users'], ['bill','/api/admin/bills'],
  ['vehicles','/api/admin/vehicles'], ['parking','/api/admin/parking-lots'], ['utilities','/api/admin/utilities'],
  ['fee-campaigns','/api/admin/fee-campaigns'], ['fee-statistics','/api/admin/fee-statistics'],
].entries()) {
  await test('QA-25-UI-V1-' + (i + 2), 'Original route /admin/' + route, 'Original screen reaches its documented business endpoint', async () => {
    const [result] = await Promise.all([
      legacy.waitForResponse(r => new URL(r.url()).pathname === endpoint && r.request().method() === 'GET', { timeout: 6500 }),
      legacy.goto(base[0] + '/admin/' + route, { waitUntil: 'commit' }),
    ])
    verify(result.ok(), endpoint + ' HTTP ' + result.status())
    return { actual: 'GET ' + endpoint + ' returned ' + result.status(),
      evidence: ['apartment','bill','fee-statistics'].includes(route) ? [await screenshot(legacy, 'v1-admin-' + route)] : [] }
  }, legacyUp)
}
await test('QA-25-UI-V1-12', 'Original resident billing loads against the same backend', 'Original resident signs in and retrieves the same test household billing', async () => {
  const v1resident = await (await fresh()).newPage()
  await login(v1resident, 0, false)
  const [r] = await Promise.all([
    v1resident.waitForResponse(r => r.url().includes('/api/user/billing/overview')),
    v1resident.goto(base[0] + '/user/payment'),
  ])
  verify(r.ok(), 'Resident billing HTTP ' + r.status())
  const data = await r.json()
  verify(data.invoices.some(i => i.status === 'PAID' && Number(i.totalAmount) === 3470000), 'Original did not receive the settled 3,470,000 invoice')
  return { actual: 'Original received the settled QA household invoice', evidence: [await screenshot(v1resident, 'v1-resident-payment')] }
})
await test('QA-19-UI-01', 'Final Dashboard amounts and staff counts', 'Dashboard agrees with SQL and report API from the final snapshot', async () => {
  await login(modern, 1)
  modernUp = true
  for (const value of ['32.284.300 đ','28.764.300 đ','3.622.000 đ'])
    await modern.getByText(value, { exact: true }).first().waitFor()
  return { actual: 'Mandatory receivable 32,284,300; debt 28,764,300; verified collection 3,622,000 VND',
    evidence: [await screenshot(modern, 'v2-final-dashboard')] }
})
await test('QA-21-UI-03', 'Dark mode and accessible header theme control', 'Header toggle applies dark theme and dashboard remains readable', async () => {
  const toggle = modern.locator('header button').filter({ has: modern.locator('svg.lucide-moon') }).first()
  await toggle.click()
  verify(await modern.locator('html').evaluate(e => e.classList.contains('dark')), 'Dark theme not applied')
  const file = await screenshot(modern, 'v2-final-dashboard-dark')
  await modern.locator('header button').filter({ has: modern.locator('svg.lucide-sun') }).first().click()
  return { actual: 'Dark class applied, dashboard visible, then restored light theme', evidence: [file] }
}, modernUp)
await test('QA-17-UI-01', 'Desktop and mobile apartment bulk preview and confirmation', 'Duplicate row error preserves data, corrected preview and commit call one bulk endpoint and refresh list', async () => {
  await modern.goto(base[1] + '/admin/apartment')
  await modern.getByRole('button', { name: 'Thêm nhiều căn hộ' }).click()
  const dialog = modern.getByRole('dialog')
  const fill = async (row, code) => {
    for (const [label, value] of [['Mã căn hộ',code],['Tầng','29'],['Diện tích (m²)','80'],['Số phòng','3']]) {
      await row.getByLabel(label, { exact: true }).fill(value)
    }
  }
  const rows = dialog.locator('tbody tr')
  await fill(rows.nth(0), 'QABROWSER1')
  await dialog.getByRole('button', { name: 'Thêm dòng' }).click()
  await fill(rows.nth(1), 'QABROWSER1')
  const preview = dialog.getByRole('button', { name: 'Kiểm tra / Xem trước' })
  const endpoint = '/api/admin/bulk/apartments'
  const rejected = await clickResponse(modern, preview, endpoint)
  verify(rejected.url().includes('preview=true') && rejected.status() >= 400, 'Duplicate batch did not return a preview error')
  verify(await rows.nth(1).getByLabel('Mã căn hộ').inputValue() === 'QABROWSER1', 'The rejected row was emptied')
  const failure = await screenshot(modern, 'v2-bulk-duplicate')
  await fill(rows.nth(1), 'QABROWSER2')
  const accepted = await clickResponse(modern, preview, endpoint)
  verify(accepted.ok() && accepted.url().includes('preview=true') && (await accepted.json()).count === 2, 'Preview did not return two rows')
  await modern.setViewportSize({ width: 390, height: 844 })
  const mobile = await screenshot(modern, 'v2-bulk-mobile-preview')
  await dialog.getByRole('button', { name: 'Lưu tất cả' }).click()
  const committed = await clickResponse(modern, dialog.getByRole('button', { name: 'Xác nhận', exact: true }), endpoint)
  verify(committed.ok() && !committed.url().includes('preview=true') && (await committed.json()).count === 2, 'Commit did not use the bulk endpoint')
  await dialog.waitFor({ state: 'hidden' })
  await modern.setViewportSize({ width: 1440, height: 900 })
  return { actual: 'Duplicate failed and preserved values; one corrected preview and one commit created two apartments',
    evidence: [failure,mobile] }
}, modernUp)
await test('QA-14-UI-04', 'Full invoice identifier is copied from compact display', 'Clipboard receives the full identifier', async () => {
  await login(resident, 1, false)
  residentUp = true
  const state = JSON.parse(readFileSync(resolve(process.env.BLUEMOON_QA_CONFIG, '../fixture-state.json'), 'utf8'))
  const full = state.invoiceA.invoiceNumber
  const short = full.slice(0, 12) + '…' + full.slice(-6)
  await resident.goto(base[1] + '/user/payment')
  await resident.getByRole('row').filter({ hasText: short }).getByRole('button', { name:'Sao chép mã' }).click()
  const clipboard = await resident.evaluate(() => navigator.clipboard.readText())
  verify(clipboard === full, 'Copied invoice identifier differs from stored full value')
  return { actual: 'Compact invoice identifier copied in full' }
})
await test('QA-20-UI-05', 'Reach resident request from mobile portal navigation', 'Resident can use a visible navigation control to reach request workflow', async () => {
  await resident.setViewportSize({ width: 390, height: 844 })
  await resident.goto(base[1] + '/user/profile')
  await resident.getByRole('link', { name: 'Yêu cầu và phản ánh', exact: true }).click()
  await resident.getByRole('heading', { name: 'Gửi yêu cầu / phản ánh' }).waitFor()
  return { actual: 'Mobile home shortcut opened resident request form', evidence: [await screenshot(resident, 'v2-mobile-requests')] }
}, residentUp)
await browser.close()
