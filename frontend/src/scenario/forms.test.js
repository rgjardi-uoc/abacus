import assert from 'node:assert/strict'
import test from 'node:test'
import { ApiError, errorText } from '../auth/api.js'
import { adjustmentErrors, adjustmentPayload, emptyAdjustment, formatEffectiveDate, scenarioErrors, scenarioPayload } from './forms.js'

test('scenario metadata requires a name and a base budget only when creating', () => {
  const form = { name: '  Contratación prevista  ', description: '  Nueva incorporación  ', budgetId: '23', createdByUserId: 99 }
  assert.deepEqual(scenarioErrors(form, true), {})
  assert.deepEqual(scenarioPayload(form, true), { name: 'Contratación prevista', description: 'Nueva incorporación', budgetId: '23' })
  assert.deepEqual(scenarioPayload({ ...form, description: '' }), { name: 'Contratación prevista', description: null })
  assert.ok(scenarioErrors({ ...form, name: ' '.repeat(3) }).name)
  assert.ok(scenarioErrors({ ...form, name: 'a'.repeat(151) }).name)
  assert.ok(scenarioErrors({ ...form, budgetId: '' }, true).budgetId)
  assert.deepEqual(scenarioErrors({ ...form, budgetId: '' }), {})
})

test('adjustment dates must exist in the base year, including leap years and extended years', () => {
  const form = { ...emptyAdjustment(2028), salaryIncreasePercentage: '3' }
  assert.deepEqual(adjustmentErrors({ ...form, effectiveDate: '2028-02-29' }, 2028), {})
  for (const effectiveDate of ['2027-12-31', '2029-01-01', '2028-02-30', '2028-00-01', '', '2028-2-1']) {
    assert.ok(adjustmentErrors({ ...form, effectiveDate }, 2028).effectiveDate, effectiveDate)
  }
  assert.ok(adjustmentErrors({ ...form, effectiveDate: '2100-02-29' }, 2100).effectiveDate)
  const extended = { ...form, effectiveDate: '10000-02-29' }
  assert.deepEqual(adjustmentErrors(extended, 10000), {})
  assert.equal(adjustmentPayload(extended).effectiveDate, '+10000-02-29')
  assert.equal(formatEffectiveDate('+10000-02-29'), '29/02/10000')
})

test('salary increase is positive and payload excludes stale fields from another adjustment type', () => {
  const form = { ...emptyAdjustment(2027), salaryIncreasePercentage: '3,25', sourceEmployeeId: '12', hireFullName: 'Borrador anterior' }
  assert.deepEqual(adjustmentErrors(form, 2027), {})
  assert.deepEqual(adjustmentPayload(form), { adjustmentType: 'SALARY_INCREASE', effectiveDate: '2027-01-01', salaryIncreasePercentage: '3.25' })
  for (const percentage of ['0', '0.00', '-1', '3.001', '10000', '1e2', '']) {
    assert.ok(adjustmentErrors({ ...form, salaryIncreasePercentage: percentage }, 2027).salaryIncreasePercentage, percentage)
  }
})

test('individual adjustments require a snapshot employee and preserve zero workload', () => {
  const form = { ...emptyAdjustment(2027), adjustmentType: 'WORKLOAD_CHANGE', sourceEmployeeId: '18', newWorkloadPercentage: '0' }
  assert.deepEqual(adjustmentErrors(form, 2027), {})
  assert.deepEqual(adjustmentPayload(form), { adjustmentType: 'WORKLOAD_CHANGE', effectiveDate: '2027-01-01', sourceEmployeeId: '18', newWorkloadPercentage: '0' })
  assert.ok(adjustmentErrors({ ...form, sourceEmployeeId: '' }, 2027).sourceEmployeeId)
  assert.ok(adjustmentErrors({ ...form, newWorkloadPercentage: '100.01' }, 2027).newWorkloadPercentage)
  assert.deepEqual(adjustmentPayload({ ...form, adjustmentType: 'TERMINATION' }), { adjustmentType: 'TERMINATION', effectiveDate: '2027-01-01', sourceEmployeeId: '18' })
})

test('virtual hires keep exact decimal strings and require their own employment fields', () => {
  const form = { ...emptyAdjustment(2027), adjustmentType: 'HIRE', hireFullName: '  Ana Ruiz  ', hireJobTitle: '  Técnica  ',
    hireDepartmentId: '9', hireAnnualGrossSalary: '9999999999,99', hireAnnualSalarySupplements: '0,01', hireWorkloadPercentage: '50,25' }
  assert.deepEqual(adjustmentErrors(form, 2027), {})
  assert.deepEqual(adjustmentPayload(form), { adjustmentType: 'HIRE', effectiveDate: '2027-01-01', hireFullName: 'Ana Ruiz', hireJobTitle: 'Técnica',
    hireDepartmentId: '9', hireAnnualGrossSalary: '9999999999.99', hireAnnualSalarySupplements: '0.01', hireWorkloadPercentage: '50.25' })
  const invalid = adjustmentErrors({ ...form, hireFullName: '', hireJobTitle: '', hireDepartmentId: '', hireAnnualGrossSalary: '1.001', hireWorkloadPercentage: '-1' }, 2027)
  for (const field of ['hireFullName', 'hireJobTitle', 'hireDepartmentId', 'hireAnnualGrossSalary', 'hireWorkloadPercentage']) assert.ok(invalid[field], field)
})

test('scenario conflicts and field errors are shown in Spanish without backend details', () => {
  assert.match(errorText(new ApiError('SALARY_INCREASE_EXISTS', 409)), /una subida salarial/u)
  assert.match(errorText(new ApiError('ADJUSTMENT_CONFLICT', 409)), /incompatible/u)
  assert.match(errorText(new ApiError('BUDGET_UNAVAILABLE', 503)), /presupuestos/u)
  const error = new ApiError('VALIDATION_ERROR', 400, { salaryIncreasePercentage: 'Internal validation', effectiveDate: 'Internal date' })
  assert.match(error.fieldErrors.salaryIncreasePercentage, /porcentaje/u)
  assert.match(error.fieldErrors.effectiveDate, /fecha/u)
  assert.doesNotMatch(JSON.stringify(error.fieldErrors), /Internal/u)
})

test('a new adjustment offers a workload change once a salary increase already exists', () => {
  const adjustment = emptyAdjustment(2028, true)
  assert.equal(adjustment.adjustmentType, 'WORKLOAD_CHANGE')
  assert.equal(adjustment.effectiveDate, '2028-01-01')
  assert.equal(adjustment.sourceEmployeeId, '')
  assert.equal(adjustment.salaryIncreasePercentage, '')
  assert.equal(adjustment.hireAnnualSalarySupplements, '0')
  assert.equal(adjustment.hireWorkloadPercentage, '100')
})

test('unsupported adjustment types and invalid calendar boundaries are rejected', () => {
  const form = { ...emptyAdjustment(2028), salaryIncreasePercentage: '3' }
  for (const adjustmentType of ['', 'UNKNOWN', 'toString']) {
    assert.ok(adjustmentErrors({ ...form, adjustmentType }, 2028).adjustmentType, adjustmentType)
  }
  for (const effectiveDate of ['0000-01-01', '2028-13-01', '2028-01-00', '2028-04-31', '1000000000-01-01']) {
    assert.ok(adjustmentErrors({ ...form, effectiveDate }, 2028).effectiveDate, effectiveDate)
  }
  const extended = { ...form, effectiveDate: '+999999999-12-31' }
  assert.deepEqual(adjustmentErrors(extended, 999999999), {})
  assert.equal(adjustmentPayload(extended).effectiveDate, '+999999999-12-31')
  assert.equal(formatEffectiveDate('not-a-date'), 'not-a-date')
})

test('virtual hires validate text and supplement limits independently', () => {
  const form = { ...emptyAdjustment(2028), adjustmentType: 'HIRE', hireFullName: 'a'.repeat(221),
    hireJobTitle: 'b'.repeat(100), hireDepartmentId: '4', hireAnnualGrossSalary: '0', hireAnnualSalarySupplements: '9999999999,99' }
  assert.deepEqual(adjustmentErrors(form, 2028), {})
  const errors = adjustmentErrors({ ...form, hireFullName: 'a'.repeat(222), hireJobTitle: 'b'.repeat(101), hireAnnualSalarySupplements: '10000000000' }, 2028)
  assert.deepEqual(Object.keys(errors).sort(), ['hireAnnualSalarySupplements', 'hireFullName', 'hireJobTitle'])
})
