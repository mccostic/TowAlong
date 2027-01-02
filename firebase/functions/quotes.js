import { ON, spare, weight } from './busy.js'

/**
 * A job given to a truck by its quote: the truck's name and number go to the customer, which only the truck
 * could have written itself, and of its other quotes those it no longer has room for are taken back.
 */
export async function settleQuote(before, after, jobId, db) {
  if (before.status !== 'OPEN' || after.status !== 'ACCEPTED' || !after.providerId) return
  const provider = after.providerId
  const [company, user] = await Promise.all([db.doc(`companies/${provider}`).get(), db.doc(`users/${provider}`).get()])
  await db.doc(`jobs/${jobId}/contacts/provider`).set({ name: company.data()?.businessName ?? '', phone: user.data()?.phone ?? '' })
  const [quotes, taken] = await Promise.all([
    db.collectionGroup('quotes').where('providerId', '==', provider).get(),
    db.collection('jobs').where('providerId', '==', provider).where('status', 'in', ON).get(),
  ])
  // Worked out here: the room marked on the company may not have caught up with this job yet.
  const room = spare(company.data() ?? {}, taken.docs.map((job) => job.data()))
  await Promise.all(
    quotes.docs.map(async (quote) => {
      const job = (await quote.ref.parent.parent.get()).data()
      if (job?.status !== 'OPEN' || weight(job) > room) await quote.ref.delete()
    }),
  )
}
