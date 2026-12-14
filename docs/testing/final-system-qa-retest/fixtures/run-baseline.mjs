import { mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { spawnSync } from 'node:child_process'

const scripts = {
  api: 'api-audit.mjs',
  browser: 'browser-audit.mjs',
  compare: 'compare-browser.mjs',
  originalPreview: 'original-preview.mjs',
}
const filename = scripts[process.argv[2]]
if (!filename) throw new Error('Specify api, browser, compare or originalPreview')

const historical = 'docs/testing/final-system-qa'
const retest = historical + '-retest'
const runtime = resolve('.tmp/final-qa-retest')
mkdirSync(resolve(retest, 'evidence/performance'), { recursive: true })
let source = readFileSync(resolve(historical, 'fixtures', filename), 'utf8')
  .replaceAll(historical, retest)
  .replaceAll('final-system-qa-current', 'final-qa-retest')
  .replaceAll('127.0.0.1:3300', '127.0.0.1:3310')
  .replaceAll('127.0.0.1:3301', '127.0.0.1:3311')
  .replaceAll('127.0.0.1:19090', '127.0.0.1:19190')
  .replaceAll('port: 19090', 'port: 19190')
  .replaceAll('.listen(3300,', '.listen(3310,')

if (process.argv[2] === 'browser') {
  source = source.replaceAll("toggle.locator('.sr-only').textContent()", "toggle.getAttribute('aria-label')")
}
if (process.argv[2] === 'api') {
  // The independent cancellation scenario consumes the historical ad hoc test bill.
  source = source.replace('group(2, [main.adHoc[2]])',
    'group(2, list(await available(main.households[2].id)).slice(0, 1))')
}
if (process.argv[2] === 'compare') {
  const expected = process.env.BLUEMOON_QA_DASHBOARD?.split(',')
  if (expected?.length === 3) {
    for (const [i, value] of ['32.284.300', '28.764.300', '3.622.000'].entries()) {
      const target = Number(expected[i])
      if (!Number.isSafeInteger(target)) throw new Error('Invalid independent Dashboard amount')
      source = source.replaceAll(value, new Intl.NumberFormat('vi-VN').format(target))
        .replaceAll(value.replaceAll('.', ','), new Intl.NumberFormat('en-US').format(target))
    }
  }
  // A separate V2 UI runner verifies the seven bulk dialogs on independent fixtures.
  source = source.replace("await test('QA-17-UI-01',", "if (!process.env.BLUEMOON_QA_SKIP_COMPARE_BULK) await test('QA-17-UI-01',")
}

const path = resolve(runtime, filename)
writeFileSync(path, source)
const result = spawnSync(process.execPath, [path], { stdio: 'inherit' })
if (result.error) throw result.error
process.exitCode = result.status ?? 1
