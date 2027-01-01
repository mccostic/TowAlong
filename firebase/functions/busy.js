// Records on a company whether it is on a job, which security rules can't find out by themselves: they refuse a
// change to the truck while it is.

// As Job.keepsBusy has it: taken, and neither delivered nor cancelled.
const ON = ['ACCEPTED', 'EN_ROUTE', 'AT_PICKUP', 'LOADED', 'IN_TRANSIT', 'ARRIVED']

// [before] is missing for a new job, and [after] for a deleted one.
export async function markBusyTruck(before = {}, after = {}, db) {
  if (before.status === after.status && before.providerId === after.providerId) return
  const providers = new Set([before.providerId, after.providerId].filter(Boolean))
  for (const provider of providers) {
    const company = db.doc(`companies/${provider}`)
    // Looked up rather than taken from this change: changes can arrive late or out of order.
    await db.runTransaction(async (transaction) => {
      const jobs = await transaction.get(db.collection('jobs').where('providerId', '==', provider).where('status', 'in', ON).limit(1))
      if ((await transaction.get(company)).exists) transaction.update(company, { onJob: !jobs.empty })
    })
  }
}
