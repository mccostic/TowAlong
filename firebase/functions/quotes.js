/**
 * A job given to a truck by its quote: the truck's name and number go to the customer, which only the truck
 * could have written itself, and its other quotes are taken back, as it can't do those jobs now.
 */
export async function settleQuote(before, after, jobId, db) {
  if (before.status !== 'OPEN' || after.status !== 'ACCEPTED' || !after.providerId) return
  const provider = after.providerId
  const [company, user] = await Promise.all([db.doc(`companies/${provider}`).get(), db.doc(`users/${provider}`).get()])
  await db.doc(`jobs/${jobId}/contacts/provider`).set({ name: company.data()?.businessName ?? '', phone: user.data()?.phone ?? '' })
  const quotes = await db.collectionGroup('quotes').where('providerId', '==', provider).get()
  await Promise.all(quotes.docs.map((quote) => quote.ref.delete()))
}
