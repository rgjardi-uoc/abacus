import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { ApiError } from '../src/auth/api.js'
import ScenarioView from '../src/views/ScenarioView.vue'

const { authorizedRequest, push, route } = vi.hoisted(() => ({
  authorizedRequest: vi.fn(), push: vi.fn(), route: { params: { id: '101' }, query: {} },
}))

vi.mock('../src/auth/session.js', () => ({ auth: { authorizedRequest } }))
vi.mock('vue-router', () => ({ useRoute: () => route, useRouter: () => ({ push }) }))

const salaryIncrease = { id: 1, adjustmentType: 'SALARY_INCREASE', effectiveDate: '2028-07-01', salaryIncreasePercentage: '3' }
const workloadChange = { id: 2, adjustmentType: 'WORKLOAD_CHANGE', effectiveDate: '2028-08-01', sourceEmployeeId: 11, newWorkloadPercentage: '50' }
const departments = [{ id: 7, name: 'Tecnología', active: true }, { id: 9, name: 'Archivo', active: false }]

function scenario(adjustments = []) {
  return {
    id: 101, name: 'Plan 2028', description: null, adjustments,
    baseBudget: {
      id: 51, budgetYear: 2028, description: 'Presupuesto inicial', totalAnnualCost: '30000',
      appliedEmployerContributionPercentage: '30',
      lines: [{ sourceEmployeeId: 11, employeeFullName: 'Ana Ruiz', departmentId: 7, departmentName: 'Tecnología' }],
    },
  }
}

function calculation() {
  return {
    budgetYear: 2028, totalAnnualCost: '33000', difference: '3000', annualCostLimit: '42000', margin: '9000',
    monthlyCosts: Array(12).fill('2750'),
    departments: [{ departmentId: 7, departmentName: 'Tecnología', monthlyCosts: Array(12).fill('2750'), totalAnnualCost: '33000' }],
  }
}

function deferred() {
  let resolve, reject
  const promise = new Promise((complete, fail) => { resolve = complete; reject = fail })
  return { promise, resolve, reject }
}

describe('detalle del escenario', () => {
  let wrapper

  function render() {
    wrapper = mount(ScenarioView, { attachTo: document.body })
  }

  function button(label) {
    const result = wrapper.findAll('button').find((item) => item.text() === label)
    expect(result, `Botón ${label}`).toBeDefined()
    return result
  }

  beforeEach(() => {
    authorizedRequest.mockReset()
    push.mockReset()
    route.params.id = '101'
    route.query = {}
  })

  afterEach(() => {
    wrapper?.unmount()
    document.body.innerHTML = ''
  })

  it('muestra la fotografía presupuestaria y los cuatro tipos de ajuste guardados', async () => {
    route.query.created = '1'
    authorizedRequest.mockResolvedValueOnce(scenario([
      salaryIncrease, workloadChange,
      {
        id: 3, adjustmentType: 'HIRE', effectiveDate: '2028-09-01', hireFullName: 'Luis Pérez', hireJobTitle: 'Analista',
        hireDepartmentName: 'Tecnología', hireAnnualGrossSalary: '32000', hireAnnualSalarySupplements: '2000', hireWorkloadPercentage: '100'
      },
      { id: 4, adjustmentType: 'TERMINATION', effectiveDate: '2028-12-31', sourceEmployeeId: 99 },
    ]))
    render()
    await flushPromises()

    expect(authorizedRequest).toHaveBeenCalledWith('/api/scenarios/101')
    expect(wrapper.get('.page-description').text()).toContain('2028 - Presupuesto inicial')
    expect(wrapper.get('#scenario-name').element.value).toBe('Plan 2028')
    expect(wrapper.text()).toContain('El escenario se ha creado correctamente.')
    const table = wrapper.get('[aria-label="Ajustes del escenario"]')
    expect(table.attributes('tabindex')).toBeUndefined()
    expect(table.findAll('tbody tr')).toHaveLength(4)
    expect(table.text()).toContain('Ana Ruiz')
    expect(table.text()).toContain('Luis Pérez')
    expect(table.text()).toContain('Empleado del presupuesto')
    expect(wrapper.get('#adjustment-type').element.value).toBe('WORKLOAD_CHANGE')
    expect(wrapper.get('option[value="SALARY_INCREASE"]').element.disabled).toBe(true)
    expect(button('Guardar datos').attributes('type')).toBe('submit')
    expect(button('Añadir ajuste').attributes('type')).toBe('submit')
  })

  it('permite reintentar la consulta cuando falla la carga del escenario', async () => {
    authorizedRequest.mockRejectedValueOnce(new ApiError('SCENARIO_NOT_FOUND', 404)).mockResolvedValueOnce(scenario())
    render()
    expect(wrapper.text()).toContain('Cargando escenario…')
    await flushPromises()
    expect(wrapper.get('[role="alert"]').text()).toContain('No se ha encontrado el escenario')
    expect(wrapper.find('form').exists()).toBe(false)

    await button('Volver a cargar').trigger('click')
    await flushPromises()
    expect(wrapper.get('#scenario-name').element.value).toBe('Plan 2028')
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
    expect(wrapper.text()).toContain('El escenario todavía no tiene ajustes.')
    expect(authorizedRequest).toHaveBeenCalledTimes(2)
  })

  it('valida los metadatos y permite corregir un rechazo antes de guardar', async () => {
    const original = scenario()
    authorizedRequest.mockResolvedValueOnce(original)
    render()
    await flushPromises()
    await wrapper.get('#scenario-name').setValue(' ')
    await wrapper.findAll('form')[0].trigger('submit')
    await flushPromises()
    expect(wrapper.get('#scenario-name').attributes('aria-invalid')).toBe('true')
    expect(document.activeElement.id).toBe('scenario-name')
    expect(authorizedRequest).toHaveBeenCalledTimes(1)

    await wrapper.get('#scenario-name').setValue('  Plan revisado  ')
    await wrapper.get('#scenario-description').setValue('  Nueva descripción  ')
    authorizedRequest.mockRejectedValueOnce(new ApiError('VALIDATION_ERROR', 400, { name: 'Internal name validation' }))
    await wrapper.findAll('form')[0].trigger('submit')
    await flushPromises()
    expect(wrapper.get('#scenario-name-error').text()).toBe('Introduce un nombre de hasta 150 caracteres.')
    expect(wrapper.text()).not.toContain('Internal name validation')

    authorizedRequest.mockResolvedValueOnce({ ...original, name: 'Plan revisado', description: 'Nueva descripción' })
    await wrapper.findAll('form')[0].trigger('submit')
    await flushPromises()
    expect(authorizedRequest).toHaveBeenLastCalledWith('/api/scenarios/101', {
      method: 'PUT', body: { name: 'Plan revisado', description: 'Nueva descripción' },
    })
    expect(wrapper.get('#scenario-name').element.value).toBe('Plan revisado')
    expect(wrapper.get('#scenario-description').element.value).toBe('Nueva descripción')
    expect(wrapper.text()).toContain('Los datos del escenario se han guardado.')
    expect(wrapper.find('#scenario-name-error').exists()).toBe(false)
  })

  it('carga departamentos al elegir contratación, permite reintentar y conserva los inactivos', async () => {
    const pending = deferred()
    authorizedRequest.mockResolvedValueOnce(scenario()).mockReturnValueOnce(pending.promise)
    render()
    await flushPromises()
    await wrapper.get('#adjustment-type').setValue('HIRE')
    expect(authorizedRequest).toHaveBeenLastCalledWith('/api/workforce/departments')
    expect(wrapper.get('#hire-department').element.disabled).toBe(true)
    expect(button('Añadir ajuste').element.disabled).toBe(true)
    pending.reject(new ApiError('WORKFORCE_UNAVAILABLE', 503))
    await flushPromises()
    expect(wrapper.text()).toContain('No se ha podido consultar el servicio de personal.')

    authorizedRequest.mockResolvedValueOnce(departments)
    await button('Volver a cargar departamentos').trigger('click')
    await flushPromises()
    expect(wrapper.get('#hire-department').findAll('option').map((item) => item.text())).toEqual([
      'Selecciona un departamento', 'Tecnología', 'Archivo (inactivo)',
    ])
    expect(button('Añadir ajuste').element.disabled).toBe(false)
    await wrapper.get('#adjustment-type').setValue('SALARY_INCREASE')
    await wrapper.get('#adjustment-type').setValue('HIRE')
    await flushPromises()
    expect(authorizedRequest).toHaveBeenCalledTimes(3)
  })

  it('valida un ajuste individual y limpia el cálculo al incorporarlo', async () => {
    const original = scenario([salaryIncrease])
    authorizedRequest.mockResolvedValueOnce(original)
    render()
    await flushPromises()
    await wrapper.findAll('form')[1].trigger('submit')
    await flushPromises()
    expect(wrapper.get('#adjustment-employee-error').text()).toContain('Selecciona un empleado')
    expect(wrapper.get('#adjustment-workload-error').text()).toContain('Introduce una jornada')
    expect(authorizedRequest).toHaveBeenCalledTimes(1)

    authorizedRequest.mockResolvedValueOnce(calculation())
    await button('Calcular escenario').trigger('click')
    await flushPromises()
    expect(wrapper.find('.metric-grid').exists()).toBe(true)
    await wrapper.get('#adjustment-employee').setValue('11')
    await wrapper.get('#adjustment-workload').setValue('50,25')
    await wrapper.get('#adjustment-date').setValue('2028-08-01')
    authorizedRequest.mockResolvedValueOnce(scenario([salaryIncrease, { ...workloadChange, newWorkloadPercentage: '50.25' }]))
    await wrapper.findAll('form')[1].trigger('submit')
    await flushPromises()

    expect(authorizedRequest).toHaveBeenLastCalledWith('/api/scenarios/101/adjustments', {
      method: 'POST', body: { adjustmentType: 'WORKLOAD_CHANGE', effectiveDate: '2028-08-01', sourceEmployeeId: '11', newWorkloadPercentage: '50.25' },
    })
    expect(wrapper.findAll('.scenario-adjustments tbody tr')).toHaveLength(2)
    expect(wrapper.text()).toContain('El ajuste se ha añadido al escenario.')
    expect(wrapper.find('.metric-grid').exists()).toBe(false)
    expect(wrapper.get('#adjustment-employee').element.value).toBe('')
    expect(wrapper.get('#adjustment-workload').element.value).toBe('')
    expect(wrapper.find('#adjustment-employee-error').exists()).toBe(false)
  })

  it('asocia los rechazos del empleado y del departamento con su campo del formulario', async () => {
    authorizedRequest.mockResolvedValueOnce(scenario([salaryIncrease]))
    render()
    await flushPromises()
    await wrapper.get('#adjustment-type').setValue('TERMINATION')
    await wrapper.get('#adjustment-employee').setValue('11')
    authorizedRequest.mockRejectedValueOnce(new ApiError('EMPLOYEE_NOT_ACTIVE', 409))
    await wrapper.findAll('form')[1].trigger('submit')
    await flushPromises()
    expect(wrapper.get('#adjustment-employee-error').text()).toContain('no está activo')
    expect(wrapper.findAll('.scenario-adjustments tbody tr')).toHaveLength(1)

    authorizedRequest.mockResolvedValueOnce(departments)
    await wrapper.get('#adjustment-type').setValue('HIRE')
    await flushPromises()
    await wrapper.get('#hire-name').setValue('Luis Pérez')
    await wrapper.get('#hire-job').setValue('Analista')
    await wrapper.get('#hire-department').setValue('9')
    await wrapper.get('#hire-salary').setValue('32000')
    authorizedRequest.mockRejectedValueOnce(new ApiError('DEPARTMENT_NOT_FOUND', 404))
    await wrapper.findAll('form')[1].trigger('submit')
    await flushPromises()
    expect(wrapper.get('#hire-department-error').text()).toContain('No se ha encontrado el departamento')
    expect(authorizedRequest).toHaveBeenLastCalledWith('/api/scenarios/101/adjustments', {
      method: 'POST', body: {
        adjustmentType: 'HIRE', effectiveDate: '2028-01-01', hireFullName: 'Luis Pérez', hireJobTitle: 'Analista',
        hireDepartmentId: '9', hireAnnualGrossSalary: '32000', hireAnnualSalarySupplements: '0', hireWorkloadPercentage: '100',
      },
    })
  })

  it('conserva un ajuste si falla su eliminación y descarta el cálculo cuando se elimina', async () => {
    authorizedRequest.mockResolvedValueOnce(scenario([salaryIncrease, workloadChange])).mockResolvedValueOnce(calculation())
    render()
    await flushPromises()
    await button('Calcular escenario').trigger('click')
    await flushPromises()
    authorizedRequest.mockRejectedValueOnce(new ApiError('ADJUSTMENT_NOT_FOUND', 404))
    await wrapper.get('.scenario-adjustments tbody button').trigger('click')
    await flushPromises()
    expect(wrapper.findAll('.scenario-adjustments tbody tr')).toHaveLength(2)
    expect(wrapper.text()).toContain('No se ha encontrado el ajuste.')
    expect(wrapper.find('.metric-grid').exists()).toBe(true)

    authorizedRequest.mockResolvedValueOnce(null)
    await wrapper.get('.scenario-adjustments tbody button').trigger('click')
    await flushPromises()
    expect(authorizedRequest).toHaveBeenLastCalledWith('/api/scenarios/101/adjustments/1', { method: 'DELETE' })
    expect(wrapper.findAll('.scenario-adjustments tbody tr')).toHaveLength(1)
    expect(wrapper.find('.metric-grid').exists()).toBe(false)
    expect(wrapper.text()).toContain('El ajuste se ha eliminado del escenario.')
    expect(wrapper.text()).not.toContain('No se ha encontrado el ajuste.')
  })

  it('permite reintentar el cálculo y muestra el desglose y un margen negativo', async () => {
    authorizedRequest.mockResolvedValueOnce(scenario()).mockRejectedValueOnce(new ApiError('BUDGET_UNAVAILABLE', 503))
    render()
    await flushPromises()
    await button('Calcular escenario').trigger('click')
    await flushPromises()
    expect(wrapper.text()).toContain('No se ha podido consultar el servicio de presupuestos.')
    expect(wrapper.find('.metric-grid').exists()).toBe(false)

    authorizedRequest.mockResolvedValueOnce({ ...calculation(), annualCostLimit: '32000', margin: '-1000' })
    await button('Calcular escenario').trigger('click')
    await flushPromises()
    expect(authorizedRequest).toHaveBeenLastCalledWith('/api/scenarios/101/calculate', { method: 'POST' })
    expect(wrapper.get('.metric-grid').text()).toContain('+3000,00')
    expect(wrapper.get('.negative-amount').text()).toContain('-1000,00')
    expect(wrapper.get('.costs-table thead').findAll('th')).toHaveLength(14)
    expect(wrapper.get('.costs-table tbody').text()).toContain('Tecnología')
    expect(wrapper.text()).not.toContain('No se ha podido consultar el servicio de presupuestos.')
  })

  it('al volver limpia los borradores y desestima los departamentos y el cálculo pendientes', async () => {
    const pendingDepartments = deferred()
    const pendingCalculation = deferred()
    authorizedRequest.mockResolvedValueOnce(scenario()).mockReturnValueOnce(pendingDepartments.promise).mockReturnValueOnce(pendingCalculation.promise)
    render()
    await flushPromises()
    await wrapper.get('#scenario-name').setValue('Borrador sin guardar')
    await wrapper.get('#adjustment-type').setValue('HIRE')
    await button('Calcular escenario').trigger('click')
    await button('Volver').trigger('click')
    expect(push).toHaveBeenCalledWith('/escenarios')
    expect(wrapper.find('form').exists()).toBe(false)

    pendingDepartments.resolve(departments)
    pendingCalculation.resolve(calculation())
    await flushPromises()
    expect(wrapper.find('form').exists()).toBe(false)
    expect(wrapper.find('.metric-grid').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('Borrador sin guardar')
    expect(wrapper.text()).not.toContain('Archivo')
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  })

  it('desestima la carga del escenario si llega después de pulsar Volver', async () => {
    const pending = deferred()
    authorizedRequest.mockReturnValueOnce(pending.promise)
    render()
    await button('Volver').trigger('click')
    pending.resolve(scenario())
    await flushPromises()
    expect(push).toHaveBeenCalledWith('/escenarios')
    expect(wrapper.find('form').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('Plan 2028')
    expect(wrapper.text()).not.toContain('Cargando escenario…')
  })
})
