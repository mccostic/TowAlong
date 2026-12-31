import assert from 'node:assert/strict'
import test from 'node:test'
import { countRating } from '../rating.js'

function fakes(ratings) {
  const written = {}
  const db = {
    collection: () => ({ where: () => 'the jobs of the company' }),
    doc: (path) => path,
    runTransaction: (run) =>
      run({
        get: async () => ({ docs: ratings.map((rating) => ({ data: () => ({ rating }) })) }),
        set: (path, data) => (written[path] = data),
      }),
  }
  return { db, written }
}

test('a new rating adds up all the company has had, leaving out the unrated', async () => {
  const { db, written } = fakes([5, 0, 4])
  await countRating({ providerId: 'p', rating: 0 }, { providerId: 'p', rating: 4 }, db)
  assert.deepEqual(written, { 'ratings/p': { count: 2, total: 9 } })
})

test('other changes to a job count nothing', async () => {
  const { db, written } = fakes([5])
  await countRating({ providerId: 'p', rating: 0 }, { providerId: 'p', rating: 0 }, db)
  await countRating({ providerId: 'p', rating: 5 }, { providerId: 'p', rating: 5 }, db)
  assert.deepEqual(written, {})
})
