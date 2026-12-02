import { reactive } from 'vue'
import { ApiError, errorText, request } from './api.js'

const SESSION_KEY = 'abacus.session'

function browserStorage() {
  try { return globalThis.sessionStorage } catch { return null }
}

export function createSession({ storage = browserStorage(), send = request, now = () => Date.now(), schedule = setTimeout, cancel = clearTimeout } = {}) {
  const state = reactive({ accessToken: null, expiresAt: null, user: null, ready: false, notice: '' })
  let version = 0
  let expirationTimer
  let initialization
  let verification

  function clear(notice = '') {
    version += 1
    cancel(expirationTimer)
    state.accessToken = null
    state.expiresAt = null
    state.user = null
    state.notice = notice
    verification = null
    try { storage?.removeItem(SESSION_KEY) } catch { }
  }

  function startExpirationTimer() {
    cancel(expirationTimer)
    const remaining = Date.parse(state.expiresAt) - now()
    if (remaining <= 0) {
      clear('Tu sesión ha caducado. Vuelve a iniciar sesión.')
      return
    }
    expirationTimer = schedule(() => {
      if (Date.parse(state.expiresAt) > now()) startExpirationTimer()
      else clear('Tu sesión ha caducado. Vuelve a iniciar sesión.')
    }, Math.min(remaining, 2147483647))
  }

  function save() {
    try { storage?.setItem(SESSION_KEY, JSON.stringify({ accessToken: state.accessToken, expiresAt: state.expiresAt })) } catch { }
  }

  async function authorizedRequest(path, options = {}) {
    const currentVersion = version
    const token = state.accessToken
    if (!token || Date.parse(state.expiresAt) <= now()) {
      clear('Tu sesión ha caducado. Vuelve a iniciar sesión.')
      throw new ApiError('UNAUTHORIZED', 401)
    }
    try {
      const result = await send(path, { ...options, token })
      if (version !== currentVersion) throw new ApiError('UNAUTHORIZED', 401)
      return result
    } catch (error) {
      if (error.status === 401 && version === currentVersion) clear('Tu sesión ya no es válida. Vuelve a iniciar sesión.')
      throw error
    }
  }

  async function verify() {
    if (!state.accessToken) return null
    if (verification) return verification
    const currentVersion = version
    verification = authorizedRequest('/api/users/me')
      .then((user) => {
        if (version === currentVersion) state.user = user
        return user
      })
      .finally(() => { if (version === currentVersion) verification = null })
    return verification
  }

  async function initialize() {
    if (state.ready) return
    if (initialization) return initialization
    initialization = (async () => {
      try {
        const saved = JSON.parse(storage?.getItem(SESSION_KEY) ?? 'null')
        if (typeof saved?.accessToken === 'string' && Number.isFinite(Date.parse(saved?.expiresAt))) {
          state.accessToken = saved.accessToken
          state.expiresAt = saved.expiresAt
          startExpirationTimer()
          if (state.accessToken) await verify()
        } else clear()
      } catch (error) {
        clear(error instanceof ApiError ? errorText(error) : '')
      } finally { state.ready = true }
    })()
    return initialization
  }

  async function login(identifier, password) {
    const result = await send('/api/users/login', { method: 'POST', body: { identifier, password } })
    clear()
    state.accessToken = result.accessToken
    state.expiresAt = result.expiresAt
    state.user = result.user
    state.ready = true
    save()
    startExpirationTimer()
  }

  async function logout() {
    const token = state.accessToken
    clear()
    if (token) {
      try { await send('/api/users/logout', { method: 'POST', token }) }
      catch { state.notice = 'Has salido de este navegador. No se ha podido confirmar el cierre; la sesión caducará automáticamente.' }
    }
  }

  function updateUser(user) {
    if (state.user?.id !== user.id) return
    if (!user.active || state.user.role !== user.role) clear('Tus permisos han cambiado. Vuelve a iniciar sesión.')
    else state.user = user
  }

  return { state, initialize, login, logout, verify, clear, authorizedRequest, updateUser }
}

export const auth = createSession()
