import { readdirSync, readFileSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'

const root = 'docs/testing/final-system-qa-retest/evidence'
const config = JSON.parse(readFileSync(process.env.BLUEMOON_QA_CONFIG, 'utf8').replace(/^﻿/, ''))
const secrets = ['ADMIN_PASSWORD', 'DB_PASSWORD', 'JWT_SECRET', 'QA_RESIDENT_PASSWORD'].map(key => config[key]).filter(Boolean)
for (const name of readdirSync(root, { recursive: true })) {
  if (!/.(jsonl|json|log|txt|tsv|stderr|md|exit)$/.test(name)) continue
  const path = join(root, name)
  const original = readFileSync(path, 'utf8')
  let sanitized = original
    .replace(/(demo-payments?\/|demoToken=)[A-Za-z0-9_-]{43}/g, '$1[redacted]')
    .replace(/eyJ[A-Za-z0-9_-]{12,}.[A-Za-z0-9_-]{10,}.[A-Za-z0-9_-]{10,}/g, '[JWT redacted]')
  for (const secret of secrets) sanitized = sanitized.replaceAll(secret, '[secret redacted]')
  if (sanitized !== original) {
    writeFileSync(path, sanitized)
    console.log('Redacted token or test credential from', name)
  }
}
console.log('Evidence redaction check completed.')
