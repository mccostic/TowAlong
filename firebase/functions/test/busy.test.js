import assert from 'node:assert/strict'
import { test } from 'node:test'
import { markBusyTruck, stopsBefore } from '../busy.js'

const flatbed = { truckType: 'FLATBED', maxWeightKg: 3500 }

/** A database holding [jobs], with one company, 'bo'. */
function fake(jobs, company = flatbed) {
  const written = []
  const where = (filters) => ({
    where: (field, op, value) => where([...filters, (job) => (op === 'in' ? value.includes(job[field]) : job[field] === value)]),
    find: () => ({
      docs: jobs.map((job, i) => ({ id: `${i}`, data: () => job, ref: { path: `jobs/${i}` } })).filter((doc) => filters.every((matches) => matches(doc.data()))),
    }),
  })
  const db = {
    doc: (path) => ({ path }),
    collection: () => where([]),
    runTransaction: (run) =>
      run({
        get: async (ref) =>
          ref.find ? ref.find() : { exists: ref.path === 'companies/bo', data: () => (ref.path === 'companies/bo' ? company : undefined) },
        update: (ref, data) => written.push([ref.path, data]),
      }),
  }
  return { db, written }
}

const open = { status: 'OPEN' }
const taken = { status: 'ACCEPTED', providerId: 'bo', weightKg: 1500 }
const loaded = { ...taken, status: 'LOADED' }
const done = { ...taken, status: 'DELIVERED' }

test('a company that takes a job is marked as on one, with the room it leaves', async () => {
  const { db, written } = fake([taken])
  await markBusyTruck(open, taken, db)
  assert.deepEqual(written, [['companies/bo', { onJob: true, spareKg: 2000 }]])
})

test('once loaded, a flatbed has the room its load leaves', async () => {
  const { db, written } = fake([{ ...loaded, moreVehicles: [{ weightKg: 500 }] }])
  await markBusyTruck(taken, loaded, db)
  assert.deepEqual(written, [['companies/bo', { onJob: true, spareKg: 1500 }]])
})

test('a wheel lift carries one', async () => {
  const { db, written } = fake([loaded], { ...flatbed, truckType: 'WHEEL_LIFT' })
  await markBusyTruck(taken, loaded, db)
  assert.deepEqual(written, [['companies/bo', { onJob: true, spareKg: 0 }]])
})

const at = (status, from, to) => ({ status, providerId: 'bo', weightKg: 1000, pickupLat: 46, pickupLng: from, dropoffLat: 46, dropoffLng: to })

test('stops are taken nearest first, each drop-off after its pick-up', () => {
  assert.deepEqual(stopsBefore([at('IN_TRANSIT', -64, -67), at('LOADED', -64, -65)], { lat: 46, lng: -64 }), [1, 0])
  assert.deepEqual(stopsBefore([at('LOADED', -64, -67), at('ACCEPTED', -64.5, -65.5)], { lat: 46, lng: -64 }), [2, 0])
})

test('each job is told how many stops come before its own', async () => {
  const { db, written } = fake([at('LOADED', -64, -67), at('ACCEPTED', -64.5, -65.5)])
  await markBusyTruck(open, taken, db)
  assert.deepEqual(written, [
    ['companies/bo', { onJob: true, spareKg: 1500 }],
    ['jobs/0', { stopsBefore: 2 }],
  ])
})

test('before setting off, stops are counted from where the company is', async () => {
  const { db, written } = fake([at('ACCEPTED', -67, -67.5), at('ACCEPTED', -64, -64.5)], { ...flatbed, availableLat: 46, availableLng: -64 })
  await markBusyTruck(open, taken, db)
  assert.deepEqual(written.slice(1), [['jobs/0', { stopsBefore: 2 }]])
})

test('the order the phone gives is counted from, once it covers every stop', () => {
  const jobs = [{ ...at('LOADED', -64, -67), id: 'a' }, { ...at('ACCEPTED', -64.5, -65.5), id: 'b' }]
  const truck = { lat: 46, lng: -64 }
  assert.deepEqual(stopsBefore(jobs, truck, ['a:dropoff', 'b:pickup', 'b:dropoff']), [0, 1])
  // Short of a stop, or a drop-off before its pick-up, is not gone by.
  assert.deepEqual(stopsBefore(jobs, truck, ['a:dropoff']), [2, 0])
  assert.deepEqual(stopsBefore(jobs, truck, ['b:dropoff', 'b:pickup', 'a:dropoff']), [2, 0])
})

test('the one left is next again', async () => {
  const { db, written } = fake([{ ...at('LOADED', -64, -67), stopsBefore: 1 }])
  await markBusyTruck(loaded, done, db)
  assert.deepEqual(written, [
    ['companies/bo', { onJob: true, spareKg: 2500 }],
    ['jobs/0', { stopsBefore: 0 }],
  ])
})

test('the mark is lifted once its last job is over, or deleted', async () => {
  for (const after of [done, undefined]) {
    const { db, written } = fake([])
    await markBusyTruck(loaded, after, db)
    assert.deepEqual(written, [['companies/bo', { onJob: false, spareKg: 3500 }]])
  }
})

test('changes that take or finish nothing write nothing', async () => {
  const { db, written } = fake([taken])
  await markBusyTruck(taken, { ...taken, rating: 5 }, db)
  await markBusyTruck(open, { status: 'CANCELLED' }, db)
  await markBusyTruck(open, { status: 'ACCEPTED', providerId: 'gone' }, db)
  assert.deepEqual(written, [])
})
