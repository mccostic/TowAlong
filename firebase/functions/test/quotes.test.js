import assert from 'node:assert/strict'
import { test } from 'node:test'
import { settleQuote } from '../quotes.js'

// The truck has just taken job j, and has quotes on it and on others.
function fake(truckType = 'FLATBED') {
  const written = []
  const deleted = []
  const held = {
    'companies/bo': { businessName: 'Bo Towing', truckType, maxWeightKg: 4000 },
    'users/bo': { phone: '+15065550124' },
  }
  const jobs = {
    j: { status: 'ACCEPTED', weightKg: 1900 },
    fits: { status: 'OPEN', weightKg: 1700 },
    heavy: { status: 'OPEN', weightKg: 1700, moreVehicles: [{ weightKg: 500 }] },
    gone: { status: 'CANCELLED', weightKg: 100 },
  }
  const quote = (id) => ({
    ref: { parent: { parent: { get: async () => ({ data: () => jobs[id] }) } }, delete: async () => deleted.push(id) },
  })
  const taken = { where: () => taken, get: async () => ({ docs: [{ data: () => jobs.j }] }) }
  const db = {
    doc: (path) => ({ get: async () => ({ data: () => held[path] }), set: async (data) => written.push([path, data]) }),
    collection: () => taken,
    collectionGroup: () => ({ where: () => ({ get: async () => ({ docs: Object.keys(jobs).map(quote) }) }) }),
  }
  return { db, written, deleted }
}

const open = { status: 'OPEN' }
const accepted = { status: 'ACCEPTED', providerId: 'bo' }

test('a job given to a truck shares its number and keeps the quotes it still has room for', async () => {
  const f = fake()
  await settleQuote(open, accepted, 'j', f.db)
  assert.deepEqual(f.written, [['jobs/j/contacts/provider', { name: 'Bo Towing', phone: '+15065550124' }]])
  assert.deepEqual(f.deleted.sort(), ['gone', 'heavy', 'j'])
})

test('a wheel lift takes back all its quotes', async () => {
  const f = fake('WHEEL_LIFT')
  await settleQuote(open, accepted, 'j', f.db)
  assert.deepEqual(f.deleted.sort(), ['fits', 'gone', 'heavy', 'j'])
})

test('other changes to a job do nothing', async () => {
  const f = fake()
  await settleQuote(accepted, { ...accepted, status: 'EN_ROUTE' }, 'j', f.db)
  await settleQuote(open, { status: 'CANCELLED' }, 'j', f.db)
  assert.deepEqual(f.written, [])
})
