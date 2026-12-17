import assert from 'node:assert/strict'
import test from 'node:test'
import { budgetErrors, budgetLabel, budgetPayload, contributionErrors, formatCreatedAt } from './forms.js'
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
    budgetYear: 2027, annualCostLimit: '1000.01', description: null,
  })
  const form = { budgetYear: '2028', annualCostLimit: '500000', description: '  Revisión de cotización  ' }
  assert.deepEqual(budgetErrors(form), {})
  assert.equal(budgetPayload(form).description, 'Revisión de cotización')
  assert.equal(budgetPayload({ ...form, description: '   ' }).description, null)
  assert.deepEqual(budgetErrors({ ...form, description: 'a'.repeat(150) }), {})
  assert.ok(budgetErrors({ ...form, description: 'a'.repeat(151) }).description)
  assert.equal(budgetLabel({ budgetYear: 2028, id: 101, description: null }), 'Presupuesto 2028')
  assert.equal(budgetLabel({ budgetYear: 2028, id: 102, description: budgetPayload(form).description }), '2028 · Revisión de cotización')
  assert.notEqual(budgetLabel({ budgetYear: 2028, id: 101, description: 'Inicial' }), budgetLabel({ budgetYear: 2028, id: 102, description: 'Revisión' }))
})

test('contribution accepts zero and one hundred but rejects out-of-range or excess precision', () => {
  for (const percentage of ['0', '100', '99,99']) assert.deepEqual(contributionErrors({ employerContributionPercentage: percentage }), {})
  for (const percentage of ['-0.01', '100.01', '30.001', '1e2', '']) {
    assert.ok(contributionErrors({ employerContributionPercentage: percentage }).employerContributionPercentage, percentage)
  }
})

test('budget failures and field errors stay translated without exposing backend messages', () => {
  const invalid = new ApiError('VALIDATION_ERROR', 400, { budgetYear: 'Internal year validation.', description: 'Internal description validation.' })
  assert.match(errorText(invalid), /Revisa los campos/u)
  assert.match(invalid.fieldErrors.budgetYear, /ejercicio entero/u)
  assert.match(invalid.fieldErrors.description, /descripción de hasta 150/u)
  assert.match(invalid.message, /^Request failed/u)
  assert.match(errorText(new ApiError('WORKFORCE_UNAVAILABLE', 503)), /servicio de personal/u)
})

test('budgets without a description use their year without exposing their identifier', () => {
  for (const description of [undefined, null, '', ' \t ']) {
    assert.equal(budgetLabel({ id: 922, budgetYear: 2028, description }), 'Presupuesto 2028')
  }
  assert.equal(budgetLabel({ id: 923, budgetYear: 2028, description: '  Presupuesto inicial  ' }), '2028 · Presupuesto inicial')
})

test('budget creation timestamps use Madrid time in winter and summer', () => {
  assert.match(formatCreatedAt('2028-01-31T23:30:00Z'), /1 feb 2028.*0:30/u)
  assert.match(formatCreatedAt('2028-07-01T23:00:00Z'), /2 jul 2028.*1:00/u)
})
