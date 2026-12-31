/**
 * Adds up the stars a company has been given. Worked out from its jobs each time rather than added to, so a
 * run that happens twice counts nothing twice, and ratings from before this existed are included.
 */
export async function countRating(before, after, db) {
  if (!after.providerId || !after.rating || before.rating === after.rating) return
  await db.runTransaction(async (transaction) => {
    const jobs = await transaction.get(db.collection('jobs').where('providerId', '==', after.providerId))
    const stars = jobs.docs.map((job) => job.data().rating).filter((rating) => rating > 0)
    transaction.set(db.doc(`ratings/${after.providerId}`), {
      count: stars.length,
      total: stars.reduce((sum, rating) => sum + rating, 0),
    })
  })
}
