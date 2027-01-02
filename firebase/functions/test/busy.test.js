import assert from 'node:assert/strict'
import { test } from 'node:test'
import { markBusyTruck } from '../busy.js'

const flatbed = { truckType: 'FLATBED', maxWeightKg: 3500 }

/** A database holding [jobs], with one company, 'bo'. */
function fake(jobs, company = flatbed) {
  const written = []
  const where = (filters) => ({
    where: (field, op, value) => where([...filters, (job) => (op === 'in' ? value.includes(job[field]) : job[field] === value)]),
    find: () => ({
      docs: jobs.map((job, i) => ({ data: () => job, ref: { path: `jobs/${i}` } })).filter((doc) => filters.every((matches) => matches(doc.data()))),
    }),
  })
  const db = {
    doc: (path) => ({ path }),
    collection: () => where([]),
    runTransaction: (run) =>
      run({
        get: async (ref) => (ref.find ? ref.find() : { exists: ref.path === 'companies/bo', data: () => company }),
        update: (ref, data) => written.push([ref.path, data]),
      }),
  }
  return { db, written }
}

const open = { status: 'OPEN' }
const taken = { status: 'ACCEPTED', providerId: 'bo', weightKg: 1500 }
const loaded = { ...taken, status: 'LOADED' }
const done = { ...taken, status: 'DELIVERED' }

test('a company that takes a job is marked as on one, with no room yet', async () => {
  const { db, written } = fake([taken])
  await markBusyTruck(open, taken, db)
  assert.deepEqual(written, [['companies/bo', { onJob: true, spareKg: 0 }]])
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

test('taking another says so on the vehicle already aboard, until that one is loaded too', async () => {
  const first = fake([loaded, taken])
  await markBusyTruck(open, taken, first.db)
  assert.deepEqual(first.written, [
    ['companies/bo', { onJob: true, spareKg: 0 }],
    ['jobs/0', { driverStopping: true }],
  ])

  const then = fake([{ ...loaded, driverStopping: true }, loaded])
  await markBusyTruck(taken, loaded, then.db)
  assert.deepEqual(then.written, [
    ['companies/bo', { onJob: true, spareKg: 500 }],
    ['jobs/0', { driverStopping: false }],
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
