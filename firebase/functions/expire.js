/** As long as a listing lasts. The app holds the same number, in `Trip.LISTING_TIME`. */
export const LISTING_MS = 60 * 60 * 1000

/** Deletes the listings whose time is up, and says how many went. */
export async function removeExpiredListings(db, now = Date.now()) {
  const old = await db.collection('trips').where('departure', '<=', now - LISTING_MS).limit(500).get()
  const removed = await Promise.all(
    old.docs.map((listing) =>
      // Not if the truck has listed again since it was read.
      listing.ref.delete({ lastUpdateTime: listing.updateTime }).then(
        () => 1,
        () => 0,
      ),
    ),
  )
  return removed.reduce((total, one) => total + one, 0)
}
