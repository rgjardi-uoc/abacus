import { decimalError, normalizeDecimal } from '../workforce/forms.js'

export const adjustmentLabels = {
  SALARY_INCREASE: 'Subida salarial general', HIRE: 'Contratación',
  TERMINATION: 'Baja', WORKLOAD_CHANGE: 'Cambio de jornada',
}

export const emptyAdjustment = (year, hasSalaryIncrease = false) => ({
  adjustmentType: hasSalaryIncrease ? 'WORKLOAD_CHANGE' : 'SALARY_INCREASE',
  effectiveDate: `${String(year).padStart(4, '0')}-01-01`, sourceEmployeeId: '',
  salaryIncreasePercentage: '', newWorkloadPercentage: '', hireFullName: '', hireJobTitle: '',
  hireDepartmentId: '', hireAnnualGrossSalary: '', hireAnnualSalarySupplements: '0', hireWorkloadPercentage: '100',
})

export function scenarioErrors(form, creating = false) {
  const errors = {}
  if (!form.name.trim() || form.name.trim().length > 150) errors.name = 'Introduce un nombre de hasta 150 caracteres.'
  if (creating && !form.budgetId) errors.budgetId = 'Selecciona un presupuesto base.'
  return errors
}

export function scenarioPayload(form, creating = false) {
  return {
    ...(creating ? { budgetId: form.budgetId } : {}), name: form.name.trim(), description: form.description.trim() || null,
  }
}

function dateParts(value) {
  const match = /^(\+?\d{4,9})-(\d{2})-(\d{2})$/u.exec(value)
  if (!match) return null
  const [, yearText, monthText, dayText] = match
  const year = Number(yearText), month = Number(monthText), day = Number(dayText)
  if (year < 1 || year > 999999999 || month < 1 || month > 12) return null
  const leap = year % 4 === 0 && (year % 100 !== 0 || year % 400 === 0)
  const days = [31, leap ? 29 : 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31]
  return day >= 1 && day <= days[month - 1] ? { year, month, day } : null
}

export function adjustmentErrors(form, budgetYear) {
  const errors = {}
  const type = form.adjustmentType
  if (!Object.hasOwn(adjustmentLabels, type)) errors.adjustmentType = 'Selecciona un tipo de ajuste.'
  const date = dateParts(form.effectiveDate)
  if (!date || date.year !== budgetYear) errors.effectiveDate = `Introduce una fecha válida del ejercicio ${budgetYear}.`
  if (type === 'SALARY_INCREASE') {
    const percentage = normalizeDecimal(form.salaryIncreasePercentage)
    if (decimalError(percentage, '9999.99') || /^0+(?:\.0{1,2})?$/u.test(percentage)) {
      errors.salaryIncreasePercentage = 'Introduce un porcentaje mayor que 0 y de hasta 9.999,99 %, con un máximo de dos decimales.'
    }
  }
  if (type === 'TERMINATION' || type === 'WORKLOAD_CHANGE') {
    if (!form.sourceEmployeeId) errors.sourceEmployeeId = 'Selecciona un empleado del presupuesto base.'
  }
  if (type === 'WORKLOAD_CHANGE' && decimalError(form.newWorkloadPercentage, '100')) {
    errors.newWorkloadPercentage = 'Introduce una jornada entre el 0 % y el 100 %, con un máximo de dos decimales.'
  }
  if (type === 'HIRE') {
    for (const [field, label, maximum] of [['hireFullName', 'nombre y apellidos', 221], ['hireJobTitle', 'puesto', 100]]) {
      if (!form[field].trim() || form[field].trim().length > maximum) errors[field] = `Introduce ${label} (máximo ${maximum} caracteres).`
    }
    if (!form.hireDepartmentId) errors.hireDepartmentId = 'Selecciona un departamento.'
    for (const field of ['hireAnnualGrossSalary', 'hireAnnualSalarySupplements']) {
      const error = decimalError(form[field])
      if (error) errors[field] = error
    }
    if (decimalError(form.hireWorkloadPercentage, '100')) {
      errors.hireWorkloadPercentage = 'Introduce una jornada entre el 0 % y el 100 %, con un máximo de dos decimales.'
    }
  }
  return errors
}

export function adjustmentPayload(form) {
  const date = dateParts(form.effectiveDate)
  const effectiveDate = date && date.year > 9999 ? `+${form.effectiveDate.replace(/^\+/u, '')}` : form.effectiveDate
  const body = { adjustmentType: form.adjustmentType, effectiveDate }
  switch (form.adjustmentType) {
    case 'SALARY_INCREASE':
      body.salaryIncreasePercentage = normalizeDecimal(form.salaryIncreasePercentage)
      break
    case 'TERMINATION':
      body.sourceEmployeeId = form.sourceEmployeeId
      break
    case 'WORKLOAD_CHANGE':
      body.sourceEmployeeId = form.sourceEmployeeId
      body.newWorkloadPercentage = normalizeDecimal(form.newWorkloadPercentage)
      break
    case 'HIRE':
      Object.assign(body, {
        hireFullName: form.hireFullName.trim(), hireJobTitle: form.hireJobTitle.trim(), hireDepartmentId: form.hireDepartmentId,
        hireAnnualGrossSalary: normalizeDecimal(form.hireAnnualGrossSalary),
        hireAnnualSalarySupplements: normalizeDecimal(form.hireAnnualSalarySupplements),
        hireWorkloadPercentage: normalizeDecimal(form.hireWorkloadPercentage),
      })
      break
  }
  return body
}

export function formatEffectiveDate(value) {
  const date = dateParts(value)
  return date ? `${String(date.day).padStart(2, '0')}/${String(date.month).padStart(2, '0')}/${String(date.year).padStart(4, '0')}` : value
}
