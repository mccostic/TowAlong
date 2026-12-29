import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing'
import { deleteDoc, doc, getDoc, setDoc, updateDoc } from 'firebase/firestore'
import { readFileSync } from 'node:fs'
import { after, before, beforeEach, test } from 'node:test'

let env
before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-towalong',
    firestore: { rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8') },
  })
})
beforeEach(() => env.clearFirestore())
after(() => env.cleanup())

const as = (uid) => env.authenticatedContext(uid).firestore()
const customer = { name: 'Cara', phone: '506 555 0123', role: 'CUSTOMER' }
const owner = { name: 'Bo', phone: '506 555 0124', role: 'TOWING_COMPANY' }
const company = { businessName: 'Bo Towing', truckType: 'FLATBED', maxWeightKg: 3500, status: 'PENDING' }
const seed = (path, data) => env.withSecurityRulesDisabled((c) => setDoc(doc(c.firestore(), path), data))

test('people create and read only their own account', async () => {
  await assertSucceeds(setDoc(doc(as('a'), 'users/a'), customer))
  await assertSucceeds(getDoc(doc(as('a'), 'users/a')))
  await assertFails(getDoc(doc(as('b'), 'users/a')))
  await assertFails(setDoc(doc(as('b'), 'users/c'), customer))
  await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), 'users/a')))
})

test('an account needs a known role and no extra fields', async () => {
  await assertFails(setDoc(doc(as('a'), 'users/a'), { ...customer, role: 'ADMIN' }))
  await assertFails(setDoc(doc(as('a'), 'users/a'), { ...customer, verified: true }))
  await assertFails(setDoc(doc(as('a'), 'users/a'), { name: 'Cara', phone: '1' }))
})

test('contact details can change but the role cannot', async () => {
  await seed('users/a', customer)
  await assertSucceeds(updateDoc(doc(as('a'), 'users/a'), { name: 'Cara B', phone: '506 555 0999' }))
  await assertFails(updateDoc(doc(as('a'), 'users/a'), { role: 'TOWING_COMPANY' }))
})

test('only a towing company account can register a company, and only as pending', async () => {
  await seed('users/a', customer)
  await seed('users/b', owner)
  await assertFails(setDoc(doc(as('a'), 'companies/a'), company))
  await assertFails(setDoc(doc(as('b'), 'companies/b'), { ...company, status: 'APPROVED' }))
  await assertSucceeds(setDoc(doc(as('b'), 'companies/b'), company))
  await assertFails(getDoc(doc(as('a'), 'companies/b')))
})

test('a company cannot approve itself', async () => {
  await seed('companies/b', company)
  await assertFails(updateDoc(doc(as('b'), 'companies/b'), { status: 'APPROVED' }))
  await assertFails(setDoc(doc(as('b'), 'companies/b'), { ...company, status: 'APPROVED' }))
  await assertFails(updateDoc(doc(as('b'), 'companies/b'), { availableName: 'Moncton' }))
})

test('an approved company can say where it is taking jobs, and nothing else', async () => {
  await seed('companies/b', { ...company, status: 'APPROVED' })
  await assertSucceeds(updateDoc(doc(as('b'), 'companies/b'), {
    availableName: 'Moncton', availableLat: 46.08, availableLng: -64.77, availableRadiusKm: 50,
  }))
  await assertFails(updateDoc(doc(as('b'), 'companies/b'), { maxWeightKg: 9000 }))
})

test('people register and remove only their own phones', async () => {
  const phone = 'users/a/devices/token-1'
  await assertSucceeds(setDoc(doc(as('a'), phone), { platform: 'IOS' }))
  await assertFails(setDoc(doc(as('b'), 'users/a/devices/token-2'), { platform: 'IOS' }))
  await assertFails(setDoc(doc(as('a'), phone), { platform: 'IOS', admin: true }))
  await assertFails(deleteDoc(doc(as('b'), phone)))
  await assertSucceeds(deleteDoc(doc(as('a'), phone)))
})
