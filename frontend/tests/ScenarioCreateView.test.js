import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import ScenarioCreateView from '../src/views/ScenarioCreateView.vue'
import { auth } from '../src/auth/session.js'
import { ApiError } from '../src/auth/api.js'

const router = vi.hoisted(() => ({ push: vi.fn(), replace: vi.fn() }))
vi.mock('vue-router', () => ({ useRouter: () => router }))
vi.mock('../src/auth/session.js', () => ({ auth: { authorizedRequest: vi.fn() } }))

const budgets = [
  { id: 101, budgetYear: 2028, description: 'Presupuesto inicial' },
  { id: 102, budgetYear: 2028, description: 'Alternativa' },
]
let wrapper

beforeEach(() => {
  vi.resetAllMocks()
  auth.authorizedRequest.mockResolvedValue(budgets)
})

afterEach(() => {
  wrapper?.unmount()
  document.body.innerHTML = ''
})

test('creates a scenario using the selected budget when two budgets share a year', async () => {
  wrapper = mount(ScenarioCreateView)
  await flushPromises()
  expect(wrapper.findAll('#scenario-budget option').map(option => option.text())).toEqual([
    'Selecciona un presupuesto', '2028 · Presupuesto inicial', '2028 · Alternativa',
  ])
  await wrapper.get('#scenario-name').setValue('  Refuerzo  ')
  await wrapper.get('#scenario-budget').setValue('102')
  await wrapper.get('#scenario-description').setValue('  Segundo semestre  ')
  auth.authorizedRequest.mockResolvedValueOnce({ id: 201 })

  await wrapper.get('form').trigger('submit')
  await flushPromises()

  expect(auth.authorizedRequest).toHaveBeenLastCalledWith('/api/scenarios', {
    method: 'POST', body: { budgetId: '102', name: 'Refuerzo', description: 'Segundo semestre' },
  })
  expect(router.replace).toHaveBeenCalledWith({ name: 'scenario-detail', params: { id: 201 }, query: { created: '1' } })
})

test('keeps an invalid draft on screen and focuses its first error without creating a scenario', async () => {
  wrapper = mount(ScenarioCreateView, { attachTo: document.body })
  await flushPromises()

  await wrapper.get('form').trigger('submit')
  await flushPromises()

  expect(wrapper.get('#scenario-name').attributes('aria-invalid')).toBe('true')
  expect(wrapper.get('#scenario-budget').attributes('aria-invalid')).toBe('true')
  expect(document.activeElement).toBe(wrapper.get('#scenario-name').element)
  expect(auth.authorizedRequest).toHaveBeenCalledTimes(1)
  expect(router.replace).not.toHaveBeenCalled()
})

test('explains why a scenario cannot be created without budgets', async () => {
  auth.authorizedRequest.mockResolvedValueOnce([])
  wrapper = mount(ScenarioCreateView)
  await flushPromises()

  expect(wrapper.text()).toContain('Necesitas un presupuesto para crear escenarios.')
  expect(wrapper.find('form').exists()).toBe(false)
  await wrapper.get('button').trigger('click')
  expect(router.push).toHaveBeenCalledWith('/escenarios')
})

test('can retry a failed budget lookup', async () => {
  auth.authorizedRequest.mockRejectedValueOnce(new ApiError('BUDGET_UNAVAILABLE', 503))
  wrapper = mount(ScenarioCreateView)
  await flushPromises()
  expect(wrapper.get('[role="alert"]').text()).toContain('No se ha podido consultar el servicio de presupuestos.')

  await wrapper.findAll('button').find(button => button.text() === 'Volver a cargar').trigger('click')
  await flushPromises()

  expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  expect(wrapper.find('form').exists()).toBe(true)
})

test('marks a budget rejected by the server and allows the selection to be corrected', async () => {
  wrapper = mount(ScenarioCreateView)
  await flushPromises()
  await wrapper.get('#scenario-name').setValue('Previsión')
  await wrapper.get('#scenario-budget').setValue('101')
  auth.authorizedRequest.mockRejectedValueOnce(new ApiError('BUDGET_NOT_FOUND', 404))

  await wrapper.get('form').trigger('submit')
  await flushPromises()

  expect(wrapper.get('#scenario-budget').attributes('aria-invalid')).toBe('true')
  expect(wrapper.get('form [role="alert"]').text()).toContain('No se ha encontrado el presupuesto.')
  expect(wrapper.get('#scenario-name').element.value).toBe('Previsión')
  expect(router.replace).not.toHaveBeenCalled()
  expect(auth.authorizedRequest).toHaveBeenLastCalledWith('/api/scenarios', {
    method: 'POST', body: { budgetId: '101', name: 'Previsión', description: null },
  })
})

test('returning while budgets load ignores their pending response', async () => {
  let resolveBudgets
  auth.authorizedRequest.mockReturnValueOnce(new Promise(resolve => { resolveBudgets = resolve }))
  wrapper = mount(ScenarioCreateView)

  await wrapper.get('button').trigger('click')
  resolveBudgets(budgets)
  await flushPromises()

  expect(router.push).toHaveBeenCalledWith('/escenarios')
  expect(wrapper.find('form').exists()).toBe(false)
  expect(wrapper.text()).not.toContain('Cargando presupuestos')
})
