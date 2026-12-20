import assert from 'node:assert/strict'
import test from 'node:test'
import { ApiError, errorText } from '../auth/api.js'
import { decimalError, departmentErrors, employeeErrors, employeePayload, employeeQuery, formatMoney, formatPercentage, validDate } from './forms.js'

const validEmployee = () => ({
  firstName: 'Ana', lastName: 'Ruiz', departmentId: 7, jobTitle: 'Analista',
  annualGrossSalary: '30000,10', annualSalarySupplements: '2000.00', workloadPercentage: '50',
  hireDate: '2027-01-15', terminationDate: '',
})

test('money validation preserves cents at the database boundary and never rounds extra precision', () => {
  assert.equal(decimalError('9999999999.99'), '')
  assert.equal(decimalError('9999999999,99'), '')
  assert.equal(decimalError('0000009999999999.99'), '')
  for (const invalid of ['10000000000', '9999999999.999', '0.001', '-0.01', '1e3', '30.000,00', '', 'NaN']) {
    assert.notEqual(decimalError(invalid), '', invalid)
  }
  assert.equal(decimalError('0'), '')
  assert.equal(decimalError('0,01'), '')
  assert.equal(decimalError('100.00', '100'), '')
  assert.notEqual(decimalError('100.01', '100'), '')
})

test('the employee payload keeps decimal strings and excludes identity and computed fields', () => {
  const form = { ...validEmployee(), firstName: '  Ana  ', lastName: ' Ruiz ', jobTitle: ' Analista ', id: 99, status: 'ACTIVE', departmentName: 'Tecnología' }
  const body = employeePayload(form)
  assert.equal(body.firstName, 'Ana')
  assert.equal(body.annualGrossSalary, '30000.10')
  assert.equal(body.annualSalarySupplements, '2000.00')
  assert.equal(body.terminationDate, null)
  assert.equal(typeof body.annualGrossSalary, 'string')
  assert.equal(Object.hasOwn(body, 'id'), false)
  assert.equal(Object.hasOwn(body, 'status'), false)
  assert.equal(Object.hasOwn(body, 'departmentName'), false)
})

test('dates respect real calendar boundaries and allow termination on the hire day', () => {
  assert.equal(validDate('2028-02-29'), true)
  for (const invalid of ['2027-02-29', '2027-04-31', '2027-13-01', '2027-1-01', '']) assert.equal(validDate(invalid), false)
  const form = validEmployee()
  assert.deepEqual(employeeErrors(form), {})
  assert.equal(employeeErrors({ ...form, terminationDate: form.hireDate }).terminationDate, undefined)
  assert.notEqual(employeeErrors({ ...form, terminationDate: '2027-01-14' }).terminationDate, undefined)
  assert.notEqual(employeeErrors({ ...form, hireDate: '' }).hireDate, undefined)
  assert.equal(employeeErrors({ ...form, hireDate: '2090-01-01' }).hireDate, undefined)
})

test('labor form validation catches required departments, text limits and workload precision', () => {
  const errors = employeeErrors({ ...validEmployee(), departmentId: '', lastName: 'a'.repeat(141), jobTitle: ' ', workloadPercentage: '50.001' })
  assert.ok(errors.departmentId)
  assert.ok(errors.lastName)
  assert.ok(errors.jobTitle)
  assert.ok(errors.workloadPercentage)
  assert.equal(employeeErrors({ ...validEmployee(), workloadPercentage: '0' }).workloadPercentage, undefined)
  assert.ok(departmentErrors({ code: ' ', name: 'Operaciones' }).code)
  assert.ok(departmentErrors({ code: 'OPS', name: 'a'.repeat(121) }).name)
})

test('search filters encode user text without adding or overriding other query parameters', () => {
  assert.equal(employeeQuery(), '')
  const query = employeeQuery({ search: '  Ana & José?status=TERMINATED  ', departmentId: '9223372036854775807', status: 'ACTIVE' })
  const params = new URLSearchParams(query)
  assert.equal(params.get('search'), 'Ana & José?status=TERMINATED')
  assert.equal(params.get('departmentId'), '9223372036854775807')
  assert.equal(params.get('status'), 'ACTIVE')
  assert.equal(params.size, 3)
  assert.equal(employeeQuery({ search: ' ', status: 'UNKNOWN' }), '')
})

test('money and percentages are presented with Spanish separators', () => {
  assert.equal(formatMoney('30000.10').replace(/\s/gu, ' '), '30.000,10 €')
  assert.equal(formatPercentage('50.25').replace(/\s/gu, ' '), '50,25 %')
})

test('workforce error codes are translated while exceptions and backend details stay in English', () => {
  const expected = {
    EMPLOYEE_NOT_FOUND: /No se ha encontrado el empleado/,
    DEPARTMENT_NOT_FOUND: /No se ha encontrado el departamento/,
    DEPARTMENT_CODE_EXISTS: /ese código/,
    DEPARTMENT_NAME_EXISTS: /ese nombre/,
    DEPARTMENT_INACTIVE: /está inactivo/,
    DEPARTMENT_HAS_ACTIVE_EMPLOYEES: /activos a fecha de hoy/,
  }
  for (const [code, message] of Object.entries(expected)) {
    const error = new ApiError(code, 409)
    assert.match(error.message, /^Request failed/)
    assert.match(errorText(error), message)
  }
  const validation = new ApiError('VALIDATION_ERROR', 400, { annualGrossSalary: 'Too many decimal places', hireDate: 'Invalid date' })
  assert.match(validation.fieldErrors.annualGrossSalary, /dos decimales/)
  assert.match(validation.fieldErrors.hireDate, /incorporación válida/)
})
