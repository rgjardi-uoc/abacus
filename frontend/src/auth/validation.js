export function profileErrors({ fullName, email }) {
  const errors = {}
  if (!fullName.trim() || fullName.trim().length > 120) errors.fullName = 'Introduce tu nombre y apellidos (máximo 120 caracteres).'
  if (!email.trim() || email.trim().length > 180 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/u.test(email.trim())) errors.email = 'Introduce un correo electrónico válido (máximo 180 caracteres).'
  return errors
}

export function passwordError(password) {
  if (!password.trim()) return 'La contraseña no puede estar vacía ni contener solo espacios.'
  if ([...password].length < 8) return 'La contraseña debe tener al menos 8 caracteres.'
  if (new TextEncoder().encode(password).length > 72) return 'La contraseña es demasiado larga. Usa menos caracteres; los acentos y símbolos pueden ocupar más espacio.'
  return ''
}

export const roleLabel = (role) => role === 'ADMIN' ? 'Administrador' : 'Recursos Humanos'
