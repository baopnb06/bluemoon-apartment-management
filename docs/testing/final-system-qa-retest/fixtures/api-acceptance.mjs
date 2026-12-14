import { randomUUID } from 'node:crypto'
import { appendFileSync, readFileSync } from 'node:fs'
import { resolve } from 'node:path'

const readJson = p => JSON.parse(readFileSync(p, 'utf8').replace(/^\uFEFF/, ''))
const configPath = process.env.BLUEMOON_QA_CONFIG
const config = readJson(configPath)
const state = readJson(resolve(configPath, '../fixture-state.json'))
const out = resolve('docs/testing/final-system-qa-retest/evidence/api/acceptance.jsonl')
const origin = 'http://127.0.0.1:19190'
const credentials = {}
const requested = process.env.BLUEMOON_QA_ONLY?.split(',')
const identifier = 'QA' + Date.now().toString().slice(-7)
let trace = []

async function call(role, method, path, input) {
  const response = await fetch(origin + path, {
    method, headers: { 'Content-Type': 'application/json', ...(credentials[role] && { Authorization: 'Bearer ' + credentials[role] }) },
    body: input === undefined ? undefined : JSON.stringify(input),
    signal: AbortSignal.timeout(12000),
  })
  const raw = await response.text()
  let data
  try { data = JSON.parse(raw) } catch { data = raw }
  trace.push({ role, method, path: path.replace(/(demo-payments\/)[\w-]{43}/g, '$1[redacted]'), status: response.status,
    ...(data?.detail && { detail: data.detail }) })
  return { status: response.status, data }
}

function assert(ok, why) { if (!ok) throw new Error(why) }
function ok(response) {
  assert(response.status >= 200 && response.status < 300, 'Expected success, got HTTP ' + response.status)
  return response.data
}
function denied(response) {
  assert([400,401,403,404,409,422].includes(response.status), 'Expected rejection, got HTTP ' + response.status)
}
function rows(data) { return Array.isArray(data) ? data : data.items ?? data.content ?? [] }
const manager = (path, method = 'GET', input) => call('admin', method, '/api/admin' + path, input)
async function login(role, name, password) {
  credentials[role] = ok(await call('anonymous', 'POST', '/api/auth/login', { name, password }))
}
async function test(id, title, expected, run) {
  if (requested && !requested.includes(id)) return
  trace = []
  let outcome
  try { outcome = { status: 'PASS', actual: await run() } }
  catch (failure) { outcome = { status: 'FAIL', actual: failure.message } }
  const result = { id, title, expected, ...outcome, trace }
  console.log(id, result.status, result.actual)
  appendFileSync(out, JSON.stringify(result) + '\n')
}

await login('admin', config.ADMIN_USERNAME, config.ADMIN_PASSWORD)
await login('resident1', 'qa_resident_1', config.QA_RESIDENT_PASSWORD)
await login('resident2', 'qa_resident_2', config.QA_RESIDENT_PASSWORD)

await test('GAP-02-5', 'Notification ownership by object ID', 'Other resident cannot list or mark the owner notification as read; owner can', async () => {
  const text = 'QA ownership ' + identifier
  ok(await manager('/send-noti', 'POST', { residentIds: [state.residents[0].id], message: text }))
  const path = '/api/user/notifications'
  const item = ok(await call('resident1', 'GET', path)).find(n => n.message === text)
  assert(item && !item.read, 'Recipient notice not found or already read')
  assert(!ok(await call('resident2', 'GET', path)).some(n => String(n.id) === String(item.id)), 'Other resident sees notification')
  const deniedRead = await call('resident2', 'POST', path + '/' + item.id + '/read')
  assert([403,404].includes(deniedRead.status), 'Other resident can alter notice state')
  assert(ok(await call('resident1', 'GET', path + '?unreadOnly=true')).some(n => String(n.id) === String(item.id)), 'Unexpected state change')
  assert(ok(await call('resident1', 'POST', path + '/' + item.id + '/read')).read === true, 'Authorized read not applied')
  return 'Other household denied and owner read action succeeded'
})

await test('GAP-04-9', 'Conflicting household and membership intervals', 'An apartment with an occupied interval and a resident with overlapping primary residence cannot be assigned twice', async () => {
  const candidate = { apartmentId: state.apts[0].id, householdCode: identifier + '-DUP',
    startDate: state.date.slice(0, 7) + '-01', headResidentId: state.residents[1].id }
  denied(await manager('/households', 'POST', candidate))
  denied(await manager('/households/' + state.households[1].id + '/memberships', 'POST', {
    residentId: state.residents[1].id, relationshipToHead: 'Thành viên', primaryResidence: true,
    head: false, startDate: candidate.startDate,
  }))
  const current = ok(await manager('/households/' + state.households[0].id))
  const memberships = current.memberships || current.members || []
  assert(memberships.length === 3 && memberships.filter(x => x.head).length === 1, 'Household membership invariant changed')
  return 'Both conflicts denied, three memberships and one head preserved'
})

await test('RT-FEE-TYPE', 'Custom fee type create and disable', 'Custom amount-based category is created and can be disabled', async () => {
  const code = identifier + '_FEE'
  const input = { code, name: 'Phí kiểm thử', obligation: 'MANDATORY', calculationBasis: 'PROVIDER_AMOUNT', active: true }
  const created = ok(await manager('/fee-types', 'POST', input))
  assert(created.code === code && created.active, 'Created fee type mismatch')
  denied(await manager('/fee-types', 'POST', input))
  const disabled = ok(await manager('/fee-types/' + code, 'PUT', { name: input.name, active: false }))
  assert(disabled.active === false, 'Fee type could not be disabled')
  return 'Custom code created, duplicate denied, and active flag set to false'
})

await test('GAP-11-19', 'Recurring campaign duplicate and invalid dates or rates', 'Same recurring type and period, reversed dates and invalid service rate are denied', async () => {
  const start = state.date.slice(0, 7) + '-01'
  const end = state.date.slice(0, 7) + '-28'
  const input = { feeTypeCode: 'SERVICE', campaignCode: identifier + '-DUP',
    name: 'QA duplicate', billingMonth: state.date.slice(0, 7), startsOn: start, endsOn: end, dueDate: end, unitPrice: 10000 }
  denied(await manager('/fee-campaigns', 'POST', input))
  for (const [prefix, changes] of [['dates',{ startsOn: '2026-09-28', endsOn: '2026-09-01', dueDate: '2026-09-28' }],
    ['rate',{ startsOn: '2026-09-01', endsOn: '2026-09-28', dueDate: '2026-09-28', unitPrice: 1 }]]) {
    denied(await manager('/fee-campaigns', 'POST', { ...input, ...changes, billingMonth: '2026-09', campaignCode: identifier + '-' + prefix }))
  }
  return 'Three invalid configurations denied'
})

await test('RT-UTIL-BOUNDARY', 'Utility notice changes and invalid provider amounts', 'Three provider types accept zero, reject negatives and allow update before issue', async () => {
  for (const type of ['ELECTRICITY','WATER','INTERNET']) {
    const input = { householdId: String(state.households[3].id), billingMonth: state.date.slice(0, 7),
      feeTypeCode: type, providerName: 'QA retest', providerNoticeRef: identifier + type,
      reportedAmount: 0, receivedAt: state.date + 'T09:00:00' }
    denied(await manager('/utilities', 'POST', { ...input, reportedAmount: -1 }))
    const notice = ok(await manager('/utilities', 'POST', input))
    assert(Number(notice.reportedAmount) === 0, 'Zero amount was not preserved')
    const updated = ok(await manager('/utilities/' + notice.id, 'PUT', { ...input, reportedAmount: 12345 }))
    assert(Number(updated.reportedAmount) === 12345 && !updated.issued, 'Unissued provider notice edit did not persist')
  }
  return 'All three types reject negatives, persist zero and accept unissued edits'
})

await test('GAP-14-22', 'Invoice cancellation and reissue, invalid grouping and paid cancellation', 'Cancel unpaid invoice, reissue eligible bill once, reject a different household grouping and paid cancellation', async () => {
  const bill = state.adHoc[2]
  const household = state.households[2]
  const body = { householdId: Number(household.id), apartmentId: Number(state.apts[2].id),
    billIds: [Number(bill.id)], idempotencyKey: randomUUID() }
  denied(await manager('/invoices', 'POST', { ...body, householdId: Number(state.households[1].id), apartmentId: Number(state.apts[1].id) }))
  const invoice = ok(await manager('/invoices', 'POST', body))
  ok(await manager('/invoices/' + invoice.id + '/issue', 'POST'))
  const cancelled = ok(await manager('/invoices/' + invoice.id + '/cancel', 'POST'))
  assert(cancelled.status === 'CANCELLED' && cancelled.bills.length === 1, 'Cancellation did not preserve invoice detail')
  const replacement = ok(await manager('/invoices', 'POST', { ...body, idempotencyKey: randomUUID() }))
  assert(Number(replacement.totalAmount) === 50000 && replacement.id !== invoice.id, 'Eligible bill did not reissue for the exact amount')
  ok(await manager('/invoices/' + replacement.id + '/issue', 'POST'))
  denied(await manager('/invoices/' + state.invoiceB.id + '/cancel', 'POST'))
  return 'Original invoice cancelled with line preserved; replacement issued for 50,000 VND; invalid grouping and paid cancellation denied'
})

await test('RT-BULK-CAP', 'Exact 100-row apartment staging boundary', 'Real preview accepts 100 valid apartments and refuses 101', async () => {
  const batch = Array.from({ length: 100 }, (_, i) => ({ apartmentNumber: identifier + String(i).padStart(3, '0'),
    floor: 30, area: 80, roomNumber: '2', status: 'VACANT', type: 'STANDARD' }))
  const path = '/bulk/apartments?preview=true'
  const preview = ok(await manager(path, 'POST', { rows: batch }))
  assert(preview.count === 100, 'Maximum preview did not return 100')
  denied(await manager(path, 'POST', { rows: [...batch, { ...batch[0], apartmentNumber: identifier + '101' }] }))
  const result = ok(await manager('/apartments?query=' + identifier))
  assert(result.totalElements === 0, 'Preview produced persistent data')
  return '100 valid rows previewed, 101 rejected and no records persisted'
})

await test('RT-EMPTY-PORTAL', 'Resident without a household', 'Linked resident can sign in and receives no household, bills or invoices', async () => {
  const profile = ok(await manager('/residents', 'POST', { fullName: 'Cư Dân Chưa Có Hộ',
    email: identifier.toLowerCase() + '@example.invalid', phone: '0917000167', status: 'THUONGTRU' }))
  ok(await manager('/users/add', 'POST', { residentId: profile.id, name: identifier.toLowerCase(),
    role: 'USER', password: config.QA_RESIDENT_PASSWORD }))
  await login('unassigned', identifier.toLowerCase(), config.QA_RESIDENT_PASSWORD)
  const overview = ok(await call('unassigned', 'GET', '/api/user/billing/overview'))
  assert(['households','bills','invoices','payments'].every(key => overview[key].length === 0), 'Unassigned resident received unrelated data')
  return 'API returned four empty scoped lists for unassigned resident'
})

await test('QA-09-API-02', 'End an eligible rental and preserve its history', 'Previously active rental can end today, after its start date, and remains readable', async () => {
  const id = Number(process.env.BLUEMOON_QA_RENTAL)
  assert(id > 0, 'Historical fixture id unavailable')
  const path = '/parking-rentals/' + id
  const before = ok(await manager(path))
  assert(before.status === 'ACTIVE', 'Historical fixture is not active')
  const result = ok(await manager(path + '/end', 'PUT', { endsOn: state.date }))
  const stored = ok(await manager(path))
  assert(result.status === 'ENDED' && stored.status === 'ENDED' && stored.endsOn === state.date, 'Rental history was not retained')
  return 'Previously active rental ended on ' + state.date + ' and retained its history'
})

await test('GAP-09-16', 'Parallel parking reservation and vehicle-type compatibility', 'Wrong vehicle type is denied; only one of two fitting concurrent requests reserves one position', async () => {
  const lot = ok(await manager('/parking-lots', 'POST', { lotCode: identifier + '-RACE', vehicleType: 'MOTORBIKE', status: 'AVAILABLE' }))
  const h = state.households[0].id
  const fit = state.vehicles.filter(v => String(v.householdId) === String(h) && v.vehicleType === 'MOTORBIKE')
  const car = state.vehicles.find(v => String(v.householdId) === String(h) && v.vehicleType === 'CAR')
  assert(fit.length >= 2 && car, 'Compatible vehicles unavailable')
  const request = v => manager('/parking-rentals', 'POST', {
    parkingLotId: lot.id, vehicleId: v.id, householdId: h, startsOn: state.date,
  })
  denied(await request(car))
  const old = rows(ok(await manager('/parking-rentals'))).find(r => fit.some(v => String(v.id) === String(r.vehicleId)) &&
    String(r.parkingLotId) !== String(lot.id) && ['RESERVED','ACTIVE'].includes(r.status))
  const candidates = [...fit]
  if (old) {
    const extra = ok(await manager('/vehicles', 'POST', { householdId: h, licensePlate: '30QI' + identifier.slice(-5),
      vehicleType: 'MOTORBIKE', registeredFrom: state.date }))
    candidates.splice(candidates.findIndex(v => String(v.id) === String(old.vehicleId)), 1, extra)
  }
  const results = await Promise.all(candidates.slice(0, 2).map(request))
  const codes = results.map(r => r.status).sort()
  assert(codes[0] >= 200 && codes[0] < 300 && codes[1] === 409, 'Unexpected concurrent reservation outcome ' + codes.join(', '))
  return 'Incompatible car denied; concurrent motorbike requests returned ' + codes.join(' and ')
})

await test('GAP-18-39', 'Invoice issuance retry does not duplicate scoped notifications', 'Retry issuance of a currently issued invoice preserves the recipient notification count', async () => {
  const optionalInvoice = rows(ok(await call('resident1','GET','/api/user/billing/invoices'))).find(x => x.status === 'ISSUED')
  assert(optionalInvoice, 'No issued unpaid invoice in owner scope')
  const notices = '/api/user/notifications'
  const before = ok(await call('resident1','GET',notices))
  const attempt = await manager('/invoices/' + optionalInvoice.id + '/issue','POST')
  assert([200,400,409].includes(attempt.status), 'Unexpected repeat issuance status ' + attempt.status)
  const after = ok(await call('resident1','GET',notices))
  assert(before.length === after.length && after.every(x => before.some(y => y.id === x.id)), 'Repeat issuance created another notification')
  return 'Invoice already issued, retry returned HTTP ' + attempt.status + ' with unchanged notification IDs'
})

await test('RT-STAT-CURRENT', 'Final reconciled API statistics', 'Report carries valid numerical values for receivable, debt and collections', async () => {
  const data = ok(await manager('/fee-statistics'))
  const amounts = Object.fromEntries(['totalReceivable','mandatoryDebt','verifiedCollected'].map(key => [key, Number(data[key])]))
  assert(Object.values(amounts).every(Number.isSafeInteger), 'Financial report missing integer amounts')
  appendFileSync(out, JSON.stringify({ id: 'RT-STAT-VALUES', amounts }) + '\n')
  return JSON.stringify(amounts)
})
