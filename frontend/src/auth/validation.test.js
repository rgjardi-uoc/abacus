import assert from 'node:assert/strict'
import test from 'node:test'
import { profileErrors } from './validation.js'

test('profile validation accepts trimmed names and emails at their maximum lengths', () => {
  const form = { fullName: `  ${'Á'.repeat(120)}  `, email: ` ${'a'.repeat(169)}@example.es ` }
  assert.deepEqual(profileErrors(form), {})
  assert.ok(form.fullName.startsWith('  '))
  assert.ok(form.email.endsWith(' '))
})

test('profile validation reports missing and oversized fields separately', () => {
  const empty = profileErrors({ fullName: ' \t ', email: '\n ' })
  assert.ok(empty.fullName)
  assert.ok(empty.email)
  assert.deepEqual(Object.keys(profileErrors({ fullName: 'a'.repeat(121), email: 'ana@example.es' })), ['fullName'])
  assert.deepEqual(Object.keys(profileErrors({ fullName: 'Ana Ruiz', email: `${'a'.repeat(170)}@example.es` })), ['email'])
})

test('profile validation rejects incomplete addresses and embedded whitespace', () => {
  for (const email of ['ana', 'ana@example', '@example.es', 'ana@', 'ana@@example.es', 'ana ruiz@example.es', 'ana@exam ple.es']) {
    assert.ok(profileErrors({ fullName: 'Ana Ruiz', email }).email, email)
  }
  assert.deepEqual(profileErrors({ fullName: 'Ana Ruiz', email: 'ana.ruiz+rrhh@example.es' }), {})
})
