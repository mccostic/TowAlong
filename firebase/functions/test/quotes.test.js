import assert from 'node:assert/strict'
import { test } from 'node:test'
import { settleQuote } from '../quotes.js'

function fake() {
  const written = []
  const deleted = []
  const held = { 'companies/bo': { businessName: 'Bo Towing' }, 'users/bo': { phone: '+15065550124' } }
  const db = {
    doc: (path) => ({ get: async () => ({ data: () => held[path] }), set: async (data) => written.push([path, data]) }),
    collectionGroup: () => ({
      where: () => ({ get: async () => ({ docs: ['j', 'k'].map((job) => ({ ref: { delete: async () => deleted.push(job) } })) }) }),
    }),
  }
  return { db, written, deleted }
}

const open = { status: 'OPEN' }
const taken = { status: 'ACCEPTED', providerId: 'bo' }

test('a job given to a truck shares its number and takes back its quotes', async () => {
  const f = fake()
  await settleQuote(open, taken, 'j', f.db)
  assert.deepEqual(f.written, [['jobs/j/contacts/provider', { name: 'Bo Towing', phone: '+15065550124' }]])
  assert.deepEqual(f.deleted, ['j', 'k'])
})

test('other changes to a job do nothing', async () => {
  const f = fake()
  await settleQuote(taken, { ...taken, status: 'EN_ROUTE' }, 'j', f.db)
  await settleQuote(open, { status: 'CANCELLED' }, 'j', f.db)
  assert.deepEqual(f.written, [])
})
