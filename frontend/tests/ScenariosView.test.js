import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import ScenariosView from '../src/views/ScenariosView.vue'
import { auth } from '../src/auth/session.js'
import { ApiError } from '../src/auth/api.js'

const router = vi.hoisted(() => ({ push: vi.fn() }))
vi.mock('vue-router', () => ({ useRouter: () => router }))
vi.mock('../src/auth/session.js', () => ({ auth: { authorizedRequest: vi.fn() } }))

const scenarios = [
  { id: 201, name: 'Refuerzo', budgetId: 101, adjustmentCount: 2 },
  { id: 202, name: 'Reorganización', budgetId: 102, adjustmentCount: 0 },
]
const budgets = [{ id: 101, budgetYear: 2028, description: 'Presupuesto inicial' }]
let wrapper

beforeEach(() => {
  vi.resetAllMocks()
  auth.authorizedRequest.mockImplementation(path => Promise.resolve(path === '/api/scenarios' ? scenarios : budgets))
})

afterEach(() => { wrapper?.unmount() })

test('lists scenarios with their budget label and opens the selected scenario', async () => {
  wrapper = mount(ScenariosView)
  expect(wrapper.text()).toContain('Cargando escenarios')
  await flushPromises()
  const rows = wrapper.findAll('tbody tr')
  expect(rows).toHaveLength(2)
  expect(rows[0].text()).toContain('2028 - Presupuesto inicial')
  expect(rows[1].text()).toContain('Presupuesto no disponible')

  await rows[1].get('button').trigger('click')
  expect(router.push).toHaveBeenLastCalledWith({ name: 'scenario-detail', params: { id: 202 } })
  await wrapper.get('.page-heading button').trigger('click')
  expect(router.push).toHaveBeenLastCalledWith({ name: 'scenario-create' })
})

test('offers creation when there are no scenarios', async () => {
  auth.authorizedRequest.mockResolvedValue([])
  wrapper = mount(ScenariosView)
  await flushPromises()

  expect(wrapper.text()).toContain('Todavía no hay escenarios.')
  expect(wrapper.find('table').exists()).toBe(false)
})

test('can retry a failed scenario listing without retaining the old error', async () => {
  auth.authorizedRequest.mockRejectedValueOnce(new ApiError('NETWORK_ERROR'))
  wrapper = mount(ScenariosView)
  await flushPromises()
  expect(wrapper.get('[role="alert"]').text()).toContain('No se ha podido conectar.')
  expect(wrapper.text()).toContain('No se ha podido cargar el listado.')

  await wrapper.get('.retry-button').trigger('click')
  await flushPromises()

  expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  expect(wrapper.findAll('tbody tr')).toHaveLength(2)
})

test('keeps scenarios consultable when only the budget service fails', async () => {
  auth.authorizedRequest.mockImplementation(path => path === '/api/scenarios'
    ? Promise.resolve(scenarios) : Promise.reject(new ApiError('BUDGET_UNAVAILABLE', 503)))
  wrapper = mount(ScenariosView)
  await flushPromises()

  expect(wrapper.findAll('tbody tr')).toHaveLength(2)
  expect(wrapper.get('[role="alert"]').text()).toContain('No se pueden consultar los presupuestos base del listado.')
  expect(wrapper.findAll('tbody td').filter(cell => cell.text() === 'Presupuesto no disponible')).toHaveLength(2)
})
