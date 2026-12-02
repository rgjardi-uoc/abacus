import assert from 'node:assert/strict'
import test from 'node:test'
import { ApiError, errorText, request } from './api.js'
import { passwordError } from './validation.js'

test('backend details are never exposed in translated errors', async () => {
  await assert.rejects(request('/api/users/login', {
    fetcher: async () => new Response(JSON.stringify({ code: 'INVALID_CREDENTIALS', message: 'Internal database details' }), { status: 401 }),
  }), (error) => {
    assert.equal(error.code, 'INVALID_CREDENTIALS')
    assert.match(error.message, /^Request failed/)
    assert.match(errorText(error), /no son correctos/)
    assert.doesNotMatch(errorText(error), /database/)
    return true
  })

  await assert.rejects(request('/api/admin/users', {
    fetcher: async () => new Response('Proxy error details', { status: 500 }),
  }), (error) => {
    assert.match(errorText(error), /No se ha podido completar/)
    assert.doesNotMatch(errorText(error), /Proxy/)
    return true
  })
})

test('network failures and field errors have safe Spanish messages', async () => {
  await assert.rejects(request('/api/users/register', {
    fetcher: async () => { throw new TypeError('Failed to fetch secret internal address') },
  }), (error) => {
    assert.equal(error.code, 'NETWORK_ERROR')
    assert.match(errorText(error), /Comprueba tu conexión/)
    return true
  })
  const error = new ApiError('VALIDATION_ERROR', 400, { email: 'must be valid', internal: 'internal detail' })
  assert.deepEqual(error.fieldErrors, { email: 'Introduce un correo electrónico válido de hasta 180 caracteres.' })
  assert.match(errorText(new Error('Unexpected internal details')), /No se ha podido completar/)
})

test('authenticated requests attach the token and accept empty logout responses', async () => {
  let received
  const result = await request('/api/users/logout', {
    method: 'POST', token: 'test-token',
    fetcher: async (path, options) => {
      received = { path, options }
      return new Response(null, { status: 204 })
    },
  })
  assert.equal(result, null)
  assert.equal(received.options.headers.Authorization, 'Bearer test-token')
  assert.equal(received.options.body, undefined)
})

test('password limits apply to UTF-8 bytes rather than only character count', () => {
  assert.equal(passwordError('a'.repeat(72)), '')
  assert.notEqual(passwordError('a'.repeat(73)), '')
  assert.equal(passwordError('á'.repeat(36)), '')
  assert.notEqual(passwordError('á'.repeat(37)), '')
  assert.equal(passwordError('🔐'.repeat(18)), '')
  assert.notEqual(passwordError('🔐'.repeat(19)), '')
  assert.notEqual(passwordError('short'), '')
})

test('blank passwords are rejected and supplementary Unicode characters count once', () => {
  assert.notEqual(passwordError('        '), '')
  assert.notEqual(passwordError('\t \n \t   '), '')
  assert.notEqual(passwordError('🔐'.repeat(7)), '')
  assert.equal(passwordError('🔐'.repeat(8)), '')
  assert.equal(passwordError('a 🔐bcdef'), '')
})
