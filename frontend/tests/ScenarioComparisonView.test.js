import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import ScenarioComparisonView from '../src/views/ScenarioComparisonView.vue'
import { auth } from '../src/auth/session.js'
import { ApiError } from '../src/auth/api.js'

vi.mock('../src/auth/session.js', () => ({ auth: { authorizedRequest: vi.fn() } }))

const budgets = [
  {
    id: 101, budgetYear: 2028, description: 'Presupuesto inicial', totalAnnualCost: '41600', annualCostLimit: '50000',
    margin: '8400', appliedEmployerContributionPercentage: '30'
  },
  {
    id: 102, budgetYear: 2028, description: 'Revisión', totalAnnualCost: '43200', annualCostLimit: '47000',
    margin: '3800', appliedEmployerContributionPercentage: '35'
  },
  {
    id: 103, budgetYear: 2029, description: null, totalAnnualCost: '45000', annualCostLimit: '55000',
    margin: '10000', appliedEmployerContributionPercentage: '35'
  },
]
const scenarios = [
  { id: 201, name: 'Subida salarial', budgetId: 101, adjustmentCount: 1 },
  { id: 202, name: 'Refuerzo', budgetId: 102, adjustmentCount: 2 },
  { id: 203, name: 'Plan 2029', budgetId: 103, adjustmentCount: 0 },
]
const refuerzo = { id: 202, name: 'Refuerzo', budgetId: 102, budget: budgets[1], totalAnnualCost: '45000', difference: '3400', margin: '2000', error: null }
const comparison = { reference: budgets[0], alternatives: [refuerzo] }
let wrapper

function deferred() {
  let resolve
  const promise = new Promise(complete => { resolve = complete })
  return { promise, resolve }
}

async function selectReference(id = '101') {
  await flushPromises()
  await wrapper.get('#comparison-budget').setValue(id)
}

beforeEach(() => {
  vi.resetAllMocks()
  auth.authorizedRequest.mockImplementation(path => Promise.resolve(path === '/api/budgets' ? budgets : scenarios))
})

afterEach(() => { wrapper?.unmount() })

test('offers all scenarios of the same year, including those from another budget', async () => {
  wrapper = mount(ScenarioComparisonView)
  await selectReference()

  expect(wrapper.findAll('.comparison-option')).toHaveLength(2)
  expect(wrapper.get('fieldset').text()).toContain('Subida salarial')
  expect(wrapper.get('fieldset').text()).toContain('Refuerzo')
  expect(wrapper.get('fieldset').text()).toContain('2028 - Revisión')
  expect(wrapper.get('fieldset').text()).not.toContain('Plan 2029')
  expect(wrapper.findAll('#comparison-budget option').map(option => option.text())).toEqual([
    'Selecciona un presupuesto', '2028 - Presupuesto inicial', '2028 - Revisión', 'Presupuesto 2029',
  ])
})

test('shows only the reference until at least one scenario is selected', async () => {
  wrapper = mount(ScenarioComparisonView)
  await selectReference()

  expect(wrapper.get('.comparison-reference').text()).toContain('41.600,00')
  expect(wrapper.get('.comparison-reference').text()).toContain('8400,00')
  expect(wrapper.get('button[type="submit"]').element.disabled).toBe(true)
  expect(wrapper.text()).toContain('se muestra únicamente la referencia')
  await wrapper.get('form').trigger('submit')
  expect(auth.authorizedRequest).toHaveBeenCalledTimes(2)
  expect(wrapper.find('.comparison-results').exists()).toBe(false)
})

test('compares against the chosen reference while retaining each scenario own limit and contribution', async () => {
  wrapper = mount(ScenarioComparisonView)
  await selectReference()
  await wrapper.get('#comparison-scenario-202').setValue(true)
  auth.authorizedRequest.mockResolvedValueOnce(comparison)

  await wrapper.get('form').trigger('submit')
  await flushPromises()

  expect(auth.authorizedRequest).toHaveBeenLastCalledWith('/api/scenarios/compare', {
    method: 'POST', body: { budgetId: '101', scenarioIds: ['202'] },
  })
  const card = wrapper.get('.comparison-card')
  expect(card.text()).toContain('Presupuesto de origen: 2028 - Revisión')
  expect(card.text()).toContain('45.000,00')
  expect(card.text()).toContain('+3400,00')
  expect(card.text()).toContain('47.000,00')
  expect(card.text()).toContain('2000,00')
  expect(card.text()).toContain('35 %')
})

test('keeps successful alternatives visible when another calculation fails', async () => {
  wrapper = mount(ScenarioComparisonView)
  await selectReference()
  await wrapper.get('#comparison-scenario-201').setValue(true)
  await wrapper.get('#comparison-scenario-202').setValue(true)
  auth.authorizedRequest.mockResolvedValueOnce({
    reference: budgets[0], alternatives: [
      {
        id: 201, name: 'Subida salarial', budgetId: 101, budget: null,
        error: { code: 'ADJUSTMENT_CONFLICT', message: 'Sensitive internal adjustment details' }
      },
      { ...refuerzo, margin: '-2000' },
    ]
  })

  await wrapper.get('form').trigger('submit')
  await flushPromises()

  const cards = wrapper.findAll('.comparison-card')
  expect(cards).toHaveLength(2)
  expect(cards[0].get('[role="alert"]').text()).toContain('incompatible')
  expect(cards[0].text()).toContain('Presupuesto inicial')
  expect(cards[1].text()).toContain('45.000,00')
  expect(cards[1].get('.negative-amount').text()).toContain('-2000,00')
  expect(wrapper.text()).not.toContain('Sensitive internal')
})

test('explains that budgets must be created before comparing', async () => {
  auth.authorizedRequest.mockResolvedValue([])
  wrapper = mount(ScenarioComparisonView)
  await flushPromises()

  expect(wrapper.text()).toContain('Necesitas un presupuesto para comparar alternativas.')
  expect(wrapper.find('form').exists()).toBe(false)
  expect(wrapper.find('a').exists()).toBe(false)
})

test('shows the reference even when its year has no scenarios', async () => {
  auth.authorizedRequest.mockImplementation(path => Promise.resolve(path === '/api/budgets' ? budgets : []))
  wrapper = mount(ScenarioComparisonView)
  await selectReference()

  expect(wrapper.text()).toContain('No hay escenarios para este ejercicio.')
  expect(wrapper.find('.comparison-reference').exists()).toBe(true)
  expect(wrapper.find('button[type="submit"]').exists()).toBe(false)
})

test('can retry failed list loading without keeping the old error', async () => {
  auth.authorizedRequest.mockRejectedValueOnce(new ApiError('BUDGET_UNAVAILABLE', 503))
  wrapper = mount(ScenarioComparisonView)
  await flushPromises()
  expect(wrapper.get('[role="alert"]').text()).toContain('servicio de presupuestos')

  await wrapper.get('.comparison-retry').trigger('click')
  await selectReference()

  expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  expect(wrapper.findAll('.comparison-option')).toHaveLength(2)
})

test('keeps the reference available when only scenario loading fails', async () => {
  auth.authorizedRequest.mockImplementation(path => path === '/api/budgets'
    ? Promise.resolve(budgets) : Promise.reject(new ApiError('NETWORK_ERROR')))
  wrapper = mount(ScenarioComparisonView)
  await selectReference()

  expect(wrapper.get('[role="alert"]').text()).toContain('No se pueden seleccionar escenarios.')
  expect(wrapper.find('.comparison-reference').exists()).toBe(true)
  expect(wrapper.find('fieldset').exists()).toBe(false)
})

test('can retry a rejected comparison while preserving the selection', async () => {
  wrapper = mount(ScenarioComparisonView)
  await selectReference()
  await wrapper.get('#comparison-scenario-202').setValue(true)
  auth.authorizedRequest.mockRejectedValueOnce(new ApiError('BUDGET_UNAVAILABLE', 503))
  await wrapper.get('form').trigger('submit')
  await flushPromises()
  expect(wrapper.get('[role="alert"]').text()).toContain('servicio de presupuestos')
  expect(wrapper.get('#comparison-scenario-202').element.checked).toBe(true)

  auth.authorizedRequest.mockResolvedValueOnce(comparison)
  await wrapper.get('form').trigger('submit')
  await flushPromises()
  expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  expect(wrapper.find('.comparison-card').exists()).toBe(true)
})

test('changing the reference clears selections and ignores the previous comparison response', async () => {
  wrapper = mount(ScenarioComparisonView)
  await selectReference()
  await wrapper.get('#comparison-scenario-202').setValue(true)
  const pending = deferred()
  auth.authorizedRequest.mockReturnValueOnce(pending.promise)
  await wrapper.get('form').trigger('submit')
  expect(wrapper.text()).toContain('Calculando las alternativas')

  await wrapper.get('#comparison-budget').setValue('103')
  pending.resolve(comparison)
  await flushPromises()

  expect(wrapper.get('.comparison-reference').text()).toContain('Presupuesto 2029')
  expect(wrapper.get('#comparison-scenario-203').element.checked).toBe(false)
  expect(wrapper.find('.comparison-results').exists()).toBe(false)
  expect(wrapper.text()).not.toContain('Calculando las alternativas')
})

test('clearing the selected scenarios leaves only the reference and ignores a pending result', async () => {
  wrapper = mount(ScenarioComparisonView)
  await selectReference()
  await wrapper.get('#comparison-scenario-202').setValue(true)
  const pending = deferred()
  auth.authorizedRequest.mockReturnValueOnce(pending.promise)
  await wrapper.get('form').trigger('submit')

  await wrapper.get('#comparison-scenario-202').setValue(false)
  pending.resolve(comparison)
  await flushPromises()

  expect(wrapper.find('.comparison-results').exists()).toBe(false)
  expect(wrapper.find('.comparison-reference').exists()).toBe(true)
  expect(wrapper.get('button[type="submit"]').element.disabled).toBe(true)
  expect(wrapper.text()).toContain('se muestra únicamente la referencia')
})

test('does not restore a previous comparison after leaving and opening the screen again', async () => {
  wrapper = mount(ScenarioComparisonView)
  await selectReference()
  await wrapper.get('#comparison-scenario-202').setValue(true)
  const pending = deferred()
  auth.authorizedRequest.mockReturnValueOnce(pending.promise)
  await wrapper.get('form').trigger('submit')
  wrapper.unmount()

  wrapper = mount(ScenarioComparisonView)
  await flushPromises()
  pending.resolve(comparison)
  await flushPromises()

  expect(wrapper.get('#comparison-budget').element.value).toBe('')
  expect(wrapper.find('.comparison-results').exists()).toBe(false)
  expect(wrapper.find('.comparison-reference').exists()).toBe(false)
  expect(wrapper.find('[role="alert"]').exists()).toBe(false)
})
