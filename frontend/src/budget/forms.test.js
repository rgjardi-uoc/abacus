import assert from 'node:assert/strict'
import test from 'node:test'
import { budgetErrors, budgetPayload, contributionErrors } from './forms.js'
import { ApiError, errorText } from '../auth/api.js'

test('budget limits accept the exact database maximum and a positive cent without rounding', () => {
  assert.deepEqual(budgetErrors({ budgetYear: '999999999', annualCostLimit: '999999999999,99' }), {})
  assert.deepEqual(budgetErrors({ budgetYear: '1', annualCostLimit: '0,01' }), {})
  for (const limit of ['0', '0.00', '-1', '1.001', '1000000000000', '1e3', '1.000,00', '']) {
    assert.ok(budgetErrors({ budgetYear: '2027', annualCostLimit: limit }).annualCostLimit, limit)
  }
})

test('budget creation validates the supported year and sends no identity or contribution claims', () => {
  for (const year of ['0', '-1', '2027.5', '1000000000', '1e3', '']) {
    assert.ok(budgetErrors({ budgetYear: year, annualCostLimit: '1000' }).budgetYear, year)
  }
  assert.deepEqual(budgetPayload({ budgetYear: ' 2027 ', annualCostLimit: ' 1000,01 ', createdByUserId: 99, appliedEmployerContributionPercentage: 50 }), {
    budgetYear: 2027, annualCostLimit: '1000.01',
  })
})

test('contribution accepts zero and one hundred but rejects out-of-range or excess precision', () => {
  for (const percentage of ['0', '100', '99,99']) assert.deepEqual(contributionErrors({ employerContributionPercentage: percentage }), {})
  for (const percentage of ['-0.01', '100.01', '30.001', '1e2', '']) {
    assert.ok(contributionErrors({ employerContributionPercentage: percentage }).employerContributionPercentage, percentage)
  }
})

test('budget failures and field errors stay translated without exposing backend messages', () => {
  const duplicate = new ApiError('BUDGET_YEAR_EXISTS', 409, { budgetYear: 'Internal year validation.' })
  assert.match(errorText(duplicate), /Ya existe un presupuesto/u)
  assert.match(duplicate.fieldErrors.budgetYear, /ejercicio entero/u)
  assert.match(duplicate.message, /^Request failed/u)
  assert.match(errorText(new ApiError('WORKFORCE_UNAVAILABLE', 503)), /servicio de personal/u)
})
