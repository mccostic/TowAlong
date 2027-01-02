import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing'
import { collection, deleteDoc, deleteField, doc, getDoc, getDocs, query, setDoc, updateDoc, where, writeBatch } from 'firebase/firestore'
import { ref, uploadBytes, getBytes } from 'firebase/storage'
import { readFileSync } from 'node:fs'
import { can, ROLES } from '../../admin/src/access.js'
import { after, before, beforeEach, test } from 'node:test'

let env
before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-towalong',
    firestore: { rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8') },
    storage: { rules: readFileSync(new URL('../storage.rules', import.meta.url), 'utf8') },
  })
})
beforeEach(async () => {
  await env.clearFirestore()
  await env.clearStorage()
})
after(() => env.cleanup())

const as = (uid) => env.authenticatedContext(uid).firestore()
const customer = { name: 'Cara', phone: '506 555 0123', role: 'CUSTOMER' }
const owner = { name: 'Bo', phone: '506 555 0124', role: 'TOWING_COMPANY' }
const papers = (uid) => Object.fromEntries(
  ['DRIVER_LICENCE', 'VEHICLE_REGISTRATION', 'INSURANCE'].map((kind) => [kind, `companies/${uid}/${kind}`]))
const company = { businessName: 'Bo Towing', truckType: 'FLATBED', maxWeightKg: 3500, status: 'PENDING', documents: papers('b') }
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
  await assertFails(updateDoc(doc(as('b'), 'companies/b'), { businessName: 'Other' }))
})

test('people register and remove only their own phones', async () => {
  const phone = 'users/a/devices/token-1'
  await assertSucceeds(setDoc(doc(as('a'), phone), { platform: 'IOS' }))
  await assertFails(setDoc(doc(as('b'), 'users/a/devices/token-2'), { platform: 'IOS' }))
  await assertSucceeds(setDoc(doc(as('a'), 'users/a/devices/token-3'), { platform: 'IOS', language: 'fr' }))
  await assertFails(setDoc(doc(as('a'), 'users/a/devices/token-4'), { platform: 'IOS', language: 'xx' }))
  await assertFails(setDoc(doc(as('a'), phone), { platform: 'IOS', admin: true }))
  await assertFails(deleteDoc(doc(as('b'), phone)))
  await assertSucceeds(deleteDoc(doc(as('a'), phone)))
})

const approved = { ...company, status: 'APPROVED' }
const trip = {
  providerName: 'Bo Towing', originName: 'Moncton', originLat: 46.08, originLng: -64.77,
  destinationName: 'Fredericton', destinationLat: 45.96, destinationLng: -66.64,
  route: [46.08, -64.77, 45.96, -66.64], departure: 1, truckType: 'FLATBED', maxWeightKg: 3500, maxDetourKm: 20,
}
const job = {
  customerId: 'a', providerId: '', offeredTo: '', tripId: '', status: 'OPEN', createdAt: Date.now(), scheduledFor: 0, note: '',
  pickupCity: 'Moncton', dropoffCity: 'Fredericton',
  pickupName: '1 Main St, Moncton', pickupLat: 46.08, pickupLng: -64.77,
  dropoffName: '2 Queen St, Fredericton', dropoffLat: 45.96, dropoffLng: -66.64,
  make: 'Honda', model: 'Civic', problem: 'Flat battery', vehicleClass: 'CAR', weightKg: 1500, rolls: true, rating: 0,
  condition: 'ROLLS', year: 2020, lengthCm: 463, widthCm: 188, heightCm: 142, photos: [], deliveryPhoto: '',
}
const contact = { name: 'Cara', phone: '506 555 0123' }
const companies = async () => {
  await seed('companies/b', approved)
  await seed('companies/c', approved)
}

test('only an approved company can list a truck, under its own name', async () => {
  await seed('companies/b', company)
  await assertFails(setDoc(doc(as('b'), 'trips/b'), trip))
  await companies()
  await assertSucceeds(setDoc(doc(as('b'), 'trips/b'), trip))
  await assertFails(setDoc(doc(as('b'), 'trips/b'), { ...trip, departure: Date.now() + 3_600_000 }))
  await assertFails(setDoc(doc(as('b'), 'trips/c'), trip))
  await assertFails(setDoc(doc(as('b'), 'trips/b'), { ...trip, providerName: 'Someone Else' }))
  await assertSucceeds(getDocs(collection(as('a'), 'trips')))
  await assertFails(deleteDoc(doc(as('c'), 'trips/b')))
  await assertSucceeds(deleteDoc(doc(as('b'), 'trips/b')))
})

test('a customer creates a job and their contact together', async () => {
  const db = as('a')
  const batch = writeBatch(db)
  batch.set(doc(db, 'jobs/j'), job)
  batch.set(doc(db, 'jobs/j/contacts/customer'), contact)
  await assertSucceeds(batch.commit())
  await assertFails(setDoc(doc(db, 'jobs/k'), { ...job, customerId: 'z' }))
  await assertFails(setDoc(doc(db, 'jobs/k'), { ...job, status: 'ACCEPTED', providerId: 'b' }))
})

// A truck's quote, and the customer taking it.
const quoted = (uid, priceCad = 150) => ({ providerId: uid, company: company.businessName, priceCad, note: '', createdAt: Date.now() })
const send = (uid, priceCad) => setDoc(doc(as(uid), `jobs/j/quotes/${uid}`), quoted(uid, priceCad))
const choose = (uid, priceCad = 150) =>
  updateDoc(doc(as('a'), 'jobs/j'), { status: 'ACCEPTED', providerId: uid, offeredTo: '', priceCad })

test('a truck sends its own quote, seen by it and the customer only', async () => {
  await companies()
  await seed('jobs/j', job)
  await assertSucceeds(send('b'))
  await assertFails(setDoc(doc(as('b'), 'jobs/j/quotes/b'), { ...quoted('b'), company: 'Someone Else' }))
  await assertFails(send('b', 0))
  await assertFails(setDoc(doc(as('z'), 'jobs/j/quotes/b'), quoted('b')))
  await assertSucceeds(getDoc(doc(as('b'), 'jobs/j/quotes/b')))
  await assertSucceeds(getDocs(collection(as('a'), 'jobs/j/quotes')))
  await assertFails(getDocs(collection(as('z'), 'jobs/j/quotes')))
})

test('a company that is switched off or on a job cannot quote or be chosen', async () => {
  await seed('jobs/j', job)
  await seed('jobs/j/quotes/b', quoted('b'))
  for (const not of [{ takingWork: false }, { onJob: true }, { status: 'SUSPENDED' }]) {
    await seed('companies/b', { ...approved, ...not })
    await assertFails(send('b'))
    await assertFails(choose('b'))
  }
  await seed('companies/b', approved)
  await assertSucceeds(choose('b'))
})

test('a truck on a job is chosen only for what it has room for', async () => {
  await seed('jobs/j', { ...job, weightKg: 1500, moreVehicles: [{ weightKg: 500 }] })
  await seed('companies/b', { ...approved, onJob: true, spareKg: 1999 })
  await assertFails(send('b'))
  await seed('companies/b', { ...approved, onJob: true, spareKg: 2000 })
  await assertSucceeds(send('b'))
  await assertSucceeds(choose('b'))
})

test('only a truck writes the order of its own stops', async () => {
  const order = ['j:pickup', 'j:dropoff']
  await assertSucceeds(setDoc(doc(as('b'), 'routes/b'), { order }))
  await assertFails(setDoc(doc(as('a'), 'routes/b'), { order }))
  await assertFails(setDoc(doc(as('b'), 'routes/b'), { order, other: 1 }))
  await assertFails(getDoc(doc(as('a'), 'routes/b')))
})

test('only the customer gives the job, at the price quoted', async () => {
  await seed('companies/b', approved)
  await seed('jobs/j', job)
  await seed('jobs/j/quotes/b', quoted('b'))
  await assertFails(choose('b', 100))
  await assertFails(updateDoc(doc(as('b'), 'jobs/j'), { status: 'ACCEPTED', providerId: 'b', offeredTo: '', priceCad: 150 }))
  await assertSucceeds(choose('b'))
})

test('open jobs are for approved companies, and only one can accept', async () => {
  await companies()
  await seed('jobs/j', job)
  await seed('jobs/j/contacts/customer', contact)
  const open = (uid) => query(collection(as(uid), 'jobs'), where('status', '==', 'OPEN'), where('offeredTo', '==', ''))
  await assertSucceeds(getDocs(open('b')))
  await assertFails(getDocs(open('z')))
  await assertFails(getDoc(doc(as('b'), 'jobs/j/contacts/customer')))

  await assertSucceeds(send('b'))
  await assertSucceeds(send('c', 200))
  await assertSucceeds(choose('b'))
  await assertFails(choose('c', 200))
  // The function that writes it once the job is given.
  await seed('jobs/j/contacts/provider', contact)
  // Taking the job isn't enough for the number: the customer can still cancel.
  await assertFails(getDoc(doc(as('b'), 'jobs/j/contacts/customer')))
  await assertSucceeds(getDoc(doc(as('a'), 'jobs/j/contacts/provider')))
  await assertFails(getDoc(doc(as('c'), 'jobs/j/contacts/customer')))
})

test('each side can only take its own next step', async () => {
  await companies()
  await seed('jobs/j', { ...job, status: 'ACCEPTED', providerId: 'b' })
  await assertFails(updateDoc(doc(as('b'), 'jobs/j'), { status: 'DELIVERED' }))
  await assertFails(updateDoc(doc(as('a'), 'jobs/j'), { status: 'EN_ROUTE' }))
  await assertFails(updateDoc(doc(as('a'), 'jobs/j'), { rating: 5 }))
  for (const status of ['EN_ROUTE', 'AT_PICKUP', 'LOADED']) await assertSucceeds(updateDoc(doc(as('b'), 'jobs/j'), { status }))
  await assertFails(updateDoc(doc(as('a'), 'jobs/j'), { status: 'CANCELLED' }))
  // Once loaded, the truck sets off and arrives before it can deliver, in that order.
  await assertFails(updateDoc(doc(as('b'), 'jobs/j'), { status: 'ARRIVED' }))
  await assertFails(updateDoc(doc(as('b'), 'jobs/j'), { status: 'DELIVERED', deliveryPhoto: 'proof/j/b' }))
  for (const status of ['IN_TRANSIT', 'ARRIVED']) {
    await assertFails(updateDoc(doc(as('a'), 'jobs/j'), { status }))
    await assertSucceeds(updateDoc(doc(as('b'), 'jobs/j'), { status }))
    await assertFails(updateDoc(doc(as('a'), 'jobs/j'), { status: 'CANCELLED' }))
  }
  // Delivering takes the driver's own picture.
  await assertFails(updateDoc(doc(as('b'), 'jobs/j'), { status: 'DELIVERED' }))
  await assertFails(updateDoc(doc(as('b'), 'jobs/j'), { status: 'DELIVERED', deliveryPhoto: 'proof/j/c' }))
  await assertSucceeds(updateDoc(doc(as('b'), 'jobs/j'), { status: 'DELIVERED', deliveryPhoto: 'proof/j/b' }))
  await assertSucceeds(updateDoc(doc(as('a'), 'jobs/j'), { rating: 4 }))
  await assertFails(updateDoc(doc(as('a'), 'jobs/j'), { rating: 1 }))
})

test('a booked job is for that truck until it declines', async () => {
  await companies()
  await seed('jobs/j', { ...job, offeredTo: 'b', tripId: 'b' })
  await assertSucceeds(getDocs(query(collection(as('b'), 'jobs'), where('offeredTo', '==', 'b'))))
  await assertFails(getDoc(doc(as('c'), 'jobs/j')))
  await assertFails(send('c'))
  await assertSucceeds(send('b'))
  // Turning it down hands it back to the customer, not on to everyone.
  await assertFails(updateDoc(doc(as('b'), 'jobs/j'), { offeredTo: '', tripId: '' }))
  await assertFails(updateDoc(doc(as('b'), 'jobs/j'), { status: 'DECLINED', offeredTo: '', tripId: '' }))
  await assertSucceeds(updateDoc(doc(as('b'), 'jobs/j'), { status: 'DECLINED', offeredTo: '', tripId: '', declinedBy: 'b' }))
  await assertFails(getDoc(doc(as('c'), 'jobs/j')))
  await assertFails(updateDoc(doc(as('c'), 'jobs/j'), { status: 'OPEN' }))
  await assertSucceeds(updateDoc(doc(as('a'), 'jobs/j'), { status: 'OPEN', offeredTo: '', tripId: '' }))
  await assertSucceeds(getDoc(doc(as('c'), 'jobs/j')))
  // Everyone may take it now, except the one who turned it down.
  await assertFails(send('b'))
  await assertFails(choose('b'))
  await assertSucceeds(send('c'))
  await assertSucceeds(choose('c'))
})

test('a customer can stop waiting on the truck booked, but only while there is time', async () => {
  await companies()
  const release = () => updateDoc(doc(as('a'), 'jobs/j'), { status: 'OPEN', offeredTo: '', tripId: '' })
  await seed('jobs/j', { ...job, offeredTo: 'b', tripId: 'b' })
  await assertSucceeds(release())
  await seed('jobs/j', { ...job, status: 'DECLINED' })
  await assertSucceeds(updateDoc(doc(as('a'), 'jobs/j'), { status: 'CANCELLED' }))
  await seed('jobs/j', { ...job, status: 'DECLINED', createdAt: Date.now() - 2 * 86400000 })
  await assertFails(release())
})

test('an application needs every document, and can be sent again until approved', async () => {
  await seed('users/b', owner)
  const { INSURANCE, ...missing } = company.documents
  await assertFails(setDoc(doc(as('b'), 'companies/b'), { ...company, documents: missing }))
  await assertFails(setDoc(doc(as('b'), 'companies/b'), { ...company, documents: papers('z') }))
  await assertSucceeds(setDoc(doc(as('b'), 'companies/b'), company))
  await seed('companies/b', { ...company, status: 'REJECTED' })
  await assertFails(setDoc(doc(as('b'), 'companies/b'), { ...company, businessName: 'New Name' }))
  await assertSucceeds(setDoc(doc(as('b'), 'companies/b'), company))
  await seed('companies/b', { ...company, status: 'APPROVED' })
  await assertFails(setDoc(doc(as('b'), 'companies/b'), company))
})

test('only the company can hand in its documents, and not after approval', async () => {
  const file = (uid, path = 'companies/b/INSURANCE') => ref(env.authenticatedContext(uid).storage(), path)
  const bytes = new Uint8Array([1, 2, 3])
  const jpeg = { contentType: 'image/jpeg' }
  await assertSucceeds(uploadBytes(file('b'), bytes, jpeg))
  await assertSucceeds(getBytes(file('b')))
  await assertFails(getBytes(file('z')))
  await assertFails(uploadBytes(file('z'), bytes, jpeg))
  await assertFails(uploadBytes(file('b', 'companies/b/OTHER'), bytes, jpeg))
  await assertFails(uploadBytes(file('b'), bytes, { contentType: 'text/html' }))
  const limit = 5 * 1024 * 1024
  await assertSucceeds(uploadBytes(file('b'), new Uint8Array(limit), jpeg))
  await assertFails(uploadBytes(file('b'), new Uint8Array(limit + 1), jpeg))
  await seed('companies/b', { ...company, status: 'APPROVED' })
  await assertFails(uploadBytes(file('b'), bytes, jpeg))
})

const picture = new Uint8Array([1, 2, 3])
const jpeg = { contentType: 'image/jpeg' }
const file = (uid, path) => ref(env.authenticatedContext(uid).storage(), path)

test('a request lists only the customer\'s own pictures, and a known condition', async () => {
  const create = (changes) => setDoc(doc(as('a'), 'jobs/j'), { ...job, ...changes })
  await assertFails(create({ photos: ['jobs/z/j/0'] }))
  await assertFails(create({ photos: [0, 1, 2, 3, 4].map((i) => `jobs/a/j/${i}`) }))
  await assertFails(create({ condition: 'FINE' }))
  await assertFails(create({ deliveryPhoto: 'proof/j/a' }))
  await assertSucceeds(create({ photos: ['jobs/a/j/0', 'jobs/a/j/1'] }))
})

test('pictures of a vehicle are for its owner and the trucks that could take it', async () => {
  await companies()
  await assertSucceeds(uploadBytes(file('a', 'jobs/a/j/0'), picture, jpeg))
  await assertFails(uploadBytes(file('z', 'jobs/a/j/1'), picture, jpeg))
  await assertFails(uploadBytes(file('a', 'jobs/a/j/4'), picture, jpeg))
  await assertFails(uploadBytes(file('a', 'jobs/a/j/1'), picture, { contentType: 'application/pdf' }))

  await seed('jobs/j', { ...job, photos: ['jobs/a/j/0'] })
  await assertFails(uploadBytes(file('a', 'jobs/a/j/0'), picture, jpeg))
  await assertSucceeds(getBytes(file('a', 'jobs/a/j/0')))
  await assertSucceeds(getBytes(file('b', 'jobs/a/j/0')))
  await assertFails(getBytes(file('z', 'jobs/a/j/0')))

  await seed('jobs/j', { ...job, status: 'ACCEPTED', providerId: 'b' })
  await assertSucceeds(getBytes(file('b', 'jobs/a/j/0')))
  await assertFails(getBytes(file('c', 'jobs/a/j/0')))
})

test('only the truck that has arrived with the vehicle can add the delivery picture', async () => {
  await seed('jobs/j', { ...job, status: 'EN_ROUTE', providerId: 'b' })
  await assertFails(uploadBytes(file('b', 'proof/j/b'), picture, jpeg))
  await seed('jobs/j', { ...job, status: 'IN_TRANSIT', providerId: 'b' })
  await assertFails(uploadBytes(file('b', 'proof/j/b'), picture, jpeg))
  await seed('jobs/j', { ...job, status: 'ARRIVED', providerId: 'b' })
  await assertFails(uploadBytes(file('c', 'proof/j/c'), picture, jpeg))
  await assertFails(uploadBytes(file('a', 'proof/j/a'), picture, jpeg))
  await assertSucceeds(uploadBytes(file('b', 'proof/j/b'), picture, jpeg))
  await assertSucceeds(getBytes(file('a', 'proof/j/b')))
  await assertFails(getBytes(file('c', 'proof/j/b')))
})

test('a suspended company cannot apply again, work a job or be booked', async () => {
  await seed('users/b', owner)
  await seed('companies/b', { ...company, status: 'SUSPENDED' })
  await seed('trips/b', trip)
  await seed('jobs/mine', { ...job, status: 'ACCEPTED', providerId: 'b' })
  await seed('jobs/open', job)
  const db = as('b')
  await assertFails(setDoc(doc(db, 'companies/b'), company))
  await assertFails(updateDoc(doc(db, 'companies/b'), { availableName: 'Moncton' }))
  await assertFails(setDoc(doc(db, 'trips/b'), trip))
  await assertFails(updateDoc(doc(db, 'jobs/mine'), { status: 'EN_ROUTE' }))
  await assertFails(updateDoc(doc(db, 'jobs/open'), { status: 'ACCEPTED', providerId: 'b', offeredTo: '' }))
  await assertFails(setDoc(doc(db, 'jobs/own'), { ...job, customerId: 'b' }))
  await assertFails(setDoc(doc(as('a'), 'jobs/k'), { ...job, offeredTo: 'b', tripId: 'b' }))
  // Its own listing can still be taken down, and the customer can still call the job off.
  await assertSucceeds(deleteDoc(doc(db, 'trips/b')))
  await assertSucceeds(updateDoc(doc(as('a'), 'jobs/mine'), { status: 'CANCELLED' }))
})

// The admin panel

const staffAs = (role) => env.authenticatedContext(`${role}-uid`, { email: `${role.toLowerCase()}@x.com`, email_verified: true })
const staffDb = (role) => staffAs(role).firestore()
const team = () => Promise.all(Object.keys(ROLES).map((role) => seed(`admins/${role.toLowerCase()}@x.com`, { role })))
const expect = (allowed, action) => (allowed ? assertSucceeds(action()) : assertFails(action()))

test('each admin role can do exactly what the panel says it can', async () => {
  for (const role of Object.keys(ROLES)) {
    await env.clearFirestore()
    await team()
    await seed('companies/b', company)
    await seed('companies/c', approved)
    await seed('trips/c', trip)
    await seed('users/b', owner)
    await seed('jobs/j', job)
    await seed('jobs/j/contacts/customer', contact)
    const db = staffDb(role)
    await expect(can(role, 'viewCompanies'), () => getDocs(collection(db, 'companies')))
    await expect(can(role, 'viewCompanies'), () => getDoc(doc(db, 'users/b')))
    await expect(can(role, 'viewJobs'), () => getDocs(collection(db, 'jobs')))
    await expect(can(role, 'viewJobs'), () => getDoc(doc(db, 'jobs/j/contacts/customer')))
    await expect(can(role, 'review'), () => updateDoc(doc(db, 'companies/b'), { status: 'APPROVED' }))
    await expect(can(role, 'suspend'), () => updateDoc(doc(db, 'companies/c'), { status: 'SUSPENDED', suspendedFrom: 'APPROVED' }))
    await expect(can(role, 'suspend'), () => deleteDoc(doc(db, 'trips/c')))
    await expect(can(role, 'cancelJobs'), () => updateDoc(doc(db, 'jobs/j'), { status: 'CANCELLED' }))
    await expect(can(role, 'manageTeam'), () => setDoc(doc(db, 'admins/new@x.com'), { role: 'SUPPORT' }))
    await expect(can(role, 'manageTeam'), () => getDocs(collection(db, 'admins')))
  }
})

test('only documents reviewers can open a company file', async () => {
  await team()
  const file = 'companies/b/INSURANCE'
  await assertSucceeds(uploadBytes(ref(env.authenticatedContext('b').storage(), file), new Uint8Array(8), { contentType: 'image/jpeg' }))
  for (const role of Object.keys(ROLES)) {
    await expect(can(role, 'viewDocuments'), () => getBytes(ref(staffAs(role).storage(), file)))
  }
})

test('an owner cannot change their own entry, and a role needs a verified address', async () => {
  await team()
  const db = staffDb('OWNER')
  await assertFails(updateDoc(doc(db, 'admins/owner@x.com'), { role: 'SUPPORT' }))
  await assertFails(deleteDoc(doc(db, 'admins/owner@x.com')))
  await assertSucceeds(updateDoc(doc(db, 'admins/support@x.com'), { role: 'MANAGER' }))
  await assertFails(setDoc(doc(db, 'admins/New@x.com'), { role: 'SUPPORT' }))
  await assertFails(setDoc(doc(db, 'admins/new@x.com'), { role: 'ADMIN' }))
  const unverified = env.authenticatedContext('u', { email: 'owner@x.com', email_verified: false }).firestore()
  await assertFails(getDocs(collection(unverified, 'companies')))
  await assertFails(getDoc(doc(staffDb('REVIEWER'), 'admins/owner@x.com')))
})

test('admins move a company only along the allowed steps', async () => {
  await team()
  const db = staffDb('OWNER')
  await seed('companies/b', company)
  await assertFails(updateDoc(doc(db, 'companies/b'), { businessName: 'Other' }))
  await assertSucceeds(updateDoc(doc(db, 'companies/b'), { status: 'SUSPENDED', suspendedFrom: 'PENDING' }))
  // Lifting it does not approve someone who was never checked.
  await assertFails(updateDoc(doc(db, 'companies/b'), { status: 'APPROVED', suspendedFrom: deleteField() }))
  await assertSucceeds(updateDoc(doc(db, 'companies/b'), { status: 'PENDING', suspendedFrom: deleteField() }))
  await seed('companies/d', { ...company, documents: {} })
  await assertFails(updateDoc(doc(db, 'companies/d'), { status: 'APPROVED' }))
  await seed('jobs/done', { ...job, status: 'DELIVERED' })
  await assertFails(updateDoc(doc(db, 'jobs/done'), { status: 'CANCELLED' }))
})


test('a request carries at most four vehicles', async () => {
  const extra = { make: 'Honda', model: 'Fit' }
  await assertSucceeds(setDoc(doc(as('a'), 'jobs/two'), { ...job, moreVehicles: [extra] }))
  await assertFails(setDoc(doc(as('a'), 'jobs/five'), { ...job, moreVehicles: [extra, extra, extra, extra] }))
  await assertFails(setDoc(doc(as('a'), 'jobs/odd'), { ...job, moreVehicles: 'many' }))
})

test("each vehicle's pictures are in the customer's own folder, under its number", async () => {
  const path = (name) => `jobs/a/p/${name}`
  const extra = (photos) => ({ make: 'Honda', model: 'Fit', photos })
  await assertFails(setDoc(doc(as('a'), 'jobs/p'), { ...job, moreVehicles: [extra(['jobs/z/p/1-0'])] }))
  await assertFails(setDoc(doc(as('a'), 'jobs/p'), { ...job, moreVehicles: [extra([path('0')])] }))
  await assertSucceeds(uploadBytes(ref(env.authenticatedContext('a').storage(), path('1-0')), new Uint8Array(8), { contentType: 'image/jpeg' }))
  await assertFails(uploadBytes(ref(env.authenticatedContext('a').storage(), path('4-0')), new Uint8Array(8), { contentType: 'image/jpeg' }))
  await assertSucceeds(setDoc(doc(as('a'), 'jobs/p'), { ...job, photos: [path('0')], moreVehicles: [extra([path('1-0'), path('1-1')])] }))
})

test('a company in good standing can change its truck, and nothing else with it', async () => {
  for (const status of ['PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED']) {
    await env.clearFirestore()
    await seed('companies/b', { ...company, status })
    const allowed = status === 'PENDING' || status === 'APPROVED'
    await (allowed ? assertSucceeds : assertFails)(updateDoc(doc(as('b'), 'companies/b'), { truckType: 'WHEEL_LIFT', maxWeightKg: 5000 }))
  }
  await seed('companies/b', approved)
  await seed('trips/b', trip)
  await assertFails(updateDoc(doc(as('b'), 'companies/b'), { maxWeightKg: 0 }))
  await assertFails(updateDoc(doc(as('b'), 'companies/b'), { maxWeightKg: 5000, status: 'PENDING' }))
  await assertSucceeds(updateDoc(doc(as('b'), 'trips/b'), { truckType: 'WHEEL_LIFT', maxWeightKg: 5000 }))
})

test('a company that is not available cannot be listed or booked', async () => {
  await seed('companies/b', approved)
  await assertSucceeds(updateDoc(doc(as('b'), 'companies/b'), { takingWork: false }))
  await assertFails(updateDoc(doc(as('b'), 'companies/b'), { takingWork: 'no' }))
  await assertFails(setDoc(doc(as('b'), 'trips/b'), trip))
  await assertFails(setDoc(doc(as('a'), 'jobs/k'), { ...job, offeredTo: 'b', tripId: 'b' }))
  await assertSucceeds(updateDoc(doc(as('b'), 'companies/b'), { takingWork: true }))
  await assertSucceeds(setDoc(doc(as('b'), 'trips/b'), trip))
})

test("the truck gets the customer's number only once the vehicle is loaded", async () => {
  await seed('companies/b', approved)
  await seed('jobs/n/contacts/customer', contact)
  await seed('jobs/n/contacts/customerName', { name: 'Cara' })
  for (const [status, shared] of [['ACCEPTED', false], ['EN_ROUTE', false], ['AT_PICKUP', false], ['LOADED', true], ['IN_TRANSIT', true], ['ARRIVED', true], ['DELIVERED', true], ['CANCELLED', false]]) {
    await seed('jobs/n', { ...job, status, providerId: 'b' })
    await assertSucceeds(getDoc(doc(as('b'), 'jobs/n/contacts/customerName')))
    await (shared ? assertSucceeds : assertFails)(getDoc(doc(as('b'), 'jobs/n/contacts/customer')))
    await assertSucceeds(getDoc(doc(as('a'), 'jobs/n/contacts/customer')))
    await assertFails(getDoc(doc(as('c'), 'jobs/n/contacts/customerName')))
  }
})

test('a customer creates their name on its own, without the number in it', async () => {
  const db = as('a')
  const batch = writeBatch(db)
  batch.set(doc(db, 'jobs/m'), job)
  batch.set(doc(db, 'jobs/m/contacts/customerName'), { name: 'Cara' })
  await assertSucceeds(batch.commit())
  await assertFails(setDoc(doc(db, 'jobs/m/contacts/other'), { name: 'Cara' }))
})

test('a request nobody took in time can no longer be accepted', async () => {
  await companies()
  const hours = (n) => n * 3600000
  await seed('jobs/j/quotes/b', quoted('b'))
  const take = () => choose('b')
  for (const [times, inTime] of [
    [{ createdAt: Date.now() - hours(23) }, true],
    [{ createdAt: Date.now() - hours(25) }, false],
    [{ createdAt: Date.now() - hours(100), scheduledFor: Date.now() - hours(0.5) }, true],
    [{ scheduledFor: Date.now() - hours(2) }, false],
  ]) {
    await seed('jobs/j', { ...job, ...times })
    await (inTime ? assertSucceeds : assertFails)(take())
  }
})

test('only the customer can record that a request expired, and only once it has', async () => {
  await companies()
  const expire = (uid) => updateDoc(doc(as(uid), 'jobs/j'), { status: 'EXPIRED' })
  await seed('jobs/j', job)
  await assertFails(expire('a'))
  await seed('jobs/j', { ...job, createdAt: Date.now() - 25 * 3600000 })
  await assertFails(expire('b'))
  await assertSucceeds(expire('a'))
  await seed('jobs/j', { ...job, createdAt: 1, status: 'ACCEPTED', providerId: 'b' })
  await assertFails(expire('a'))
})

test('a request asked again points back only to one of your own', async () => {
  await companies()
  await seed('jobs/old', job)
  await seed('jobs/theirs', { ...job, customerId: 'z' })
  const again = (id, repeatOf) => {
    const db = as('a')
    const batch = writeBatch(db)
    batch.set(doc(db, `jobs/${id}`), { ...job, repeatOf })
    return batch.commit()
  }
  await assertSucceeds(again('n1', 'old'))
  // The one asked again can't be asked again in turn.
  await assertFails(again('n4', 'n1'))
  await assertFails(again('n2', 'theirs'))
  await assertFails(again('n3', 'nothing'))
})

test("the truck's position is shared by its driver with the job's two sides, only while it is out", async () => {
  await companies()
  const at = { lat: 46.09, lng: -64.78 }
  const truck = (uid) => doc(as(uid), 'jobs/j/tracking/truck')
  for (const [status, shared] of [['ACCEPTED', false], ['EN_ROUTE', true], ['AT_PICKUP', true], ['LOADED', true], ['IN_TRANSIT', true], ['ARRIVED', true], ['DELIVERED', false]]) {
    await seed('jobs/j', { ...job, status, providerId: 'b' })
    await (shared ? assertSucceeds : assertFails)(setDoc(truck('b'), at))
    await (shared ? assertSucceeds : assertFails)(getDoc(truck('a')))
  }
  await seed('jobs/j', { ...job, status: 'EN_ROUTE', providerId: 'b' })
  await assertFails(setDoc(truck('a'), at))
  await assertFails(setDoc(truck('c'), at))
  await assertFails(getDoc(truck('c')))
  await assertFails(setDoc(truck('b'), { ...at, note: 'x' }))
})

test('a truck can be booked only while it is listed', async () => {
  await companies()
  const booking = (id) => setDoc(doc(as('a'), `jobs/${id}`), { ...job, offeredTo: 'b', tripId: 'b' })
  await assertFails(booking('gone'))
  await seed('trips/b', { providerName: 'Bo Towing' })
  await assertSucceeds(booking('listed'))
})

test('anyone signed in can read a rating, and nobody can write one', async () => {
  await companies()
  await seed('ratings/b', { count: 1, total: 5 })
  await assertSucceeds(getDoc(doc(as('a'), 'ratings/b')))
  await assertFails(setDoc(doc(as('b'), 'ratings/b'), { count: 100, total: 500 }))
  await assertFails(updateDoc(doc(as('a'), 'ratings/b'), { total: 1 }))
})

test('a request cannot be dated in the future so that it never expires', async () => {
  const db = as('a')
  await assertFails(setDoc(doc(db, 'jobs/j'), { ...job, createdAt: Date.now() + 30 * 86400000 }))
  await assertFails(setDoc(doc(db, 'jobs/j'), { ...job, createdAt: 'today' }))
  await assertFails(setDoc(doc(db, 'jobs/j'), { ...job, scheduledFor: 'never' }))
  await assertSucceeds(setDoc(doc(db, 'jobs/j'), { ...job, scheduledFor: Date.now() + 30 * 86400000 }))
})
