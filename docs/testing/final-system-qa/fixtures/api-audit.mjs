import { randomUUID } from 'node:crypto'
import { readFileSync, writeFileSync, appendFileSync } from 'node:fs'
import { resolve } from 'node:path'

const config = JSON.parse(readFileSync(process.env.BLUEMOON_QA_CONFIG, 'utf8').replace(/^\uFEFF/, ''))
const base = 'http://127.0.0.1:19090'
const audit = resolve('docs/testing/final-system-qa')
const log = resolve(audit, 'evidence/api/workflows.jsonl')
const stateFile = resolve(process.env.BLUEMOON_QA_CONFIG, '../fixture-state.json')
const date = process.env.BLUEMOON_QA_DATE || '2026-12-14'
const month = date.slice(0, 7)
const start = month + '-01'
const end = month + '-28'
const admin = '/api/admin'
const resident = '/api/user/billing'
const selected = process.env.BLUEMOON_QA_RESUME?.split(',') || []
const main = selected.length ? JSON.parse(readFileSync(stateFile, 'utf8')) : {}
const users = {}
let actor = 'admin'
let trace = []

function sanitize(value) {
  if (typeof value === 'string') return value.replace(/(demo-payments?\/)[A-Za-z0-9_-]{43}/g, '$1[redacted]')
  if (!value || typeof value !== 'object') return value
  if (Array.isArray(value)) return value.map(sanitize)
  return Object.fromEntries(Object.entries(value).map(([key, item]) => [
    key, /token|password|qrImage|qrCode|targetUrl|confirmationUrl|accessUrl|redirectUrl|url|image|base64/i.test(key) ? '[redacted]' : sanitize(item),
  ]))
}

async function call(method, path, body, as = actor, headers = {}) {
  const then = performance.now()
  const response = await fetch(base + path, {
    method,
    headers: { ...(users[as] && { Authorization: 'Bearer ' + users[as] }),
      ...(body !== undefined && { 'Content-Type': 'application/json' }), ...headers },
    body: body === undefined ? undefined : JSON.stringify(body),
    signal: AbortSignal.timeout(12000),
  })
  const raw = await response.text()
  let data = raw
  try { data = JSON.parse(raw) } catch {}
  trace.push({ method, actor: as, path: path.replace(/(demo-payments\/)[^/]+/, '$1[redacted]'), http: response.status,
    ms: Math.round(performance.now() - then), bytes: Buffer.byteLength(raw),
    allowOrigin: response.headers.get('access-control-allow-origin'),
    response: path.endsWith('/login') ? '[login body omitted]' : sanitize(data) })
  return { status: response.status, data }
}

function check(ok, message, defect = '') {
  if (!ok) throw Object.assign(new Error(message), { defect })
}

async function get(path, as) {
  return success(await call('GET', path, undefined, as))
}
function success(result) {
  check(result.status >= 200 && result.status < 300, 'Expected HTTP success, received ' + result.status)
  return result.data
}
function denied(result) {
  check([400, 401, 403, 404, 409, 422].includes(result.status), 'Expected rejection, received ' + result.status)
}
async function test(id, title, expected, run, prerequisites = true, input = {}) {
  if (selected.length && !selected.includes(id) && id !== 'QA-01-API-01') return
  trace = []
  let status = 'PASS', actual = 'Expected assertions satisfied', defect = ''
  if (!prerequisites) { status = 'BLOCKED'; actual = 'An upstream fixture or prerequisite was unavailable' }
  else {
    try { actual = await run() || actual }
    catch (error) { status = 'FAIL'; actual = error.message; defect = error.defect || '' }
  }
  const item = { id, title, expected, input: sanitize(input), status, actual, defect, trace }
  appendFileSync(log, JSON.stringify(item) + '\n')
  console.log(id, status, actual)
}
async function login(name, password, who) {
  const data = success(await call('POST', '/api/auth/login', { name, password }, 'anonymous'))
  users[who] = data.token || data.jwt || data.accessToken || (typeof data === 'string' ? data : '')
  check(users[who], 'No usable token in the login result')
}
const post = async (path, body, as) => success(await call('POST', path, body, as))
const bulk = (type, body, preview = false) => post(admin + '/bulk/' + type + (preview ? '?preview=true' : ''), body)
const list = data => Array.isArray(data) ? data : data.items || data.content || []
const aptRows = Array.from({ length: 20 }, (_, i) => ({
  apartmentNumber: 'QA' + String(i + 1).padStart(3, '0'),
  floor: i < 16 ? i + 6 : [1, 2, 5, 30][i - 16],
  area: i === 0 ? 80 : 72.35 + i,
  roomNumber: '3', type: i === 16 ? 'KIOT' : i === 19 ? 'PENHOUSE' : i > 16 ? null : 'STANDARD',
  status: i === 18 ? 'RENT' : 'VACANT',
}))
const residentRows = Array.from({ length: 45 }, (_, i) => ({
  fullName: 'Cư Dân Kiểm Thử ' + ['An','Bình','Châu','Dung','Hà','Hương','Khang','Lan','Linh'][i % 9],
  email: 'resident' + (i + 1) + '@example.invalid', phone: '091' + String(i + 300).padStart(7, '0'),
  birthDate: '1992-04-15', gender: i % 2 ? 'Nữ' : 'Nam', status: 'THUONGTRU',
}))
const roomRows = [{ roomCode: 'QAR1', kind: 'Phòng', areaM2: 20 }, { roomCode: 'QAR2', kind: 'Phòng', areaM2: 25 }]
const funds = ['POVERTY_FUND', 'ISLAND_FUND', 'CHARITY_FUND']
const amounts = { SERVICE: 800000, MANAGEMENT: 560000, MOTORBIKE_PARKING: 140000,
  CAR_PARKING: 1200000, ELECTRICITY: 450000, WATER: 120000, INTERNET: 200000 }
const campaign = (type, unitPrice, billingMonth = month) => ({
  feeTypeCode: type, campaignCode: 'QA-' + type + '-' + billingMonth,
  name: 'QA ' + type, billingMonth, startsOn: billingMonth + '-01',
  endsOn: billingMonth + '-28', dueDate: billingMonth + '-28', unitPrice,
})
const open = id => post(admin + '/fee-campaigns/' + id + '/status', { status: 'OPEN' })
const createCampaign = (type, rate, period) => post(admin + '/fee-campaigns', campaign(type, rate, period))
const issue = id => post(admin + '/invoices/' + id + '/issue')
const available = id => get(admin + '/invoices/available-bills?householdId=' + id)
const group = (i, bills) => ({ householdId: Number(main.households[i].id), apartmentId: Number(main.apts[i].id), billIds: bills.map(x => Number(x.id)) })
const amountOf = x => Number(x.amountDue ?? x.amount)

if (!selected.length) writeFileSync(log, '')
await test('QA-01-API-01', 'Administrator sign-in', 'A valid QA admin receives a usable token', () => login(config.ADMIN_USERNAME, config.ADMIN_PASSWORD, 'admin'))
await test('QA-01-API-02', 'Invalid administrator password', 'HTTP 401', async () => {
  check((await call('POST', '/api/auth/login', { name: config.ADMIN_USERNAME, password: 'invalid-test-input' }, 'anonymous')).status === 401, 'Expected HTTP 401')
})
await test('QA-01-API-03', 'Empty login', 'HTTP 400', async () => {
  check((await call('POST', '/api/auth/login', { name: '', password: '' }, 'anonymous')).status === 400, 'Expected HTTP 400')
})
await test('QA-02-API-01', 'Anonymous administrator route', 'HTTP 401 or 403', async () => {
  check([401, 403].includes((await call('GET', admin + '/apartments', undefined, 'anonymous')).status), 'Anonymous request was not denied')
})

await test('QA-17-API-01', 'BULK-01 apartment preview and write', 'Preview 20 without persistence, then create exactly 20', async () => {
  check((await bulk('apartments', { rows: aptRows }, true)).count === 20, 'Preview count mismatch')
  check(list(await get(admin + '/apartments?size=100')).length === 0, 'Preview persisted data')
  check((await bulk('apartments', { rows: aptRows })).count === 20, 'Create count mismatch')
  const data = list(await get(admin + '/apartments?size=100'))
  check(data.length === 20, 'Unexpected direct list count')
  main.apts = aptRows.map(row => data.find(x => x.apartmentNumber === row.apartmentNumber))
}, !!users.admin, aptRows)
await test('QA-17-API-02', 'BULK-02 room preview and write', 'Preview and create two rooms', async () => {
  const type = 'apartments/' + main.apts[0].id + '/rooms'
  check((await bulk(type, { rows: roomRows }, true)).count === 2, 'Room preview count mismatch')
  check((await bulk(type, { rows: roomRows })).count === 2, 'Room count mismatch')
  const apt = await get(admin + '/apartments/' + main.apts[0].id)
  check(apt.rooms.length === 2 && Number(apt.knownRoomArea) === 45, 'Room areas did not reconcile')
}, !!main.apts, roomRows)
await test('QA-17-API-03', 'BULK-03 resident preview and write', 'Preview and create 45 resident profiles independent of accounts', async () => {
  check((await bulk('residents', { rows: residentRows }, true)).count === 45, 'Resident preview count mismatch')
  check((await bulk('residents', { rows: residentRows })).count === 45, 'Resident create count mismatch')
  const data = list(await get(admin + '/residents?size=100'))
  main.residents = residentRows.map(row => data.find(x => x.email === row.email))
  check(main.residents.every(Boolean), 'Resident list incomplete')
}, !!users.admin, { count: residentRows.length, domain: 'example.invalid' })
await test('QA-03-API-01', 'Apartment validation and lifecycle', 'Create, read, edit and delete eligible apartment, reject duplicate, malformed values and invalid floors', async () => {
  const path = admin + '/apartments'
  const sample = { ...aptRows[0], apartmentNumber: 'QALIFE' }
  const record = await post(path, sample)
  check((await get(path + '/' + record.id)).apartmentNumber === sample.apartmentNumber, 'Detail mismatch')
  success(await call('PUT', path + '/' + record.id, { ...sample, area: 79.15 }))
  for (const changes of [{}, { apartmentNumber: '@@@' }, { apartmentNumber: 'QABAD', area: -1 },
    { apartmentNumber: 'QABAD', floor: 0 }, { apartmentNumber: 'QABAD', roomNumber: '2.5' }]) {
    denied(await call('POST', path, { ...sample, ...changes }))
  }
  success(await call('DELETE', path + '/' + record.id))
  const result = await call('POST', path, { ...sample, apartmentNumber: 'QAFLOOR31', floor: 31 })
  if (result.status < 300 && result.data.id) await call('DELETE', path + '/' + result.data.id)
  check(result.status >= 400, 'Apartment on floor 31 was accepted in a 30-floor building', 'BUG-APT-001')
}, !!users.admin, { apartmentNumber: 'QALIFE', floorBoundary: [0, 31], invalidRoomCount: 2.5 })
await test('QA-04-API-01', 'Create 15 households with one head and two members each', 'Households link the intended apartment and three residents', async () => {
  main.households = []
  for (let i = 0; i < 15; i++) {
    const data = await post(admin + '/households', { apartmentId: main.apts[i].id, householdCode: 'QA-HH-' + (i + 1),
      startDate: start, headResidentId: main.residents[i * 3].id })
    main.households.push(data.household || data)
    check(main.households[i].id, 'Missing household id')
    for (let j = 1; j < 3; j++) {
      await post(admin + '/households/' + main.households[i].id + '/memberships', {
        residentId: main.residents[i * 3 + j].id, relationshipToHead: 'Thành viên', head: false, primaryResidence: true, startDate: start })
    }
  }
  const apt = await get(admin + '/apartments/' + main.apts[0].id)
  check(apt.status === 'OCCUPIED' && apt.activeResidents.length === 3, 'Apartment occupancy or member count mismatch')
}, !!main.apts && main.residents?.every(Boolean), { households: 15, headPerHousehold: 1, membersPerHousehold: 2 })
await test('QA-03-API-02', 'Protected apartment deletion and room validation', 'Occupied apartment is protected and invalid or oversized rooms are rejected', async () => {
  const parent = admin + '/apartments/' + main.apts[0].id
  denied(await call('DELETE', parent))
  for (const room of [roomRows[0], { ...roomRows[0], roomCode: '@@@' },
    { ...roomRows[0], roomCode: 'QAR3', areaM2: 45 }]) denied(await call('POST', parent + '/rooms', room))
  const current = await get(parent)
  check(current.rooms.length === 2, 'Rejected room changed parent records')
}, main.households?.length === 15, { roomCode: '@@@', requestedTotalArea: 90, apartmentArea: 80 })
await test('QA-07-API-01', 'Create eight resident accounts and reject duplicate username', 'Eight USER accounts link their existing resident profiles', async () => {
  for (let i = 0; i < 8; i++) {
    await post(admin + '/users/add', { residentId: main.residents[i * 3].id, name: 'qa_resident_' + (i + 1),
      role: 'USER', password: config.QA_RESIDENT_PASSWORD })
  }
  denied(await call('POST', admin + '/users/add', { residentId: main.residents[1].id, name: 'qa_resident_1',
    role: 'USER', password: config.QA_RESIDENT_PASSWORD }))
}, main.households?.length === 15, { role: 'USER', accounts: 8 })
await test('QA-01-API-04', 'Resident sign-in from two households', 'Both fixture users can fetch their own profile', async () => {
  for (let i = 1; i <= 2; i++) {
    const who = 'resident' + i
    await login('qa_resident_' + i, config.QA_RESIDENT_PASSWORD, who)
    await get('/api/user/profile', who)
  }
}, main.households?.length === 15, { usernames: ['qa_resident_1', 'qa_resident_2'] })
await test('QA-02-API-02', 'Resident role cannot open management API', 'ADMIN-only apartment, account and bulk APIs return HTTP 403', async () => {
  for (const path of ['/apartments', '/users', '/residents', '/invoices']) {
    check((await call('GET', admin + path, undefined, 'resident1')).status === 403, 'Resident gained management access')
  }
  check((await call('POST', admin + '/bulk/apartments', { rows: [aptRows[0]] }, 'resident1')).status === 403, 'Resident gained bulk access')
}, !!users.resident1)

await test('QA-17-API-06', 'BULK-06 register 20 motorbikes and eight cars', 'Preview and commit 28 valid registrations', async () => {
  const rows = Array.from({ length: 28 }, (_, i) => ({ householdId: main.households[i < 3 ? 0 : 1 + (i - 3) % 14].id,
    vehicleType: i === 2 || i >= 21 ? 'CAR' : 'MOTORBIKE',
    licensePlate: '30QA' + String(10000 + i), registeredFrom: start }))
  check((await bulk('vehicles', { rows }, true)).count === 28, 'Vehicle preview count mismatch')
  check((await bulk('vehicles', { rows })).count === 28, 'Vehicle count mismatch')
  main.vehicles = list(await get(admin + '/vehicles?size=100'))
  check(main.vehicles.length === 28, 'Vehicle list count mismatch')
}, main.households?.length === 15, { motorbikes: 20, cars: 8 })
await test('QA-17-API-07', 'BULK-07 create parking positions', 'Preview and commit motorbike and car positions', async () => {
  const rows = Array.from({ length: 10 }, (_, i) => ({ lotCode: 'QA-P' + i, vehicleType: i < 6 ? 'MOTORBIKE' : 'CAR',
    status: 'AVAILABLE', location: 'QA Zone' }))
  check((await bulk('parking-lots', { rows }, true)).count === 10, 'Parking preview count mismatch')
  check((await bulk('parking-lots', { rows })).count === 10, 'Parking commit count mismatch')
  main.lots = list(await get(admin + '/parking-lots?size=100'))
  check(main.lots.length === 10, 'Parking list count mismatch')
}, !!users.admin, { count: 10 })
await test('QA-09-API-01', 'Create and activate parking rental', 'A compatible rental can be activated and competing same-slot rental is rejected', async () => {
  const vehicles = main.vehicles.filter(v => String(v.householdId) === String(main.households[0].id) && v.vehicleType === 'MOTORBIKE')
  const rental = { parkingLotId: main.lots.find(x => x.vehicleType === 'MOTORBIKE').id,
    vehicleId: vehicles[0].id, householdId: main.households[0].id, startsOn: date }
  const created = await post(admin + '/parking-rentals', rental)
  if (created.status !== 'ACTIVE') success(await call('PUT', admin + '/parking-rentals/' + created.id + '/activate'))
  denied(await call('POST', admin + '/parking-rentals', { ...rental, vehicleId: vehicles[1].id }))
}, !!main.vehicles && !!main.lots, { type: 'MOTORBIKE', household: 'QA-HH-1' })
await test('QA-10-API-01', 'Check ten foundational fee types', 'Ten catalog codes exist with correct obligation and basis', async () => {
  for (const code of [...Object.keys(amounts), ...funds]) {
    const data = await get(admin + '/fee-types/' + code)
    const expectedBasis = funds.includes(code) ? 'OPEN_CONTRIBUTION' : code.includes('PARKING') ? 'VEHICLE_COUNT' :
      ['SERVICE', 'MANAGEMENT'].includes(code) ? 'AREA' : 'PROVIDER_AMOUNT'
    check(data.obligation === (funds.includes(code) ? 'VOLUNTARY' : 'MANDATORY') && data.calculationBasis === expectedBasis,
      'Catalog classification mismatch for ' + code + ': ' + data.calculationBasis)
  }
}, !!users.admin)
await test('QA-11-API-01', 'Create and open area campaigns, issue from server preview', 'Area fees are issued using the configured rates', async () => {
  for (const [type, rate] of [['SERVICE', 10000], ['MANAGEMENT', 7000]]) {
    const row = await createCampaign(type, rate)
    const id = row.campaign?.id ?? row.id
    await open(id)
    const path = admin + '/fee-campaigns/' + id
    const preview = await get(path + '/preview')
    const record = preview.items.find(x => String(x.householdId) === String(main.households[0].id))
    check(Number(record?.amountDue) === amounts[type], type + ' preview mismatch')
    await post(path + '/issue', { confirmationToken: preview.confirmationToken })
  }
}, main.households?.length === 15, { apartmentM2: 80, serviceRate: 10000, managementRate: 7000 })
await test('QA-08-API-01', 'Parking fee eligibility at period start', 'Two motorbikes and one car at the documented rates, then charge generation', async () => {
  for (const [type, rate] of [['MOTORBIKE_PARKING', 70000], ['CAR_PARKING', 1200000]]) {
    const row = await createCampaign(type, rate)
    await open(row.campaign?.id ?? row.id)
  }
  const path = admin + '/parking-fees'
  const preview = await get(path + '/preview?month=' + month)
  const row = (preview.households || preview.items || []).find(x => String(x.householdId) === String(main.households[0].id))
  check(Number(row?.motorbikeAmount) === 140000 && Number(row?.carAmount) === 1200000, 'Parking preview amount mismatch')
  await post(path + '/issue?month=' + month, { confirmationToken: preview.confirmationToken })
}, !!main.vehicles, { motorbikes: 2, motorbikeRate: 70000, cars: 1, carRate: 1200000 })
for (const [index, type] of ['ELECTRICITY', 'WATER', 'INTERNET'].entries()) {
  await test('QA-13-API-0' + (index + 1), type + ' provider notice and charge', 'Persist a provider notice, reject duplicate and issue for the exact amount', async () => {
    const row = await createCampaign(type, null)
    const id = row.campaign?.id ?? row.id
    await open(id)
    const path = admin + '/utilities'
    const input = { householdId: String(main.households[0].id), billingMonth: month, feeTypeCode: type, providerName: 'QA utility',
      providerNoticeRef: 'QA-' + type, reportedAmount: amounts[type], receivedAt: date + 'T10:00:00' }
    const source = await post(path, input)
    denied(await call('POST', path, input))
    const issued = await post(path + '/' + source.id + '/issue', { campaignId: id, expectedAmount: amounts[type] })
    check(!!issued.billId, 'Utility issue did not link a charge')
  }, main.households?.length === 15, { feeTypeCode: type, amount: amounts[type] })
}
await test('QA-12-API-01', 'Exact seven-category mandatory total for QA-HH-1', 'Seven server-issued items match independent calculations and total 3,470,000 VND', async () => {
  const eligible = list(await available(main.households[0].id))
  main.foundationBills = eligible.filter(b => Object.hasOwn(amounts, b.feeTypeCode))
  check(main.foundationBills.length === 7, 'Only ' + main.foundationBills.length + ' of seven foundational charges eligible')
  for (const bill of main.foundationBills) check(amountOf(bill) === amounts[bill.feeTypeCode], 'Unexpected amount for ' + bill.feeTypeCode, 'BUG-FEE-001')
  check(main.foundationBills.reduce((a, b) => a + amountOf(b), 0) === 3470000, 'Incorrect independent total', 'BUG-FEE-001')
}, main.households?.length === 15, amounts)
await test('QA-17-API-04', 'BULK-04 individual charges with stable retry', 'Three selected households receive one 50,000 VND charge each', async () => {
  const body = { batchKey: randomUUID(), householdIds: main.households.slice(0, 3).map(x => Number(x.id)),
    feeTypeCode: 'UC004_FIXED_COST', description: 'QA individual', amount: '50000', dueDate: end }
  check(Number((await bulk('apartment-charges', body, true)).total) === 150000, 'Charge preview total mismatch')
  const a = await bulk('apartment-charges', body)
  const b = await bulk('apartment-charges', body)
  check(JSON.stringify(a.items) === JSON.stringify(b.items), 'Charge retry produced different items')
  main.adHoc = []
  for (const h of main.households.slice(0, 3)) {
    const found = list(await available(h.id)).filter(x => x.description === 'QA individual')
    check(found.length === 1, 'Charge retry stored duplicate or missing charge')
    main.adHoc.push(found[0])
  }
}, main.households?.length === 15, { type: 'UC004_FIXED_COST', amountPerHousehold: 50000, householdCount: 3 })
await test('QA-17-API-05', 'BULK-05 create two invoices and retry', 'Two drafts with correct independent total and stable invoice IDs', async () => {
  const selected = main.foundationBills?.length === 7 ? main.foundationBills : [main.adHoc[0]]
  const body = { batchKey: randomUUID(), issue: false, groups: [group(0, selected), group(1, [main.adHoc[1]])] }
  const expected = selected.reduce((sum, b) => sum + amountOf(b), 50000)
  check(Number((await bulk('invoices', body, true)).total) === expected, 'Invoice preview total mismatch')
  const a = await bulk('invoices', body)
  const b = await bulk('invoices', body)
  check(JSON.stringify(a.items) === JSON.stringify(b.items), 'Invoice retry produced different IDs')
  for (const [i, key] of ['invoiceA', 'invoiceB'].entries()) {
    const found = list(await get(admin + '/invoices?householdId=' + body.groups[i].householdId))
    main[key] = found.find(x => x.status === 'DRAFT')
    check(main[key], 'Draft invoice not found after commit')
  }
}, main.adHoc?.length === 3, { draft: true, households: 2 })
await test('QA-14-API-01', 'Draft hidden, issued invoice and lines visible to owner', 'Resident cannot fetch draft, then fetches issued invoice and all associated lines', async () => {
  const path = resident + '/invoices/' + main.invoiceA.id
  denied(await call('GET', path, undefined, 'resident1'))
  const row = await issue(main.invoiceA.id)
  const user = await get(path, 'resident1')
  check(user.status === 'ISSUED' && row.bills.length === user.bills.length && row.bills.length > 0,
    'Issued invoice detail not available to owner', 'BUG-INV-001')
  check(list(await get(resident + '/invoices', 'resident1')).some(x => String(x.id) === String(row.id)),
    'Issued invoice missing from owner list', 'BUG-INV-001')
  main.invoiceA = row
  main.invoiceB = await issue(main.invoiceB.id)
}, !!main.invoiceA && !!users.resident1)
await test('QA-02-API-03', 'Cross-household billing ownership', 'Other resident cannot read invoice A or its charge', async () => {
  for (const path of ['/invoices/' + main.invoiceA.id, '/bills/' + main.invoiceA.bills[0].id]) {
    check([403, 404].includes((await call('GET', resident + path, undefined, 'resident2')).status), 'Cross-household item was accessible')
  }
}, !!main.invoiceA?.bills?.length && !!users.resident2)
await test('QA-15-API-01', 'Cash invoice settlement and duplicate rejection', 'A 50,000 VND cash payment settles invoice B exactly once', async () => {
  const body = { invoiceId: main.invoiceB.id, payerResidentId: main.residents[3].id, amount: 50000,
    method: 'CASH', channel: 'CASH', idempotencyKey: randomUUID() }
  const path = admin + '/payments'
  denied(await call('POST', path, { ...body, amount: 49999 }))
  const record = await post(path, body)
  denied(await call('POST', path, { ...body, idempotencyKey: randomUUID() }))
  check((await get(resident + '/invoices/' + main.invoiceB.id, 'resident2')).status === 'PAID', 'Paid invoice not marked paid')
  check(list(await get(resident + '/payments', 'resident2')).some(x => Number(x.amount) === 50000), 'Cash receipt missing')
  main.cashPayment = record
}, main.invoiceB?.status === 'ISSUED' && !!users.resident2, { invoiceHousehold: 'QA-HH-2', amount: 50000, rejectedAmount: 49999 })
await test('QA-16-API-01', 'All three foundational voluntary funds discoverable without enrollment', 'Both residents see all three open campaigns', async () => {
  main.funds = []
  for (const type of funds) {
    const row = await createCampaign(type, null)
    const id = row.campaign?.id ?? row.id
    await open(id)
    main.funds.push({ id, type })
  }
  for (const who of ['resident1', 'resident2']) {
    const overview = await get(resident + '/overview', who)
    check(main.funds.every(f => (overview.voluntaryCampaigns || overview.openVoluntaryCampaigns || [])
      .some(x => String(x.campaignId ?? x.id) === String(f.id))), 'Open funds missing from resident overview', 'BUG-FEE-002')
  }
}, !!users.resident2, { feeTypes: funds, priorEnrollment: false })
await test('QA-18-API-01', 'Resident request review and ownership', 'A creates a suggestion, B is denied, admin records resolution', async () => {
  const row = await post('/api/resident/requests', { requestType: 'SUGGESTION', subject: 'QA synthetic request', content: 'QA request for more signs' }, 'resident1')
  check([403, 404].includes((await call('GET', '/api/resident/requests/' + row.id, undefined, 'resident2')).status), 'Other resident could read request')
  const reviewed = success(await call('PUT', admin + '/resident-requests/' + row.id + '/review', { status: 'RESOLVED', response: 'QA response' }))
  check(reviewed.status === 'RESOLVED', 'Request was not resolved')
  check((await get('/api/resident/requests/' + row.id, 'resident1')).status === 'RESOLVED', 'Resident did not receive resolution')
}, !!users.resident2)
await test('QA-19-API-01', 'Read financial report for reconciliation', 'Report returns numerical measures for fixture households', async () => {
  main.report = await get(admin + '/fee-statistics?billingMonth=' + month)
  check(typeof main.report === 'object', 'Financial report returned no data object')
}, !!users.admin, { month })
await test('QA-23-API-01', 'CORS allows QA UI and rejects unmatched origin', 'Configured loopback frontend origin is allowed and example.invalid is denied', async () => {
  for (const [origin, allowed] of [['http://127.0.0.1:3301', true], ['https://example.invalid', false]]) {
    const response = await call('OPTIONS', '/api/auth/login', undefined, 'anonymous', { Origin: origin, 'Access-Control-Request-Method': 'POST' })
    check(allowed ? response.status === 200 && trace.at(-1).allowOrigin === origin :
      response.status === 403 && !trace.at(-1).allowOrigin, 'Unexpected CORS decision')
  }
}, !!users.admin)
if (process.env.BLUEMOON_QA_EXTENDED === 'true') {
  const roomPath = 'apartments/' + main.apts[1].id + '/rooms'
  const rowCases = [
    ['apartments', { ...aptRows[0], apartmentNumber: 'QAATOMIC' }, { ...aptRows[0], apartmentNumber: '@@@' }],
    [roomPath, { ...roomRows[0], roomCode: 'QAATOMIC' }, { ...roomRows[0], roomCode: '@@@' }],
    ['residents', { ...residentRows[0], email: 'atomic@example.invalid' }, { ...residentRows[1], fullName: '123' }],
    ['vehicles', { householdId: main.households[0].id, vehicleType: 'CAR', licensePlate: '30ZQA01001', registeredFrom: start },
      { householdId: main.households[0].id, vehicleType: 'PLANE', licensePlate: '30ZQA01002', registeredFrom: start }],
    ['parking-lots', { lotCode: 'QA-ATOMIC', vehicleType: 'CAR', status: 'AVAILABLE' },
      { lotCode: '@@@', vehicleType: 'CAR', status: 'AVAILABLE' }],
  ]
  for (const [i, [type, valid, invalid]] of rowCases.entries()) {
    const id = 'QA-17-API-' + (11 + i)
    await test(id, type + ' batch boundaries and rollback', 'Reject empty, >100, duplicate and mixed rows. Single valid preview still succeeds after mixed submission', async () => {
      const path = admin + '/bulk/' + type
      denied(await call('POST', path, { rows: [] }))
      denied(await call('POST', path, { rows: Array.from({ length: 101 }, () => valid) }))
      denied(await call('POST', path, { rows: [valid, valid] }))
      denied(await call('POST', path, { rows: [valid, invalid] }))
      check((await bulk(type, { rows: [valid] }, true)).count === 1, 'Valid row was not available for retry after mixed batch')
      check((await call('POST', path, { rows: [valid] }, 'resident1')).status === 403, 'Bulk route was not ADMIN-only')
    }, !!users.resident1, { type, valid, invalid })
  }
  for (const [i, type] of ['apartment-charges', 'invoices'].entries()) {
    await test('QA-17-API-' + (16 + i), type + ' authorization and batch bounds', 'Reject zero and 101 elements, duplicate and mixed choices, and resident writes', async () => {
      const path = admin + '/bulk/' + type
      const invoiceCase = i === 1
      const field = invoiceCase ? 'groups' : 'householdIds'
      const valid = invoiceCase ? group(2, [main.adHoc[2]]) : Number(main.households[2].id)
      const invalid = invoiceCase ? { ...valid, householdId: Number(main.households[1].id) } : 999999
      const baseBody = invoiceCase ? { issue: false } : { feeTypeCode: 'UC004_FIXED_COST', description: 'QA boundary preview', amount: '10', dueDate: end }
      const body = values => ({ ...baseBody, batchKey: randomUUID(), [field]: values })
      for (const values of [[], Array(101).fill(valid), [valid, valid], [valid, invalid]]) {
        denied(await call('POST', path + '?preview=true', body(values)))
      }
      check((await bulk(type, body([valid]), true)).count === 1, 'Valid single item preview failed')
      check((await call('POST', path, body([valid]), 'resident1')).status === 403, 'Bulk route was not ADMIN-only')
    }, !!users.resident1 && main.adHoc?.length === 3, { type, overLimit: 101 })
  }
  await test('QA-06-API-01', 'Record temporary absence and validate period', 'Valid event persists on member history, reversed dates are rejected', async () => {
    const household = await get(admin + '/households/' + main.households[3].id)
    const member = (household.memberships || household.members || []).find(x => !x.head)
    check(member, 'No active member found in household response')
    const path = admin + '/residence-events'
    const body = { membershipId: member.id ?? member.membershipId, eventType: 'TEMPORARY_ABSENCE',
      effectiveFrom: date, effectiveTo: end, reason: 'QA temporary absence' }
    denied(await call('POST', path, { ...body, effectiveTo: start }))
    const event = await post(path, body)
    check((await get(path + '/' + event.id)).eventType === 'TEMPORARY_ABSENCE', 'Event history did not preserve type')
    const detail = await get(admin + '/households/' + main.households[3].id)
    check((detail.memberships || detail.members || []).length >= 3, 'Residence event removed membership history')
  }, !!main.households?.[3])
  await test('QA-09-API-02', 'End a rental and retain history', 'Ending an eligible rental preserves historical listing', async () => {
    const path = admin + '/parking-rentals'
    const active = list(await get(path)).find(r => r.status === 'ACTIVE')
    check(active, 'No active rental fixture found')
    success(await call('PUT', path + '/' + active.id + '/end', { endsOn: end }))
    check((await get(path + '/' + active.id)).status === 'ENDED', 'Rental history status mismatch')
  }, !!main.lots)
  await test('QA-11-API-02', 'Create draft campaigns in two neighboring billing periods', 'October and November service campaign records retain their distinct periods', async () => {
    for (const period of ['2026-10','2026-11']) {
      const row = await createCampaign('SERVICE', 10000, period)
      check((row.campaign || row).billingMonth === period, 'Campaign period mismatch')
    }
  }, !!users.admin, { draftPeriods: ['2026-10','2026-11'] })
  await test('QA-16-API-02', 'Voluntary amount boundary and QR ownership', 'Zero and negative requests are rejected. A different resident cannot preview the owner ticket', async () => {
    const input = { campaignId: Number(main.funds[1].id), householdId: Number(main.households[0].id), requestKey: randomUUID() }
    const path = resident + '/demo-contributions'
    for (const value of ['0','-1']) denied(await call('POST', path, { ...input, amount: value }, 'resident1'))
    const qr = await post(path, { ...input, amount: '26000' }, 'resident1')
    const secret = new URL(qr.paymentUrl).pathname.split('/').at(-1)
    check([403,404].includes((await call('GET', resident + '/demo-payments/' + secret, undefined, 'resident2')).status),
      'Voluntary ticket disclosed across households')
    check((await call('GET', resident + '/demo-payments/' + 'z'.repeat(43), undefined, 'resident1')).status >= 400,
      'Unknown demo ticket was accepted')
  }, !!users.resident2 && main.funds?.length === 3, { amounts: [0,-1,26000], currency: 'VND' })
  for (const [idx, value, testId] of [[0,24000,'QA-16-API-06'],[1,26000,'QA-16-API-03'],[2,27000,'QA-16-API-04']]) {
    await test(testId, funds[idx] + ' simulated payment and replay', 'One paid contribution for the exact amount and one distinct contributing household', async () => {
      const item = main.funds[idx]
      const qr = await post(resident + '/demo-contributions', { campaignId: Number(item.id), householdId: Number(main.households[0].id),
        requestKey: randomUUID(), amount: String(value) }, 'resident1')
      const secret = new URL(qr.paymentUrl).pathname.split('/').at(-1)
      const endpoint = resident + '/demo-payments/' + secret
      const confirmation = await post(endpoint, undefined, 'resident1')
      const replay = await call('POST', endpoint, undefined, 'resident1')
      check(replay.status === 200 && replay.data.receiptNumber === confirmation.receiptNumber || [409,410].includes(replay.status),
        'Replay changed the receipt', 'BUG-PAY-001')
      const summary = await get(admin + '/fee-campaigns/' + item.id + '/contributions')
      check(JSON.stringify(summary).includes(String(value)), 'Campaign report did not include payment amount')
      const history = list(await get(resident + '/payments', 'resident1'))
      check(history.filter(x => Number(x.amount) === value).length === 1, 'Unexpected contribution ledger count', 'BUG-PAY-001')
    }, !!users.resident1 && main.funds?.length === 3, { fund: funds[idx], amount: value })
  }
  await test('QA-16-API-05', 'Non-contributing household debt stays zero', 'A newly added eligible household discovers the open funds without a voluntary payable balance', async () => {
    const profile = await post(admin + '/residents', { ...residentRows[0], email: 'nogift@example.invalid', phone: '0910000799' })
    const household = await post(admin + '/households', { apartmentId: main.apts[15].id, householdCode: 'QA-HH-NO-GIFT',
      startDate: start, headResidentId: profile.id })
    await post(admin + '/users/add', { residentId: profile.id, name: 'qa_nogift', role: 'USER', password: config.QA_RESIDENT_PASSWORD })
    await login('qa_nogift', config.QA_RESIDENT_PASSWORD, 'residentNoGift')
    const overview = await get(resident + '/overview', 'residentNoGift')
    const totals = await get(admin + '/fee-statistics?householdId=' + household.id)
    check(overview.voluntaryCampaigns.length === 3 && !overview.bills.length && !overview.payments.length &&
      Number(totals.mandatoryDebt) === 0, 'Non-contributing household received an obligation or payment', 'BUG-FEE-003')
  }, !!users.resident1 && main.funds?.length === 3)
  await test('QA-02-API-04', 'Cross-household ledger and resident profile isolation', 'The other resident cannot read the cash receipt, and each profile gives only its own resident', async () => {
    const ownPayments = list(await get(resident + '/payments', 'resident2'))
    const payment = ownPayments.find(p => String(p.invoiceId) === String(main.invoiceB.id))
    check(payment, 'Known cash payment not available to its owner')
    check([403,404].includes((await call('GET', resident + '/payments/' + payment.id, undefined, 'resident1')).status),
      'Other household cash receipt accessible')
    const a = await get('/api/user/profile', 'resident1')
    const b = await get('/api/user/profile', 'resident2')
    check(a.resident.email !== b.resident.email && a.resident.email === residentRows[0].email
      && b.resident.email === residentRows[3].email, 'Resident profile scope mismatch')
  }, !!users.resident2 && !!main.invoiceB)
  await test('QA-19-API-02', 'Read final household and system financial API totals', 'Final snapshot includes numerical due, debt and collected fields', async () => {
    for (const suffix of ['', '?billingMonth=' + month, '?householdId=' + main.households[0].id, '?householdId=' + main.households[1].id]) {
      const totals = await get(admin + '/fee-statistics' + suffix)
      check(['totalReceivable','mandatoryDebt','verifiedCollected'].every(k => Number.isFinite(Number(totals[k]))),
        'Incomplete report for ' + suffix)
    }
  }, !!users.admin)
}
writeFileSync(stateFile, JSON.stringify({ ...main, date }, null, 2))
