import assert from 'node:assert/strict'
import { test } from 'node:test'
import { removeListingOfBusyTruck } from '../listing.js'

function fake() {
  const deleted = []
  return { db: { doc: (path) => ({ delete: async () => deleted.push(path) }) }, deleted }
}

test('taking a job takes the listing down', async () => {
  const { db, deleted } = fake()
  await removeListingOfBusyTruck({ status: 'OPEN' }, { status: 'ACCEPTED', providerId: 'bo' }, db)
  assert.deepEqual(deleted, ['trips/bo'])
})

test('other changes to a job leave listings alone', async () => {
  const { db, deleted } = fake()
  await removeListingOfBusyTruck({ status: 'ACCEPTED' }, { status: 'ACCEPTED', providerId: 'bo' }, db)
  await removeListingOfBusyTruck({ status: 'OPEN' }, { status: 'CANCELLED' }, db)
  assert.deepEqual(deleted, [])
})
