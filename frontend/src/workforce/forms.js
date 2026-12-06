const currencyFormatter = new Intl.NumberFormat('es-ES', { style: 'currency', currency: 'EUR', minimumFractionDigits: 2, maximumFractionDigits: 2 })
const percentageFormatter = new Intl.NumberFormat('es-ES', { maximumFractionDigits: 2 })
export const statusLabels = { ACTIVE: 'Activo', UPCOMING: 'Próxima incorporación', TERMINATED: 'De baja' }

export const formatMoney = (value) => currencyFormatter.format(value)
export const formatPercentage = (value) => `${percentageFormatter.format(value)} %`
export const normalizeDecimal = (value) => String(value).trim().replace(',', '.')

export function decimalError(value, maximum = '9999999999.99') {
  const normalized = normalizeDecimal(value)
  if (!/^\d+(?:\.\d{1,2})?$/u.test(normalized)) return 'Introduce un importe no negativo con un máximo de dos decimales, sin separadores de miles.'
  const cents = (text) => {
    const [whole, fraction = ''] = text.split('.')
    return BigInt(whole) * 100n + BigInt(fraction.padEnd(2, '0'))
  }
  if (cents(normalized) > cents(maximum)) return maximum === '100' ? 'La jornada debe estar entre el 0 % y el 100 %.' : 'El importe no puede superar 9.999.999.999,99 €.'
  return ''
}

export function validDate(value) {
  if (!/^\d{4}-\d{2}-\d{2}$/u.test(value)) return false
  const date = new Date(`${value}T00:00:00Z`)
  return Number.isFinite(date.getTime()) && date.toISOString().slice(0, 10) === value
}

export function employeeErrors(form) {
  const errors = {}
  for (const [field, label, maximum] of [['firstName', 'nombre', 80], ['lastName', 'apellidos', 140], ['jobTitle', 'puesto', 100]]) {
    if (!form[field].trim() || form[field].trim().length > maximum) errors[field] = `Introduce ${label} (máximo ${maximum} caracteres).`
  }
  if (!form.departmentId) errors.departmentId = 'Selecciona un departamento.'
  for (const field of ['annualGrossSalary', 'annualSalarySupplements']) {
    const message = decimalError(form[field])
    if (message) errors[field] = message
  }
  const workloadError = decimalError(form.workloadPercentage, '100')
  if (workloadError) errors.workloadPercentage = workloadError
  if (!validDate(form.hireDate)) errors.hireDate = 'Introduce una fecha de incorporación válida.'
  if (form.terminationDate && (!validDate(form.terminationDate) || (validDate(form.hireDate) && form.terminationDate < form.hireDate))) {
    errors.terminationDate = 'La fecha de baja debe ser igual o posterior a la incorporación.'
  }
  return errors
}

export function employeePayload(form) {
  return {
    firstName: form.firstName.trim(), lastName: form.lastName.trim(), departmentId: form.departmentId,
    jobTitle: form.jobTitle.trim(), annualGrossSalary: normalizeDecimal(form.annualGrossSalary),
    annualSalarySupplements: normalizeDecimal(form.annualSalarySupplements), workloadPercentage: normalizeDecimal(form.workloadPercentage),
    hireDate: form.hireDate, terminationDate: form.terminationDate || null,
  }
}

export function departmentErrors(form) {
  const errors = {}
  if (!form.code.trim() || form.code.trim().length > 20) errors.code = 'Introduce un código de hasta 20 caracteres.'
  if (!form.name.trim() || form.name.trim().length > 120) errors.name = 'Introduce un nombre de hasta 120 caracteres.'
  return errors
}

export function employeeQuery({ search = '', departmentId = '', status = '' } = {}) {
  const query = new URLSearchParams()
  if (search.trim()) query.set('search', search.trim())
  if (departmentId) query.set('departmentId', departmentId)
  if (Object.hasOwn(statusLabels, status)) query.set('status', status)
  return query.size ? `?${query}` : ''
}
