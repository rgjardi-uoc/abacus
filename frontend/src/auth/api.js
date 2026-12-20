const messages = {
  INVALID_CREDENTIALS: 'El correo, el usuario o la contraseña no son correctos.',
  UNAUTHORIZED: 'Tu sesión ya no es válida. Vuelve a iniciar sesión.',
  FORBIDDEN: 'No tienes permiso para realizar esta acción.',
  EMAIL_ALREADY_EXISTS: 'Ya existe una cuenta con ese correo electrónico.',
  VALIDATION_ERROR: 'Revisa los campos indicados antes de continuar.',
  USER_NOT_FOUND: 'No se ha encontrado la cuenta. Actualiza el listado e inténtalo de nuevo.',
  LAST_ACTIVE_ADMIN: 'Debe quedar al menos un administrador activo.',
  EMPLOYEE_NOT_FOUND: 'No se ha encontrado el empleado. Vuelve al listado y comprueba la ficha.',
  DEPARTMENT_NOT_FOUND: 'No se ha encontrado el departamento. Actualiza el listado e inténtalo de nuevo.',
  DEPARTMENT_CODE_EXISTS: 'Ya existe un departamento con ese código.',
  DEPARTMENT_NAME_EXISTS: 'Ya existe un departamento con ese nombre.',
  DEPARTMENT_INACTIVE: 'El departamento seleccionado está inactivo. Elige un departamento activo.',
  DEPARTMENT_HAS_ACTIVE_EMPLOYEES: 'No se puede desactivar el departamento porque tiene empleados activos a fecha de hoy.',
  BUDGET_NOT_FOUND: 'No se ha encontrado el presupuesto. Vuelve al listado y comprueba la selección.',
  NO_EMPLOYEES_FOR_YEAR: 'No hay empleados con actividad durante ese ejercicio. No se ha creado un presupuesto vacío.',
  COST_SETTINGS_NOT_CONFIGURED: 'No se ha configurado la cotización empresarial. Un administrador debe revisar la configuración de costes.',
  COST_TOTAL_TOO_LARGE: 'El coste calculado supera el importe máximo admitido. Revisa los datos de personal.',
  WORKFORCE_UNAVAILABLE: 'No se ha podido consultar el servicio de personal. Inténtalo de nuevo.',
  SCENARIO_NOT_FOUND: 'No se ha encontrado el escenario. Vuelve al listado y comprueba la selección.',
  ADJUSTMENT_NOT_FOUND: 'No se ha encontrado el ajuste. Vuelve a cargar el escenario.',
  SALARY_INCREASE_EXISTS: 'Solo se permite una subida salarial por escenario y ejercicio. Elimina la existente para sustituirla.',
  ADJUSTMENT_CONFLICT: 'El ajuste es incompatible con otros cambios del escenario. Revisa las fechas y los ajustes del empleado.',
  EMPLOYEE_NOT_ACTIVE: 'El empleado no está activo en la fecha indicada según el presupuesto y los ajustes del escenario.',
  EMPLOYEE_NOT_IN_BUDGET: 'El empleado seleccionado no pertenece al presupuesto base.',
  BUDGET_UNAVAILABLE: 'No se ha podido consultar el servicio de presupuestos. Inténtalo de nuevo.',
  NETWORK_ERROR: 'No se ha podido conectar. Comprueba tu conexión e inténtalo de nuevo.',
  REQUEST_TIMEOUT: 'La operación está tardando demasiado. Inténtalo de nuevo.',
  UNKNOWN_ERROR: 'No se ha podido completar la operación. Inténtalo de nuevo más tarde.',
}

const invalidFields = {
  fullName: 'Introduce un nombre y apellidos de hasta 120 caracteres.',
  email: 'Introduce un correo electrónico válido de hasta 180 caracteres.',
  password: 'La contraseña debe tener al menos 8 caracteres y no superar 72 bytes.',
  identifier: 'Introduce tu correo electrónico o nombre de usuario.',
  role: 'Selecciona un rol válido.',
  active: 'Selecciona un estado válido.',
  code: 'Introduce un código de departamento de hasta 20 caracteres.',
  name: 'Introduce un nombre de departamento de hasta 120 caracteres.',
  description: 'Introduce una descripción de hasta 150 caracteres.',
  firstName: 'Introduce un nombre de hasta 80 caracteres.',
  lastName: 'Introduce unos apellidos de hasta 140 caracteres.',
  departmentId: 'Selecciona un departamento válido.',
  jobTitle: 'Introduce un puesto de hasta 100 caracteres.',
  annualGrossSalary: 'Introduce un salario anual no negativo de hasta 9.999.999.999,99 €, con un máximo de dos decimales.',
  annualSalarySupplements: 'Introduce unos complementos no negativos de hasta 9.999.999.999,99 €, con un máximo de dos decimales.',
  workloadPercentage: 'Introduce una jornada entre el 0 % y el 100 %, con un máximo de dos decimales.',
  hireDate: 'Introduce una fecha de incorporación válida.',
  terminationDate: 'Introduce una fecha de baja igual o posterior a la incorporación.',
  budgetYear: 'Introduce un ejercicio entero entre 1 y 999999999.',
  annualCostLimit: 'Introduce un límite mayor que 0 y de hasta 999.999.999.999,99 €, con un máximo de dos decimales.',
  employerContributionPercentage: 'Introduce una cotización entre el 0 % y el 100 %, con un máximo de dos decimales.',
  budgetId: 'Selecciona un presupuesto base válido.',
  scenarioIds: 'Selecciona escenarios del mismo ejercicio que el presupuesto de referencia.',
  adjustmentType: 'Selecciona un tipo de ajuste válido.',
  effectiveDate: 'Introduce una fecha válida dentro del ejercicio del presupuesto.',
  sourceEmployeeId: 'Selecciona un empleado del presupuesto base.',
  salaryIncreasePercentage: 'Introduce un porcentaje mayor que 0 y de hasta 9.999,99 %, con un máximo de dos decimales.',
  newWorkloadPercentage: 'Introduce una jornada entre el 0 % y el 100 %, con un máximo de dos decimales.',
  hireFullName: 'Introduce el nombre y apellidos de la contratación, de hasta 221 caracteres.',
  hireJobTitle: 'Introduce un puesto de hasta 100 caracteres.',
  hireDepartmentId: 'Selecciona un departamento existente.',
  hireAnnualGrossSalary: 'Introduce un salario anual no negativo de hasta 9.999.999.999,99 €, con un máximo de dos decimales.',
  hireAnnualSalarySupplements: 'Introduce unos complementos no negativos de hasta 9.999.999.999,99 €, con un máximo de dos decimales.',
  hireWorkloadPercentage: 'Introduce una jornada entre el 0 % y el 100 %, con un máximo de dos decimales.',
}

export class ApiError extends Error {
  constructor(code = 'UNKNOWN_ERROR', status = 0, fieldErrors = {}) {
    super(`Request failed (${code}).`)
    this.name = 'ApiError'
    this.code = code
    this.status = status
    this.userMessage = messages[code] ?? messages.UNKNOWN_ERROR
    this.fieldErrors = {}
    const fields = Object.keys(fieldErrors ?? {})
    for (const field of fields) {
      if (invalidFields[field]) this.fieldErrors[field] = invalidFields[field]
    }
  }
}

export const errorText = (error) => error?.userMessage ?? messages.UNKNOWN_ERROR

export async function request(path, { method = 'GET', body, token, fetcher = globalThis.fetch } = {}) {
  const controller = new AbortController()
  const timeout = setTimeout(() => controller.abort(), 12000)
  try {
    const response = await fetcher(path, {
      method,
      headers: {
        Accept: 'application/json',
        ...(body !== undefined ? { 'Content-Type': 'application/json' } : {}),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: body !== undefined ? JSON.stringify(body) : undefined,
      signal: controller.signal,
      cache: 'no-store',
    })
    const data = response.status === 204 ? null : await response.json().catch(() => null)
    if (!response.ok) {
      const code = data?.code ?? ({ 401: 'UNAUTHORIZED', 403: 'FORBIDDEN' }[response.status])
      throw new ApiError(code, response.status, data?.fieldErrors)
    }
    if (response.status !== 204 && data === null) throw new ApiError('UNKNOWN_ERROR', response.status)
    return data
  } catch (error) {
    if (error instanceof ApiError) throw error
    throw new ApiError(error.name === 'AbortError' ? 'REQUEST_TIMEOUT' : 'NETWORK_ERROR')
  } finally {
    clearTimeout(timeout)
  }
}
