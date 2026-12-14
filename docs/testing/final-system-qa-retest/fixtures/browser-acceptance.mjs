import { randomUUID } from 'node:crypto'
import { appendFileSync, readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { pathToFileURL } from 'node:url'

const configPath = process.env.BLUEMOON_QA_CONFIG
const readJson = path => JSON.parse(readFileSync(path, 'utf8').replace(/^\uFEFF/, ''))
const config = readJson(configPath)
const state = readJson(resolve(configPath, '../fixture-state.json'))
const root = resolve('docs/testing/final-system-qa-retest/evidence')
const { chromium } = await import(pathToFileURL(resolve(process.env.BLUEMOON_QA_PLAYWRIGHT)).href)
const browser = await chromium.launch({ executablePath: process.env.BLUEMOON_CHROME_PATH, headless: true })
const origin = 'http://127.0.0.1:3311'
const backend = 'http://127.0.0.1:19190'
const out = resolve(root, 'frontend/acceptance.jsonl')
const only = process.env.BLUEMOON_QA_ONLY?.split(',')
const admin = await newPage()
const user = await newPage()
const included = id => !only || only.includes(id)
const unique = Date.now().toString().slice(-6)

async function newPage() {
  const page = await browser.newPage({ viewport: { width: 1440, height: 900 }, locale: 'vi-VN' })
  page.setDefaultTimeout(7000)
  await page.route(/^https?:\/\//, route => {
    const url = new URL(route.request().url())
    return [origin, backend].includes(url.origin) ? route.continue() : route.abort()
  })
  return page
}

async function go(page, path) {
  await page.goto(origin + path, { waitUntil: 'domcontentloaded' })
}

async function login(page, name, password) {
  await go(page, '/auth/sign-in')
  await page.locator('#username').fill(name)
  await page.locator('#password').fill(password)
  const [response] = await Promise.all([
    page.waitForResponse(res => new URL(res.url()).pathname === '/api/auth/login'),
    page.locator('button[type=submit]').click(),
  ])
  assert(response.ok(), 'Login HTTP ' + response.status())
  await page.waitForURL(url => !url.pathname.startsWith('/auth/'))
}

function assert(value, message) {
  if (!value) throw new Error(message)
}

async function snapshot(page, name) {
  const file = 'screenshots/' + name + '.png'
  await page.screenshot({ path: resolve(root, file), animations: 'disabled' })
  return 'evidence/' + file
}

async function test(id, title, expected, run, prerequisite = true) {
  if (!included(id)) return
  let result
  if (!prerequisite) result = { status: 'BLOCKED', actual: 'The required fixture or earlier workflow did not complete.' }
  else {
    try { result = { status: 'PASS', ...await run() } }
    catch (failure) { result = { status: 'FAIL', actual: failure.message.split('\n')[0] } }
  }
  const row = { id, title, expected, ...result }
  appendFileSync(out, JSON.stringify(row) + '\n')
  console.log(id, result.status, result.actual)
  return row.status === 'PASS'
}

function button(scope, name) { return scope.getByRole('button', { name, exact: true }) }
function field(scope, name) { return scope.getByLabel(name, { exact: true }) }
function activeDialog(page) { return page.getByRole('dialog').last() }
const compact = value => value.length > 20 ? value.slice(0, 12) + '…' + value.slice(-6) : value

async function responseFor(page, path, action, method = 'POST') {
  const [response] = await Promise.all([
    page.waitForResponse(res => new URL(res.url()).pathname === path && res.request().method() === method, { timeout: 10000 }),
    action(),
  ])
  return response
}

async function commitBatch(path, name, count, { mobile = false, double = false } = {}) {
  const dialog = activeDialog(admin)
  const dialogElement = await dialog.elementHandle()
  const preview = await responseFor(admin, path, () => button(dialog, 'Kiểm tra / Xem trước').click())
  const payload = await preview.json()
  assert(preview.ok() && new URL(preview.url()).searchParams.get('preview') === 'true' && Number(payload.count) === count,
    'Expected correct preview count. Received HTTP ' + preview.status() + ' ' + (payload.detail || payload.count))
  await admin.setViewportSize({ width: mobile ? 390 : 1440, height: mobile ? 844 : 900 })
  const evidence = await snapshot(admin, 'bulk-preview-' + path.split('/').slice(3).join('-'))
  await button(dialog, name).click()
  let commits = 0
  const watch = req => {
    const url = new URL(req.url())
    if (url.pathname === path && url.searchParams.get('preview') === 'false' && req.method() === 'POST') commits++
  }
  admin.on('request', watch)
  const response = await responseFor(admin, path, () => double
    ? button(dialog, 'Xác nhận').evaluate(node => { node.click(); node.click() })
    : button(dialog, 'Xác nhận').click())
  const body = await response.json()
  await dialogElement.waitForElementState('hidden')
  admin.off('request', watch)
  assert(response.ok() && Number(body.count) === count && commits === 1,
    'Expected one commit of ' + count + ' rows. HTTP ' + response.status() + ', requests ' + commits)
  await admin.setViewportSize({ width: 1440, height: 900 })
  return { body, evidence }
}

async function authToken(name, password) {
  const response = await fetch(backend + '/api/auth/login', {
    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ name, password }),
  })
  assert(response.ok, 'Fixture authentication HTTP ' + response.status)
  return response.text()
}

async function api(path, token, method = 'GET', data) {
  const response = await fetch(backend + path, {
    method, headers: { Authorization: 'Bearer ' + token, 'Content-Type': 'application/json' },
    body: data === undefined ? undefined : JSON.stringify(data),
  })
  const text = await response.text()
  let body
  try { body = JSON.parse(text) } catch { body = text }
  return { status: response.status, body }
}

let manager, resident, other
try {
  await login(admin, config.ADMIN_USERNAME, config.ADMIN_PASSWORD)
  await login(user, 'qa_resident_1', config.QA_RESIDENT_PASSWORD)
  manager = await authToken(config.ADMIN_USERNAME, config.ADMIN_PASSWORD)
  resident = await authToken('qa_resident_1', config.QA_RESIDENT_PASSWORD)
  other = await authToken('qa_resident_2', config.QA_RESIDENT_PASSWORD)

  await test('RT-PWD-SHARED', 'Vietnamese keyboard password toggles on registration and profile', 'Toggle is keyboard focusable, visible text state and title change, and inputs stay associated with labels', async () => {
    const anonymous = await newPage()
    try {
      await go(anonymous, '/auth/sign-up')
      const registration = anonymous.locator('#registration-password')
      await registration.focus()
      await anonymous.keyboard.press('Tab')
      const show = button(anonymous, 'Hiện mật khẩu')
      assert(await show.getAttribute('aria-controls') === 'registration-password', 'Toggle does not identify its input')
      assert(await show.getAttribute('title') === 'Hiện mật khẩu', 'Incorrect tooltip')
      await anonymous.keyboard.press('Space')
      assert(await registration.getAttribute('type') === 'text', 'Space did not show password')
      assert(await button(anonymous, 'Ẩn mật khẩu').getAttribute('aria-label') === 'Ẩn mật khẩu', 'Incorrect hide label')
      await anonymous.keyboard.press('Enter')
      assert(await registration.getAttribute('type') === 'password', 'Enter did not hide password')
    } finally {
      await anonymous.close()
    }
    await go(user, '/user/profile-user')
    await button(user, 'Đổi mật khẩu').click()
    const dialog = activeDialog(user)
    const password = dialog.locator('#account-current-password')
    await password.focus()
    await user.keyboard.press('Tab')
    await user.keyboard.press('Space')
    assert(await password.getAttribute('type') === 'text', 'Profile password toggle did not respond')
    assert(await dialog.locator('[aria-controls=account-current-password]').getAttribute('aria-label') === 'Ẩn mật khẩu',
      'Profile password visibility label did not update')
    const proof = await snapshot(user, 'profile-password-accessible-toggle')
    await button(dialog, 'Hủy').click()
    return { actual: 'Registration and profile toggled with keyboard, labels and titles updated', evidence: [proof] }
  })

  await test('RT-INV-LIFECYCLE', 'Slow billing request remains single and polling stops after leaving', 'One in-flight overview, then polling resumes while mounted and stops off route', async () => {
    const path = /\/api\/user\/billing\/overview(?:\?|$)/
    let seen = 0
    let unblock
    const held = new Promise(resolve => { unblock = resolve })
    let started
    const intercepted = new Promise(resolve => { started = resolve })
    const listener = async route => {
      if (++seen === 1) {
        started()
        await held
      }
      await route.continue()
    }
    await go(user, '/user/profile-user')
    await user.route(path, listener)
    try {
      await go(user, '/user/payment')
      await Promise.race([intercepted, new Promise((_, reject) => setTimeout(() => reject(new Error('Overview did not start')), 7000))])
      await user.waitForTimeout(4400)
      assert(seen === 1, 'Another overview request started while a request was pending')
      const reply = user.waitForResponse(r => path.test(r.url()))
      unblock()
      await reply
      await user.waitForResponse(r => path.test(r.url()), { timeout: 7000 })
      await go(user, '/user/profile-user')
      await button(user, 'Đổi mật khẩu').waitFor()
      const leaving = seen
      await user.waitForTimeout(4600)
      assert(seen === leaving, 'Billing polling continued after leaving the screen')
      return { actual: 'Single request during 4.4-second hold, polling resumed, zero additional calls after route exit' }
    } finally {
      unblock()
      await user.unroute(path, listener)
    }
  })

  await test('GAP-01-4', 'Password change and old credential rejection in Chrome', 'An isolated resident changes password, is signed out, and can sign in only with the new password', async () => {
    const change = await newPage()
    const username = 'qa_resident_8'
    const nextPassword = 'Q!7k' + randomUUID().slice(0, 9)
    try {
      await login(change, username, config.QA_RESIDENT_PASSWORD)
      await go(change, '/user/profile-user')
      await button(change, 'Đổi mật khẩu').click()
      const dialog = activeDialog(change)
      await dialog.locator('#account-current-password').fill(config.QA_RESIDENT_PASSWORD)
      await dialog.locator('#account-new-password').fill(nextPassword)
      const response = await responseFor(change, '/api/user/change-password', () => button(dialog, 'Lưu').click())
      assert(response.ok(), 'Password change returned HTTP ' + response.status())
      await change.waitForURL('**/auth/sign-in*')
      await change.locator('#username').fill(username)
      await change.locator('#password').fill(config.QA_RESIDENT_PASSWORD)
      const previous = await responseFor(change, '/api/auth/login', () => change.locator('button[type=submit]').click())
      assert(previous.status() === 401, 'Old password was not rejected')
      await login(change, username, nextPassword)
      return { actual: 'Password update succeeded, old password returned 401, and new password signed in through V2' }
    } finally { await change.close() }
  })

  await test('GAP-03-6', 'Apartment create, edit, filter and delete in V2', 'Floor 31 and 29.5 fail, floors 30 and 1 succeed; filter resets and eligible record deletes', async () => {
    const code = 'QARETEST' + unique
    await go(admin, '/admin/apartment')
    await button(admin, 'Thêm căn hộ').click()
    const dialog = activeDialog(admin)
    await dialog.locator('[name=apartmentNumber]').fill(code)
    await dialog.locator('[name=roomNumber]').fill('3')
    await dialog.locator('[name=area]').fill('80')
    await dialog.locator('[name=floor]').fill('31')
    await button(dialog, 'Lưu').click()
    await dialog.getByText('Số tầng phải là số nguyên từ 1 đến 30.').waitFor()
    const evidence = await snapshot(admin, 'apartment-floor-inline-validation')
    await dialog.locator('[name=floor]').fill('30')
    const created = await responseFor(admin, '/api/admin/apartments', () => button(dialog, 'Lưu').click())
    assert(created.status() === 201, 'Floor 30 save HTTP ' + created.status())
    const dto = await created.json()
    const find = async () => {
      await field(admin, 'Tìm kiếm').fill(code)
      await button(admin, 'Áp dụng bộ lọc').click()
      return admin.getByRole('row').filter({ hasText: code })
    }
    const row = await find()
    await button(row, 'Sửa').click()
    await dialog.locator('[name=floor]').fill('29.5')
    await button(dialog, 'Lưu').click()
    await dialog.getByText('Số tầng phải là số nguyên từ 1 đến 30.').waitFor()
    await dialog.locator('[name=floor]').fill('1')
    const update = await responseFor(admin, '/api/admin/apartments/' + dto.id, () => button(dialog, 'Lưu').click(), 'PUT')
    assert((await update.json()).floor === 1, 'Floor 1 edit failed')
    await button(admin, 'Đặt lại').click()
    assert(await field(admin, 'Tìm kiếm').inputValue() === '', 'Search field did not reset')
    await button(await find(), 'Xóa').click()
    const removed = await responseFor(admin, '/api/admin/apartments/' + dto.id,
      () => button(admin.getByRole('alertdialog'), 'Xác nhận xóa').click(), 'DELETE')
    assert(removed.status() === 204, 'Eligible apartment delete HTTP ' + removed.status())
    return { actual: 'Both invalid inputs blocked, floor 30 created, floor 1 saved, search/reset and deletion passed', evidence: [evidence] }
  })

  await test('RT-BULK-01', 'Apartment bulk preserves row errors and rapidly repeated confirmation', 'Invalid row blocks browser preview; server rejects invalid direct batch atomically; one valid browser commit', async () => {
    await go(admin, '/admin/apartment')
    await button(admin, 'Thêm nhiều căn hộ').click()
    const dialog = activeDialog(admin)
    const rows = dialog.locator('tbody tr')
    const fill = async (i, floor) => {
      const row = rows.nth(i)
      await field(row, 'Mã căn hộ').fill('QAB' + unique + i)
      await field(row, 'Số phòng').fill('3')
      await field(row, 'Diện tích (m²)').fill('80')
      await field(row, 'Tầng').fill(floor)
    }
    await fill(0, '30')
    await button(dialog, 'Thêm dòng').click()
    await fill(1, '31')
    await button(dialog, 'Kiểm tra / Xem trước').click()
    await rows.nth(1).getByText('Số tầng phải là số nguyên từ 1 đến 30.').waitFor()
    assert(!(await rows.nth(0).getByText('Số tầng phải là số nguyên từ 1 đến 30.').isVisible()), 'Error associated with the wrong row')
    const evidence = await snapshot(admin, 'bulk-floor-row-error')
    const stub = { roomNumber: '3', area: 80, status: 'VACANT', type: 'STANDARD' }
    const post = await api('/api/admin/bulk/apartments', manager, 'POST', {
      rows: [{ ...stub, floor: 30, apartmentNumber: 'QAROLLBACK' + unique }, { ...stub, floor: 31, apartmentNumber: 'QAOUT' + unique }],
    })
    assert(post.status === 400 && post.body.errors.some(error => error.row === 2 && error.field === 'floor'), 'Direct bulk rejection missing')
    const query = await api('/api/admin/apartments?query=QAROLLBACK' + unique, manager)
    assert(query.body.totalElements === 0, 'Mixed batch persisted the valid row')
    await fill(1, '1')
    const result = await commitBatch('/api/admin/bulk/apartments', 'Lưu tất cả', 2, { mobile: true, double: true })
    return { actual: 'Row 2 rejected, direct batch rolled back, two entries created with one request', evidence: [evidence, result.evidence] }
  })

  await test('GAP-17-31', 'Room bulk dialog in Chrome', 'Room bulk preview and confirmation create valid room in apartment detail', async () => {
    await go(admin, '/admin/apartment')
    await button(admin.getByRole('row').filter({ hasText: 'QA002' }).first(), 'Chi tiết').click()
    await button(activeDialog(admin), 'Thêm nhiều phòng').click()
    const row = activeDialog(admin).locator('tbody tr').first()
    await field(row, 'Mã phòng').fill('QAR' + unique)
    await field(row, 'Loại phòng').fill('Phòng')
    await field(row, 'Diện tích (m²)').fill('10')
    const result = await commitBatch('/api/admin/bulk/apartments/' + state.apts[1].id + '/rooms', 'Lưu tất cả', 1, { mobile: true })
    const detail = await api('/api/admin/apartments/' + state.apts[1].id, manager)
    assert(detail.body.rooms.some(room => room.roomCode === 'QAR' + unique), 'Room missing after commit')
    return { actual: 'Room preview, confirmation and persisted room verified', evidence: [result.evidence] }
  })

  await test('GAP-17-32', 'Resident bulk dialog in Chrome', 'Resident bulk preview and confirmation preserve and store the profile', async () => {
    await go(admin, '/admin/residents')
    await button(admin, 'Thêm nhiều nhân khẩu').click()
    const row = activeDialog(admin).locator('tbody tr').first()
    await field(row, 'Họ tên').fill('Cư Dân Bổ Sung')
    await field(row, 'Email').fill('retest' + unique + '@example.invalid')
    await field(row, 'Ngày sinh').fill('1990-04-06')
    const result = await commitBatch('/api/admin/bulk/residents', 'Lưu tất cả', 1, { mobile: true })
    return { actual: 'Resident profile submitted through the modal to the resident bulk endpoint', evidence: [result.evidence] }
  })

  await test('GAP-17-35', 'Vehicle bulk dialog in Chrome', 'Household selection and vehicle registration write through the bulk endpoint', async () => {
    await go(admin, '/admin/vehicles')
    await button(admin, 'Đăng ký nhiều phương tiện').click()
    const row = activeDialog(admin).locator('tbody tr').first()
    await row.getByRole('combobox', { name: 'Hộ gia đình' }).fill('QA001')
    await admin.getByRole('option', { name: /QA001/ }).first().click()
    await field(row, 'Biển số').fill('30QA' + unique.slice(-5))
    const result = await commitBatch('/api/admin/bulk/vehicles', 'Lưu tất cả', 1, { mobile: true })
    return { actual: 'Selected a household and committed one vehicle through the bulk API', evidence: [result.evidence] }
  })

  await test('GAP-17-36', 'Parking position bulk dialog in Chrome', 'Valid parking position is previewed and persisted through the bulk endpoint', async () => {
    await go(admin, '/admin/parking')
    await button(admin, 'Tạo nhiều vị trí').click()
    const row = activeDialog(admin).locator('tbody tr').first()
    await field(row, 'Mã vị trí').fill('QA-P-' + unique)
    await field(row, 'Khu vực').fill('Khu kiểm thử')
    const result = await commitBatch('/api/admin/bulk/parking-lots', 'Lưu tất cả', 1, { mobile: true })
    return { actual: 'Parking position previewed and confirmed in the modal', evidence: [result.evidence] }
  })

  const description = 'QA BROWSER BULK ' + unique
  const charged = await test('GAP-17-33', 'Charge batch from V2 UI', 'Two households preview and receive exactly one 15,000 VND charge each', async () => {
    await go(admin, '/admin/bill')
    await button(admin, 'Tạo khoản thu hàng loạt').click()
    const dialog = activeDialog(admin)
    await dialog.getByRole('checkbox', { name: /QA001 —/ }).check()
    await dialog.getByRole('checkbox', { name: /QA002 —/ }).check()
    await dialog.locator('[name=feeTypeCode]').selectOption('UC004_FIXED_COST')
    await dialog.locator('[name=amount]').fill('15000')
    await dialog.locator('[name=dueDate]').fill(state.date.slice(0, 7) + '-28')
    await dialog.locator('[name=description]').fill(description)
    const result = await commitBatch('/api/admin/bulk/apartment-charges', 'Lưu tất cả', 2, { mobile: true, double: true })
    assert(Number(result.body.total) === 30000, 'Committed amount differed from independent expected total')
    return { actual: 'One commit returned two charges totaling 30,000 VND', evidence: [result.evidence] }
  })

  await test('GAP-17-34', 'Bulk issuance propagates to already-open resident view', 'Issue two invoices through browser UI; correct household appears automatically with updated total, foreign read denied', async () => {
    await go(user, '/user/payment')
    await user.getByRole('tab', { name: /^Hóa đơn/ }).waitFor()
    const previous = await api('/api/user/billing/invoices', resident)
    const before = new Set(previous.body.map(x => String(x.id)))
    await go(admin, '/admin/bill')
    await admin.getByRole('tab', { name: 'Hóa đơn', exact: true }).click()
    await button(admin, 'Tạo hóa đơn hàng loạt').click()
    const dialog = activeDialog(admin)
    await dialog.getByRole('checkbox', { name: /QA001 —/ }).check()
    await dialog.getByRole('checkbox', { name: /QA002 —/ }).check()
    const matching = dialog.getByRole('checkbox', { name: new RegExp(description) })
    await matching.nth(0).check()
    await matching.nth(1).check()
    await dialog.getByRole('checkbox', { name: /Phát hành ngay/ }).check()
    const result = await commitBatch('/api/admin/bulk/invoices', 'Tạo và phát hành', 2, { mobile: true })
    const started = performance.now()
    await user.getByRole('row').filter({ hasText: /15\.000/ }).waitFor({ timeout: 7500 })
    const elapsed = Math.round(performance.now() - started)
    const newInvoice = (await api('/api/user/billing/invoices', resident)).body.find(x => !before.has(String(x.id)) && Number(x.totalAmount) === 15000)
    assert(newInvoice && newInvoice.status === 'ISSUED', 'Resident invoice missing from authorized response')
    const visible = user.getByRole('row').filter({ hasText: compact(newInvoice.invoiceNumber) })
    assert(await visible.count() === 1, 'Expected one visible row for the issued invoice')
    const forbidden = await api('/api/user/billing/invoices/' + newInvoice.id, other)
    assert([403,404].includes(forbidden.status), 'Another household could read the invoice')
    const proof = await snapshot(user, 'bulk-issued-existing-resident')
    return { actual: 'Bulk confirmation succeeded for two households; resident view reflected own 15,000 VND invoice within the test window (' + elapsed + ' ms after admin dialog closed), other-household ' + forbidden.status, evidence: [result.evidence, proof] }
  }, charged)

  await test('RT-REQUEST-BROWSER', 'Resident submits request through the portal', 'Submitted suggestion appears in resident history and the other household is denied', async () => {
    await go(user, '/user/requests')
    const form = user.locator('main form')
    const subject = 'QA Yêu cầu ' + unique
    await form.locator('select').selectOption('SUGGESTION')
    await form.locator('input').first().fill(subject)
    await form.locator('textarea').fill('Kiểm thử gửi yêu cầu từ cổng cư dân.')
    const response = await responseFor(user, '/api/resident/requests', () => button(form, 'Gửi yêu cầu').click())
    assert(response.status() === 201, 'Resident request HTTP ' + response.status())
    const request = await response.json()
    await user.getByRole('row').filter({ hasText: subject }).waitFor()
    const unauthorized = await api('/api/resident/requests/' + request.id, other)
    assert([403,404].includes(unauthorized.status), 'Other household could read the request')
    return { actual: '201, resident history updated and unrelated resident denied', evidence: [await snapshot(user, 'resident-request-submission')] }
  })
} finally {
  await browser.close()
}
