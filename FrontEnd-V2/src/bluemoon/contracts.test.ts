import { describe, expect, it } from 'vitest'
import { parseBusinessJson } from './json'
import { readSession } from './session'

describe('legacy BlueMoon API identifiers', () => {
  it('preserves Java Long identifiers in objects and arrays', () => {
    expect(parseBusinessJson('{"id":9223372036854775807,"ids":[7,9007199254740993],"negative":-9007199254740993}')).toEqual({
      id: '9223372036854775807', ids: [7, '9007199254740993'], negative: '-9007199254740993',
    })
  })

  it('preserves text, escaped quotes, amounts, and date strings', () => {
    const json = '{"text":"large \\"number\\" 9223372036854775807","amount":1250.50,"period":"2026-12","large":1e18}'
    expect(parseBusinessJson(json)).toEqual({
      text: 'large "number" 9223372036854775807', amount: 1250.5, period: '2026-12', large: 1e18,
    })
  })
})

function token(claims: object) {
  return 'header.' + btoa(JSON.stringify(claims)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '') + '.signature'
}

describe('BlueMoon route session', () => {
  it('accepts the existing ADMIN and USER roles while the token is current', () => {
    const exp = Math.floor(Date.now() / 1000) + 60
    expect(readSession(token({ role: 'ROLE_ADMIN', sub: 'admin', exp }))).toEqual({ role: 'ROLE_ADMIN', sub: 'admin', exp })
    expect(readSession(token({ role: 'ROLE_USER', sub: 'resident', exp }))).toEqual({ role: 'ROLE_USER', sub: 'resident', exp })
  })

  it('rejects malformed, expired, and unrecognized-role sessions', () => {
    expect(readSession('invalid')).toBeNull()
    expect(readSession(token({ role: 'ROLE_USER', sub: 'resident', exp: 100 }))).toBeNull()
    expect(readSession(token({ role: 'ROLE_OTHER', sub: 'resident', exp: 9_999_999_999 }))).toBeNull()
  })
})
