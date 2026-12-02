import assert from 'node:assert/strict'
import test from 'node:test'
import { createSession } from './session.js'
import { ApiError } from './api.js'

const currentTime = Date.parse('2026-12-02T10:00:00Z')
const future = '2026-12-02T11:00:00Z'
const user = { id: 1, fullName: 'Administrador', email: 'admin@abacus.test', username: 'admin', role: 'ADMIN', active: true }

function memoryStorage(saved = null) {
  let value = saved
  return { getItem: () => value, setItem: (key, next) => { value = next }, removeItem: () => { value = null } }
}

function setup(send, saved = null) {
  const storage = memoryStorage(saved)
  let timer
  const session = createSession({ storage, send, now: () => currentTime, schedule: (callback) => { timer = callback; return 1 }, cancel: () => {} })
  return { session, storage, expire: () => timer() }
}

test('restoring a session checks the server identity instead of trusting stored role data', async () => {
  const calls = []
  const { session } = setup(async (path, options) => {
    calls.push({ path, token: options.token })
    return { ...user, role: 'RRHH' }
  }, JSON.stringify({ accessToken: 'saved-token', expiresAt: future, user: { role: 'ADMIN' } }))
  await Promise.all([session.initialize(), session.initialize()])
  assert.deepEqual(calls, [{ path: '/api/users/me', token: 'saved-token' }])
  assert.equal(session.state.user.role, 'RRHH')
})

test('an expired or damaged saved session is removed without making an authenticated request', async () => {
  for (const saved of ['invalid json', JSON.stringify({ accessToken: 'old-token', expiresAt: '2026-12-02T09:00:00Z' })]) {
    let called = false
    const { session, storage } = setup(async () => { called = true }, saved)
    await session.initialize()
    assert.equal(called, false)
    assert.equal(session.state.accessToken, null)
    assert.equal(storage.getItem(), null)
    assert.equal(session.state.ready, true)
  }
})

test('a revoked token clears memory and storage as soon as the server rejects it', async () => {
  const { session, storage } = setup(async () => { throw new ApiError('UNAUTHORIZED', 401) }, JSON.stringify({ accessToken: 'revoked-token', expiresAt: future }))
  await session.initialize()
  assert.equal(session.state.user, null)
  assert.equal(session.state.accessToken, null)
  assert.equal(storage.getItem(), null)
  assert.match(session.state.notice, /Vuelve a iniciar sesión/)
})

test('login stores only token and expiry, never credentials or role claims', async () => {
  const { session, storage } = setup(async () => ({ accessToken: 'new-token', expiresAt: future, user }))
  await session.login('admin', 'password-never-stored')
  assert.deepEqual(JSON.parse(storage.getItem()), { accessToken: 'new-token', expiresAt: future })
  assert.equal(session.state.user.username, 'admin')
})

test('an unauthorized response from an old request cannot sign out a newer session', async () => {
  let rejectOldRequest
  const { session } = setup(async (path, options) => {
    if (path === '/api/users/login') return { accessToken: `${options.body.identifier}-token`, expiresAt: future, user }
    return new Promise((resolve, reject) => { rejectOldRequest = reject })
  })
  await session.login('old', 'password')
  const oldRequest = session.authorizedRequest('/api/admin/users')
  const rejection = assert.rejects(oldRequest, { status: 401 })
  await session.login('new', 'password')
  rejectOldRequest(new ApiError('UNAUTHORIZED', 401))
  await rejection
  assert.equal(session.state.accessToken, 'new-token')
  assert.equal(session.state.user.id, 1)
})

test('logout clears the browser immediately while revoking the captured token remotely', async () => {
  let finishLogout
  let capturedToken
  const { session, storage } = setup(async (path, options) => {
    if (path === '/api/users/login') return { accessToken: 'active-token', expiresAt: future, user }
    capturedToken = options.token
    return new Promise((resolve) => { finishLogout = resolve })
  })
  await session.login('admin', 'password')
  const pending = session.logout()
  assert.equal(session.state.user, null)
  assert.equal(storage.getItem(), null)
  assert.equal(capturedToken, 'active-token')
  finishLogout(null)
  await pending
})

test('editing another account keeps access while changing the current role ends the session', async () => {
  const { session, storage } = setup(async () => ({ accessToken: 'active-token', expiresAt: future, user }))
  await session.login('admin', 'password')
  session.updateUser({ ...user, id: 2, role: 'RRHH' })
  assert.equal(session.state.accessToken, 'active-token')
  session.updateUser({ ...user, role: 'RRHH' })
  assert.equal(session.state.accessToken, null)
  assert.equal(storage.getItem(), null)
  assert.match(session.state.notice, /permisos han cambiado/)
})
