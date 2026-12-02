const messages = {
  INVALID_CREDENTIALS: 'El correo, el usuario o la contraseña no son correctos.',
  UNAUTHORIZED: 'Tu sesión ya no es válida. Vuelve a iniciar sesión.',
  FORBIDDEN: 'No tienes permiso para realizar esta acción.',
  EMAIL_ALREADY_EXISTS: 'Ya existe una cuenta con ese correo electrónico.',
  VALIDATION_ERROR: 'Revisa los campos indicados antes de continuar.',
  USER_NOT_FOUND: 'No se ha encontrado la cuenta. Actualiza el listado e inténtalo de nuevo.',
  LAST_ACTIVE_ADMIN: 'Debe quedar al menos un administrador activo.',
  NETWORK_ERROR: 'No se ha podido conectar. Comprueba tu conexión e inténtalo de nuevo.',
  REQUEST_TIMEOUT: 'La operación está tardando demasiado. Inténtalo de nuevo.',
  UNKNOWN_ERROR: 'No se ha podido completar la operación. Inténtalo de nuevo más tarde.',
}

const invalidFields = {
  fullName: 'Introduce un nombre y apellidos de hasta 120 caracteres.',
  email: 'Introduce un correo electrónico válido de hasta 180 caracteres.',
  password: 'La contraseña debe tener al menos 8 caracteres y no superar 72 bytes.',
  identifier: 'Introduce tu correo electrónico o nombre de usuario.',
  role: 'Selecciona un rol válido.',
  active: 'Selecciona un estado válido.',
}

export class ApiError extends Error {
  constructor(code = 'UNKNOWN_ERROR', status = 0, fieldErrors = {}) {
    super(`Request failed (${code}).`)
    this.name = 'ApiError'
    this.code = code
    this.status = status
    this.userMessage = messages[code] ?? messages.UNKNOWN_ERROR
    this.fieldErrors = {}
    const fields = Array.isArray(fieldErrors)
      ? fieldErrors.map((error) => error?.field)
      : Object.keys(fieldErrors ?? {})
    for (const field of fields) {
      if (invalidFields[field]) this.fieldErrors[field] = invalidFields[field]
    }
  }
}

export const errorText = (error) => error?.userMessage ?? messages.UNKNOWN_ERROR

export async function request(path, { method = 'GET', body, token, fetcher = globalThis.fetch } = {}) {
  const controller = new AbortController()
  const timeout = setTimeout(() => controller.abort(), 12000)
  try {
    const response = await fetcher(path, {
      method,
      headers: {
        Accept: 'application/json',
        ...(body !== undefined ? { 'Content-Type': 'application/json' } : {}),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: body !== undefined ? JSON.stringify(body) : undefined,
      signal: controller.signal,
      cache: 'no-store',
    })
    const data = response.status === 204 ? null : await response.json().catch(() => null)
    if (!response.ok) {
      const code = data?.code ?? ({ 401: 'UNAUTHORIZED', 403: 'FORBIDDEN' }[response.status])
      throw new ApiError(code, response.status, data?.fieldErrors)
    }
    if (response.status !== 204 && data === null) throw new ApiError('UNKNOWN_ERROR', response.status)
    return data
  } catch (error) {
    if (error instanceof ApiError) throw error
    throw new ApiError(error.name === 'AbortError' ? 'REQUEST_TIMEOUT' : 'NETWORK_ERROR')
  } finally {
    clearTimeout(timeout)
  }
}
