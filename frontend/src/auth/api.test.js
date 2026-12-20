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

test('JSON requests send only the supplied payload and return the decoded response', async () => {
  const payload = { name: 'Plan 2028', description: null }
  const result = await request('/api/scenarios', {
    method: 'POST', body: payload,
    fetcher: async (path, options) => {
      assert.equal(path, '/api/scenarios')
      assert.equal(options.method, 'POST')
      assert.equal(options.headers.Accept, 'application/json')
      assert.equal(options.headers['Content-Type'], 'application/json')
      assert.equal(Object.hasOwn(options.headers, 'Authorization'), false)
      assert.deepEqual(JSON.parse(options.body), payload)
      assert.equal(options.cache, 'no-store')
      return new Response(JSON.stringify({ id: 101, ...payload }), { status: 201 })
    },
  })
  assert.deepEqual(result, { id: 101, name: 'Plan 2028', description: null })
})

test('authentication failures without JSON retain their HTTP status and a safe message', async () => {
  for (const [status, code, message] of [[401, 'UNAUTHORIZED', /Vuelve a iniciar sesión/u], [403, 'FORBIDDEN', /No tienes permiso/u]]) {
    await assert.rejects(request('/api/scenarios', {
      fetcher: async () => new Response('Internal proxy response', { status }),
    }), (error) => {
      assert.equal(error.status, status)
      assert.equal(error.code, code)
      assert.match(errorText(error), message)
      assert.doesNotMatch(errorText(error), /Internal/u)
      return true
    })
  }
})

test('a successful status with unreadable JSON is reported as an error', async () => {
  await assert.rejects(request('/api/scenarios', {
    fetcher: async () => new Response('<html>Unexpected proxy page</html>', { status: 200 }),
  }), (error) => {
    assert.equal(error.code, 'UNKNOWN_ERROR')
    assert.equal(error.status, 200)
    assert.doesNotMatch(errorText(error), /proxy/u)
    return true
  })
})

test('a request that exceeds its deadline is aborted and reports a timeout', async (context) => {
  context.mock.timers.enable({ apis: ['setTimeout'] })
  let signal
  const pending = request('/api/scenarios', {
    fetcher: async (path, options) => {
      signal = options.signal
      return new Promise((_, reject) => {
        signal.addEventListener('abort', () => reject(new DOMException('Aborted', 'AbortError')), { once: true })
      })
    },
  })
  const rejected = assert.rejects(pending, (error) => {
    assert.equal(error.code, 'REQUEST_TIMEOUT')
    assert.match(errorText(error), /tardando demasiado/u)
    return true
  })
  context.mock.timers.tick(11999)
  assert.equal(signal.aborted, false)
  context.mock.timers.tick(1)
  await rejected
  assert.equal(signal.aborted, true)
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
