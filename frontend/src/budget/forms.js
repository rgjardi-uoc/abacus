import { decimalError, normalizeDecimal } from '../workforce/forms.js'

export const monthNames = ['Enero', 'Febrero', 'Marzo', 'Abril', 'Mayo', 'Junio', 'Julio', 'Agosto', 'Septiembre', 'Octubre', 'Noviembre', 'Diciembre']

export function budgetLabel(budget) {
  const description = budget.description?.trim()
  return description ? `${budget.budgetYear} · ${description}` : `Presupuesto ${budget.budgetYear}`
}

export function budgetErrors(form) {
  const errors = {}
  const year = String(form.budgetYear).trim()
  if (!/^\d{1,9}$/u.test(year) || Number(year) < 1) errors.budgetYear = 'Introduce un ejercicio entero entre 1 y 999999999.'
  if ((form.description?.trim().length ?? 0) > 150) errors.description = 'Introduce una descripción de hasta 150 caracteres.'
  const limit = normalizeDecimal(form.annualCostLimit)
  if (decimalError(limit, '999999999999.99') || /^0+(?:\.0{1,2})?$/u.test(limit)) {
    errors.annualCostLimit = 'Introduce un límite mayor que 0 y de hasta 999.999.999.999,99 €, con un máximo de dos decimales.'
  }
  return errors
}

export function budgetPayload(form) {
  return {
    budgetYear: Number(String(form.budgetYear).trim()), annualCostLimit: normalizeDecimal(form.annualCostLimit),
    description: form.description?.trim() || null,
  }
}

export function contributionErrors(form) {
  return decimalError(form.employerContributionPercentage, '100')
    ? { employerContributionPercentage: 'Introduce una cotización entre el 0 % y el 100 %, con un máximo de dos decimales.' }
    : {}
}

export function formatCreatedAt(value) {
  return new Intl.DateTimeFormat('es-ES', { dateStyle: 'medium', timeStyle: 'short', timeZone: 'Europe/Madrid' }).format(new Date(value))
}
