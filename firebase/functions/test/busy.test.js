import assert from 'node:assert/strict'
import { test } from 'node:test'
import { markBusyTruck } from '../busy.js'

/** A database holding [jobs], with one company, 'bo'. */
function fake(jobs) {
  const written = []
  const where = (filters) => ({
    where: (field, op, value) => where([...filters, (job) => (op === 'in' ? value.includes(job[field]) : job[field] === value)]),
    limit: () => where(filters),
    find: () => ({ empty: !jobs.some((job) => filters.every((matches) => matches(job))) }),
  })
  const db = {
    doc: (path) => ({ path }),
    collection: () => where([]),
    runTransaction: (run) =>
      run({
        get: async (ref) => (ref.find ? ref.find() : { exists: ref.path === 'companies/bo' }),
        update: (ref, data) => written.push([ref.path, data]),
      }),
  }
  return { db, written }
}

const open = { status: 'OPEN' }
const taken = { status: 'ACCEPTED', providerId: 'bo' }
const done = { status: 'DELIVERED', providerId: 'bo' }

test('a company that takes a job is marked as on one', async () => {
  const { db, written } = fake([taken])
  await markBusyTruck(open, taken, db)
  assert.deepEqual(written, [['companies/bo', { onJob: true }]])
})

test('the mark is lifted once its last job is over', async () => {
  const { db, written } = fake([done])
  await markBusyTruck({ ...done, status: 'ARRIVED' }, done, db)
  assert.deepEqual(written, [['companies/bo', { onJob: false }]])
})

test('changes that take or finish nothing write nothing', async () => {
  const { db, written } = fake([taken])
  await markBusyTruck(taken, { ...taken, rating: 5 }, db)
  await markBusyTruck(open, { status: 'CANCELLED' }, db)
  await markBusyTruck(open, { status: 'ACCEPTED', providerId: 'gone' }, db)
  assert.deepEqual(written, [])
})

test('deleting the job a company is on lifts the mark', async () => {
  const { db, written } = fake([])
  await markBusyTruck(taken, undefined, db)
  assert.deepEqual(written, [['companies/bo', { onJob: false }]])
})
